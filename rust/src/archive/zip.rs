use std::cell::RefCell;
use std::fs::{self, File};
use std::io::{BufReader, BufWriter, Read, Seek, SeekFrom, Write};
use std::path::{Path, PathBuf};
use std::rc::Rc;
use walkdir::WalkDir;
use zip::write::SimpleFileOptions;
use zip::{ZipArchive, ZipWriter};

use super::BUFFER_SIZE;
use super::format::{ArchiveEntryData, normalize_entry_path};
use super::TempFileGuard;

struct ZipCopyState<F> {
    cancel_token: crate::CancelToken,
    done_bytes: i64,
    total_bytes: i64,
    current_name: String,
    on_progress: F,
}

struct ZipCopyWriter<W, F> {
    inner: W,
    state: Rc<RefCell<ZipCopyState<F>>>,
}

impl<W: Write, F: FnMut(i64, i64, &str) -> Result<(), ()>> Write for ZipCopyWriter<W, F> {
    fn write(&mut self, buf: &[u8]) -> std::io::Result<usize> {
        let state_handle = Rc::clone(&self.state);
        let mut state = state_handle.borrow_mut();
        let ZipCopyState {
            cancel_token,
            done_bytes,
            total_bytes,
            current_name,
            on_progress,
        } = &mut *state;
        if cancel_token.is_cancelled() {
            return Err(std::io::Error::other("Operation cancelled"));
        }
        let n = self.inner.write(buf)?;
        if n > 0 {
            *done_bytes += n as i64;
            let reported = (*done_bytes).min((*total_bytes).max(0));
            if on_progress(reported, *total_bytes, current_name.as_str()).is_err() {
                return Err(std::io::Error::other("Operation cancelled"));
            }
        }
        Ok(n)
    }

    fn flush(&mut self) -> std::io::Result<()> {
        self.inner.flush()
    }
}

impl<W: Seek, F> Seek for ZipCopyWriter<W, F> {
    fn seek(&mut self, pos: SeekFrom) -> std::io::Result<u64> {
        self.inner.seek(pos)
    }
}

pub(crate) fn datetime_millis(dt: zip::DateTime) -> i64 {
    let (year, month, day) = (dt.year() as i64, dt.month() as i64, dt.day() as i64);
    let year = if month <= 2 { year - 1 } else { year };
    let era = if year >= 0 { year } else { year - 399 } / 400;
    let year_of_era = year - era * 400;
    let month_prime = (month + 9) % 12;
    let day_of_year = (153 * month_prime + 2) / 5 + day - 1;
    let day_of_era = year_of_era * 365 + year_of_era / 4 - year_of_era / 100 + day_of_year;
    let days = era * 146_097 + day_of_era - 719_468;
    days * 86_400_000
        + dt.hour() as i64 * 3_600_000
        + dt.minute() as i64 * 60_000
        + dt.second() as i64 * 1000
}

pub(crate) fn list_zip(
    archive_path: &Path,
) -> Result<Vec<ArchiveEntryData>, Box<dyn std::error::Error + Send + Sync>> {
    let file = File::open(archive_path)?;
    let reader = BufReader::with_capacity(BUFFER_SIZE, file);
    let mut zip = ZipArchive::new(reader)?;
    let mut out = Vec::with_capacity(zip.len());

    for i in 0..zip.len() {
        let entry = zip.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);
        if name.is_empty() {
            continue;
        }

        let is_dir = entry.is_dir();
        let size = entry.size() as i64;
        let compressed_size = entry.compressed_size() as i64;
        let is_encrypted = entry.encrypted();
        let last_modified = entry
            .last_modified()
            .map(datetime_millis)
            .unwrap_or(0);

        out.push(ArchiveEntryData {
            path: name,
            is_directory: is_dir,
            size,
            compressed_size,
            last_modified,
            is_encrypted,
        });
    }

    Ok(out)
}

pub(crate) fn extract_zip(
    archive_path: &Path,
    dest_dir: &Path,
    password: Option<&str>,
    match_fn: &impl Fn(&str) -> bool,
    rel_fn: &impl Fn(&str) -> String,
    resolve_target: &impl Fn(&str, bool, i64, i64) -> Result<Option<PathBuf>, String>,
    cancel_token: crate::CancelToken,
    mut on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    let dest_canonical = dest_dir.canonicalize().unwrap_or_else(|_| dest_dir.to_path_buf());
    let file = File::open(archive_path)?;
    let reader = BufReader::with_capacity(BUFFER_SIZE, file);
    let mut zip = ZipArchive::new(reader)?;

    let mut total_bytes = 0i64;
    for i in 0..zip.len() {
        let entry = zip.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);
        if !entry.is_dir() && match_fn(&name) {
            total_bytes += entry.size() as i64;
        }
    }

    let mut done_bytes = 0i64;
    let mut extracted_count = 0i32;
    let mut buf = vec![0u8; BUFFER_SIZE];
    super::ensure_free_space(dest_dir, total_bytes)?;

    for i in 0..zip.len() {
        if cancel_token.is_cancelled() {
            return Err("Operation cancelled".into());
        }

        let is_encrypted = zip.by_index_raw(i)?.encrypted();
        let mut entry = if is_encrypted {
            if let Some(pw) = password {
                zip.by_index_decrypt(i, pw.as_bytes())?
            } else {
                return Err("Password required to decrypt entry".into());
            }
        } else {
            zip.by_index(i)?
        };

        let entry_name = entry.name()?.to_string();
        let raw_name = normalize_entry_path(&entry_name);
        if raw_name.is_empty() || !match_fn(&raw_name) {
            continue;
        }

        let rel = rel_fn(&raw_name);
        if rel.is_empty() {
            continue;
        }

        let entry_modified = entry.last_modified().map(datetime_millis).unwrap_or(0);
        if entry.is_dir() {
            if let Some(target) = resolve_target(&rel, true, 0, entry_modified)? {
                super::create_target_dir(&target)?;
                if let Ok(canon) = target.canonicalize() {
                    if !canon.starts_with(&dest_canonical) {
                        return Err("Zip-slip path traversal is unsupported".into());
                    }
                }
            }
            continue;
        }

        let target = match resolve_target(&rel, false, entry.size() as i64, entry_modified)? {
            Some(t) => t,
            None => {
                done_bytes += entry.size() as i64;
                continue;
            }
        };

        if let Some(parent) = target.parent() {
            fs::create_dir_all(parent)?;
            if let Ok(canon) = parent.canonicalize() {
                if !canon.starts_with(&dest_canonical) {
                    return Err("Zip-slip path traversal is unsupported".into());
                }
            }
        }

        let cur_name = target
            .file_name()
            .map(|n| n.to_string_lossy())
            .unwrap_or_default();
        let modified = entry.last_modified().map(datetime_millis);
        let mode = entry.unix_mode();
        let part = super::part_path(&target);
        let mut guard = super::TempFileGuard(&part, false);
        let mut writer = BufWriter::with_capacity(BUFFER_SIZE, File::create(&part)?);

        loop {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }

            let n = entry.read(&mut buf)?;
            if n == 0 {
                break;
            }
            writer.write_all(&buf[..n])?;
            done_bytes += n as i64;
            if on_progress(done_bytes, total_bytes, &cur_name).is_err() {
                return Err("Operation cancelled".into());
            }
        }
        writer.flush()?;
        drop(writer);
        super::set_modified(&part, modified);
        super::set_mode(&part, mode);
        super::commit_part(&part, &target)?;
        guard.1 = true;
        extracted_count += 1;
    }

    Ok(extracted_count)
}

#[cfg(unix)]
fn unix_mode(path: &Path) -> Option<u32> {
    use std::os::unix::fs::PermissionsExt;
    fs::metadata(path)
        .ok()
        .map(|m| m.permissions().mode() & 0o777)
}

#[cfg(not(unix))]
fn unix_mode(_path: &Path) -> Option<u32> {
    None
}

fn zip_datetime(time: std::time::SystemTime) -> Option<zip::DateTime> {
    let secs = time.duration_since(std::time::UNIX_EPOCH).ok()?.as_secs() as i64;
    let offset = time::OffsetDateTime::from_unix_timestamp(secs).ok()?;
    zip::DateTime::try_from(time::PrimitiveDateTime::new(offset.date(), offset.time())).ok()
}

pub(crate) fn create_zip(
    sources: &[PathBuf],
    output_path: &Path,
    part_path: &Path,
    level: i32,
    password: Option<&str>,
    total_bytes: i64,
    cancel_token: crate::CancelToken,
    on_progress: &mut impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i64, Box<dyn std::error::Error + Send + Sync>> {
    let file = File::create(part_path)?;
    let writer = BufWriter::with_capacity(BUFFER_SIZE, file);
    let mut zip = ZipWriter::new(writer);

    let (method, comp_level) = if level == 0 {
        (zip::CompressionMethod::Stored, None)
    } else {
        (
            zip::CompressionMethod::Deflated,
            Some(level.clamp(1, 9) as i64),
        )
    };

    let mut options = SimpleFileOptions::default()
        .system(zip::System::Unix)
        .compression_method(method)
        .compression_level(comp_level);

    if let Some(pw) = password
        && !pw.is_empty() {
            options = options.with_aes_encryption(zip::AesMode::Aes256, pw);
        }

    let mut written_bytes = 0i64;
    let mut buf = vec![0u8; BUFFER_SIZE];
    let mut seen_entries = std::collections::HashSet::new();

    for src in sources {
        let root_parent = src.parent().unwrap_or(src);

        for entry in WalkDir::new(src) {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }

            let entry = entry?;
            let entry_path = entry.path();
            if entry_path == part_path || entry_path == output_path {
                continue;
            }
            let rel = entry_path
                .strip_prefix(root_parent)
                .unwrap_or(entry_path);
            let rel_str = rel.to_string_lossy().replace('\\', "/");
            if !seen_entries.insert(rel_str.clone()) {
                continue;
            }

            if entry.file_type().is_dir() {
                let entry_options = {
                    let mut o = match entry.metadata().ok().and_then(|m| m.modified().ok()).and_then(zip_datetime) {
                        Some(modified) => options.last_modified_time(modified),
                        None => options,
                    };
                    if let Some(mode) = unix_mode(entry.path()) {
                        o = o.unix_permissions(mode);
                    }
                    o
                };
                zip.add_directory(format!("{}/", rel_str), entry_options)?;
            } else if entry.file_type().is_file() {
                let name = entry.file_name().to_string_lossy();
                let entry_options = {
                    let mut o = match entry.metadata().ok().and_then(|m| m.modified().ok()).and_then(zip_datetime) {
                        Some(modified) => options.last_modified_time(modified),
                        None => options,
                    };
                    if let Some(mode) = unix_mode(entry.path()) {
                        o = o.unix_permissions(mode);
                    }
                    o
                };
                zip.start_file(rel_str, entry_options)?;
                let mut reader = BufReader::with_capacity(BUFFER_SIZE, File::open(entry.path())?);

                loop {
                    if cancel_token.is_cancelled()
                    {
                        return Err("Operation cancelled".into());
                    }

                    let n = reader.read(&mut buf)?;
                    if n == 0 {
                        break;
                    }
                    zip.write_all(&buf[..n])?;
                    written_bytes += n as i64;
                    if on_progress(written_bytes, total_bytes, &name).is_err() {
                        return Err("Operation cancelled".into());
                    }
                }
            }
        }
    }

    zip.finish()?;
    Ok(written_bytes)
}

pub fn remove_zip_entries(
    archive_path: &Path,
    paths_to_remove: &[String],
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    let part_name = format!(
        "{}.tmp_edit",
        archive_path
            .file_name()
            .and_then(|n| n.to_str())
            .unwrap_or("archive")
    );
    let part_path = archive_path.with_file_name(part_name);
    let mut guard = TempFileGuard(&part_path, false);
    let file = File::open(archive_path)?;
    let mut zip_in = ZipArchive::new(BufReader::with_capacity(BUFFER_SIZE, file))?;

    let mut total_bytes = 0i64;
    for i in 0..zip_in.len() {
        let entry = zip_in.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);
        let remove = paths_to_remove
            .iter()
            .any(|p| name == *p || name.starts_with(&format!("{}/", p)));
        if !remove {
            total_bytes += entry.compressed_size() as i64;
        }
    }

    let state = Rc::new(RefCell::new(ZipCopyState {
        cancel_token,
        done_bytes: 0,
        total_bytes,
        current_name: String::new(),
        on_progress,
    }));
    let out_file = File::create(&part_path)?;
    let writer = ZipCopyWriter {
        inner: BufWriter::with_capacity(BUFFER_SIZE, out_file),
        state: Rc::clone(&state),
    };
    let mut zip_out = ZipWriter::new(writer);
    let mut removed_count = 0i32;

    for i in 0..zip_in.len() {
        if cancel_token.is_cancelled() {
            return Err("Operation cancelled".into());
        }

        let entry = zip_in.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);

        let remove = paths_to_remove
            .iter()
            .any(|p| name == *p || name.starts_with(&format!("{}/", p)));

        if remove {
            removed_count += 1;
            continue;
        }

        state.borrow_mut().current_name = name;
        zip_out.raw_copy_file(entry)?;
    }

    if cancel_token.is_cancelled() {
        return Err("Operation cancelled".into());
    }
    let mut writer = zip_out.finish()?;
    writer.flush()?;
    drop(writer);
    fs::rename(&part_path, archive_path)?;
    guard.1 = true;
    Ok(removed_count)
}

pub fn add_zip_entries(
    archive_path: &Path,
    inner_dir: &str,
    source_paths: &[PathBuf],
    level: i32,
    password: Option<&str>,
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    let part_name = format!(
        "{}.tmp_edit",
        archive_path
            .file_name()
            .and_then(|n| n.to_str())
            .unwrap_or("archive")
    );
    let part_path = archive_path.with_file_name(part_name);
    let mut guard = TempFileGuard(&part_path, false);
    let file = File::open(archive_path)?;
    let mut zip_in = ZipArchive::new(BufReader::with_capacity(BUFFER_SIZE, file))?;

    let mut buf = vec![0u8; BUFFER_SIZE];
    let inner_clean = inner_dir.trim_matches('/');

    // Collect paths to be added so we don't write duplicate entries
    let mut new_entry_paths = std::collections::HashSet::new();
    let mut source_bytes = 0i64;
    for src in source_paths {
        let root_parent = src.parent().unwrap_or(src);
        for entry in WalkDir::new(src) {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }
            let entry = entry?;
            let entry_path = entry.path();
            if entry_path == part_path || entry_path == archive_path {
                continue;
            }
            if entry.file_type().is_file()
                && let Ok(meta) = entry.metadata() {
                    source_bytes += meta.len() as i64;
                }
            let rel_from_root = entry_path
                .strip_prefix(root_parent)
                .unwrap_or(entry_path);
            let rel_str = rel_from_root.to_string_lossy().replace('\\', "/");
            let rel = if inner_clean.is_empty() {
                rel_str
            } else {
                format!("{}/{}", inner_clean, rel_str.trim_start_matches('/'))
            };
            new_entry_paths.insert(normalize_entry_path(&rel));
        }
    }

    let mut total_bytes = source_bytes;
    for i in 0..zip_in.len() {
        let entry = zip_in.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);
        if !new_entry_paths.contains(&name) {
            total_bytes += entry.compressed_size() as i64;
        }
    }

    let state = Rc::new(RefCell::new(ZipCopyState {
        cancel_token,
        done_bytes: 0,
        total_bytes,
        current_name: String::new(),
        on_progress,
    }));
    let out_file = File::create(&part_path)?;
    let writer = ZipCopyWriter {
        inner: BufWriter::with_capacity(BUFFER_SIZE, out_file),
        state: Rc::clone(&state),
    };
    let mut zip_out = ZipWriter::new(writer);

    // First copy existing entries with raw copying (preserves encryption/compression)
    for i in 0..zip_in.len() {
        if cancel_token.is_cancelled() {
            return Err("Operation cancelled".into());
        }

        let entry = zip_in.by_index_raw(i)?;
        let name = normalize_entry_path(&entry.name()?);
        if new_entry_paths.contains(&name) {
            continue;
        }
        state.borrow_mut().current_name = name;
        zip_out.raw_copy_file(entry)?;
    }

    // Now append new sources
    let (method, comp_level) = if level == 0 {
        (zip::CompressionMethod::Stored, None)
    } else {
        (
            zip::CompressionMethod::Deflated,
            Some(level.clamp(1, 9) as i64),
        )
    };

    let mut options = SimpleFileOptions::default()
        .system(zip::System::Unix)
        .compression_method(method)
        .compression_level(comp_level);

    if let Some(pw) = password
        && !pw.is_empty() {
            options = options.with_aes_encryption(zip::AesMode::Aes256, pw);
        }

    let mut added_count = 0i32;
    let mut seen_new_paths = std::collections::HashSet::new();

    for src in source_paths {
        let root_parent = src.parent().unwrap_or(src);

        for entry in WalkDir::new(src) {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }

            let entry = entry?;
            let entry_path = entry.path();
            if entry_path == part_path || entry_path == archive_path {
                continue;
            }
            let rel_from_root = entry_path
                .strip_prefix(root_parent)
                .unwrap_or(entry_path);
            let rel_str = rel_from_root.to_string_lossy().replace('\\', "/");
            let rel = if inner_clean.is_empty() {
                rel_str
            } else {
                format!("{}/{}", inner_clean, rel_str.trim_start_matches('/'))
            };
            if !seen_new_paths.insert(normalize_entry_path(&rel)) {
                continue;
            }
            let name = entry.file_name().to_string_lossy().to_string();
            state.borrow_mut().current_name = name;

            let entry_options = {
                let mut o = match entry.metadata().ok().and_then(|m| m.modified().ok()).and_then(zip_datetime) {
                    Some(modified) => options.last_modified_time(modified),
                    None => options,
                };
                if let Some(mode) = unix_mode(entry.path()) {
                    o = o.unix_permissions(mode);
                }
                o
            };
            if entry.file_type().is_dir() {
                zip_out.add_directory(format!("{}/", rel), entry_options)?;
            } else if entry.file_type().is_file() {
                zip_out.start_file(rel, entry_options)?;
                let mut reader = BufReader::with_capacity(BUFFER_SIZE, File::open(entry.path())?);
                loop {
                    if cancel_token.is_cancelled() {
                        return Err("Operation cancelled".into());
                    }
                    let n = reader.read(&mut buf)?;
                    if n == 0 {
                        break;
                    }
                    zip_out.write_all(&buf[..n])?;
                }
                added_count += 1;
            }
        }
    }

    if cancel_token.is_cancelled() {
        return Err("Operation cancelled".into());
    }
    let mut writer = zip_out.finish()?;
    writer.flush()?;
    drop(writer);
    fs::rename(&part_path, archive_path)?;
    guard.1 = true;
    Ok(added_count)
}
