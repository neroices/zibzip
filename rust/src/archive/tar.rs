use flate2::Compression;
use flate2::read::GzDecoder;
use flate2::write::GzEncoder;
use std::fs::{self, File};
use std::io::{BufReader, BufWriter, Read, Write};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::sync::atomic::{AtomicI64, Ordering as AtomicOrdering};
use walkdir::WalkDir;

use super::{BUFFER_SIZE, CountingReader};
use super::format::{ArchiveEntryData, Format, normalize_entry_path};
use super::TempFileGuard;

pub(crate) fn list_tar(
    archive_path: &Path,
    format: Format,
) -> Result<Vec<ArchiveEntryData>, Box<dyn std::error::Error + Send + Sync>> {
    let file = File::open(archive_path)?;
    let reader = BufReader::with_capacity(BUFFER_SIZE, file);

    let stream: Box<dyn Read> = match format {
        Format::Tar => Box::new(reader),
        Format::TarGz => Box::new(GzDecoder::new(reader)),
        Format::TarBz2 => Box::new(bzip2::read::BzDecoder::new(reader)),
        Format::TarXz => Box::new(lzma_rust2::XzReader::new(reader, true)),
        Format::TarZst => Box::new(zstd::Decoder::new(reader)?),
        _ => return Err("Not a TAR format".into()),
    };

    let mut tar = tar::Archive::new(stream);
    let mut out = Vec::new();

    for entry in tar.entries()? {
        let entry = entry?;
        let path = entry.path()?;
        let name = normalize_entry_path(&path.to_string_lossy());
        if name.is_empty() {
            continue;
        }

        let header = entry.header();
        let is_dir = header.entry_type().is_dir();
        let size = header.size().unwrap_or(0) as i64;
        let mtime = header.mtime().unwrap_or(0) as i64 * 1000;

        out.push(ArchiveEntryData {
            path: name,
            is_directory: is_dir,
            size,
            compressed_size: -1,
            last_modified: mtime,
            is_encrypted: false,
        });
    }

    Ok(out)
}

pub(crate) fn extract_tar(
    archive_path: &Path,
    dest_dir: &Path,
    format: Format,
    match_fn: &impl Fn(&str) -> bool,
    rel_fn: &impl Fn(&str) -> String,
    resolve_target: &impl Fn(&str, bool, i64, i64) -> Result<Option<PathBuf>, String>,
    cancel_token: crate::CancelToken,
    mut on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    let dest_canonical = dest_dir.canonicalize().unwrap_or_else(|_| dest_dir.to_path_buf());
    let file = File::open(archive_path)?;
    let total_bytes = file.metadata()?.len() as i64;
    let reader = BufReader::with_capacity(BUFFER_SIZE, file);
    let bytes_read = Arc::new(AtomicI64::new(0));
    let counting = CountingReader {
        inner: reader,
        bytes_read: bytes_read.clone(),
    };

    let stream: Box<dyn Read> = match format {
        Format::Tar => Box::new(counting),
        Format::TarGz => Box::new(GzDecoder::new(counting)),
        Format::TarBz2 => Box::new(bzip2::read::BzDecoder::new(counting)),
        Format::TarXz => Box::new(lzma_rust2::XzReader::new(counting, true)),
        Format::TarZst => Box::new(zstd::Decoder::new(counting)?),
        _ => return Err("Not a TAR format".into()),
    };

    let mut tar = tar::Archive::new(stream);
    let mut extracted_count = 0i32;
    let mut buf = vec![0u8; BUFFER_SIZE];
    let mut since_space_check = 0i64;

    for entry in tar.entries()? {
        if cancel_token.is_cancelled() {
            return Err("Operation cancelled".into());
        }

        let mut entry = entry?;
        let path = entry.path()?;
        let path_str = path.to_string_lossy().to_string();
        let raw_name = normalize_entry_path(&path_str);
        if raw_name.is_empty() || !match_fn(&raw_name) {
            continue;
        }

        let rel = rel_fn(&raw_name);
        if rel.is_empty() {
            continue;
        }

        let header = entry.header();
        if header.entry_type().is_symlink() || header.entry_type().is_hard_link() {
            if let Ok(Some(link_target)) = entry.link_name() {
                if !safe_link_target(&link_target) {
                    return Err("Zip-slip path traversal is unsupported".into());
                }
            }
        }

        let mode = header.mode().ok();
        let modified = header.mtime().ok().map(|secs| secs as i64 * 1000);
        let entry_size = header.size().unwrap_or(0) as i64;

        if header.entry_type().is_dir() {
            if let Some(target) = resolve_target(&rel, true, 0, modified.unwrap_or(0))? {
                super::create_target_dir(&target)?;
                if let Ok(canon) = target.canonicalize() {
                    if !canon.starts_with(&dest_canonical) {
                        return Err("Zip-slip path traversal is unsupported".into());
                    }
                }
            }
            continue;
        }

        let target = match resolve_target(&rel, false, entry_size, modified.unwrap_or(0))? {
            Some(t) => t,
            None => continue,
        };

        if let Some(parent) = target.parent() {
            fs::create_dir_all(parent)?;
            if let Ok(canon) = parent.canonicalize() {
                if !canon.starts_with(&dest_canonical) {
                    return Err("Zip-slip path traversal is unsupported".into());
                }
            }
        }

        if header.entry_type().is_hard_link() {
            let link_target = entry
                .link_name()?
                .ok_or("TAR hard link is missing its target")?;
            if !safe_link_target(&link_target) {
                return Err("Zip-slip path traversal is unsupported".into());
            }
            let link_rel = rel_fn(&normalize_entry_path(&link_target.to_string_lossy()));
            if link_rel.is_empty() {
                return Err("TAR hard link target is empty".into());
            }
            let link_src = dest_dir.join(&link_rel);
            super::ensure_parent_within_destination(dest_dir, &dest_canonical, &link_src)?;
            let link_canonical = link_src
                .canonicalize()
                .map_err(|_| "TAR hard link target is missing")?;
            if !link_canonical.starts_with(&dest_canonical) {
                return Err("Zip-slip path traversal is unsupported".into());
            }
            let part = super::part_path(&target);
            let mut guard = super::TempFileGuard(&part, false);
            let _ = fs::remove_file(&part);
            fs::hard_link(&link_src, &part)?;
            super::commit_part(&part, &target)?;
            guard.1 = true;
            extracted_count += 1;
            continue;
        }

        if header.entry_type().is_symlink() {
            if let Ok(Some(link_target)) = entry.link_name() {
                if !safe_link_target(&link_target) {
                    return Err("Zip-slip path traversal is unsupported".into());
                }
                #[cfg(unix)]
                {
                    let _ = fs::remove_file(&target);
                    let _ = std::os::unix::fs::symlink(&link_target, &target);
                }
            }
            extracted_count += 1;
            continue;
        }

        if let Ok(meta) = fs::symlink_metadata(&target) {
            if meta.file_type().is_symlink() {
                let _ = fs::remove_file(&target);
            }
        }

        let cur_name = target
            .file_name()
            .map(|n| n.to_string_lossy())
            .unwrap_or_default();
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
            since_space_check += n as i64;
            if since_space_check >= super::SPACE_CHECK_BYTES {
                since_space_check = 0;
                super::ensure_free_space(dest_dir, 0)?;
            }
            let current_done = bytes_read.load(AtomicOrdering::Relaxed).min(total_bytes);
            if on_progress(current_done, total_bytes, &cur_name).is_err() {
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

fn safe_link_target(target: &Path) -> bool {
    !target.is_absolute()
        && target
            .components()
            .all(|c| matches!(c, std::path::Component::Normal(_) | std::path::Component::CurDir))
}

pub(crate) fn create_tar(
    sources: &[PathBuf],
    output_path: &Path,
    part_path: &Path,
    format_str: &str,
    level: i32,
    total_bytes: i64,
    cancel_token: crate::CancelToken,
    on_progress: &mut impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i64, Box<dyn std::error::Error + Send + Sync>> {
    if format_str.to_ascii_uppercase().as_str() == "TAR.XZ" {
        let work_dir = part_path.parent().unwrap_or(Path::new("."));
        super::ensure_free_space(work_dir, total_bytes.saturating_mul(2))?;
        let progress_total = total_bytes.saturating_mul(2);
        let tar_temp_path = part_path.with_extension("tar.tmp");
        let tar_guard = TempFileGuard(&tar_temp_path, false);
        let tar_file = File::create(&tar_temp_path)?;
        let writer = BufWriter::with_capacity(BUFFER_SIZE, tar_file);
        let mut tar = tar::Builder::new(writer);
        let mut written_bytes = 0i64;
        let mut seen_entries = std::collections::HashSet::new();

        for src in sources {
            let root_parent = src.parent().unwrap_or(src);

            for entry in WalkDir::new(src) {
                if cancel_token.is_cancelled()
                {
                    return Err("Operation cancelled".into());
                }

                let entry = entry?;
                let entry_path = entry.path();
                if entry_path == part_path || entry_path == output_path || entry_path == tar_temp_path {
                    continue;
                }
                let rel = entry_path
                    .strip_prefix(root_parent)
                    .unwrap_or(entry_path);
                let rel_key = rel.to_string_lossy().replace('\\', "/");
                if !seen_entries.insert(rel_key) {
                    continue;
                }
                let name = entry.file_name().to_string_lossy().to_string();

                if entry.file_type().is_dir() {
                    tar.append_dir(rel, entry.path())?;
                } else if entry.file_type().is_file() {
                    let meta = entry.metadata()?;
                    let mut header = tar::Header::new_gnu();
                    header.set_size(meta.len());
                    header.set_mode(entry_mode(entry.path()));
                    let mtime = meta
                        .modified()
                        .ok()
                        .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
                        .map(|d| d.as_secs())
                        .unwrap_or(0);
                    header.set_mtime(mtime);
                    header.set_cksum();

                    let mut reader =
                        BufReader::with_capacity(BUFFER_SIZE, File::open(entry.path())?);
                    {
                        let mut progress_reader = super::ProgressReader {
                            inner: &mut reader,
                            cancel_token,
                            total_bytes: progress_total,
                            written_bytes: &mut written_bytes,
                            current_name: &name,
                            on_progress,
                        };
                        tar.append_data(&mut header, rel, &mut progress_reader)?;
                    }
                    if on_progress(written_bytes, progress_total, &name).is_err() {
                        return Err("Operation cancelled".into());
                    }
                }
            }
        }

        let mut writer = tar.into_inner()?;
        writer.flush()?;
        drop(writer);
        let temp_len = fs::metadata(&tar_temp_path)?.len() as i64;
        let compression_total = total_bytes.saturating_add(temp_len);
        let out_name = output_path
            .file_name()
            .map(|n| n.to_string_lossy().to_string())
            .unwrap_or_default();
        let mut tar_reader = BufReader::with_capacity(BUFFER_SIZE, File::open(&tar_temp_path)?);
        let out_file = File::create(part_path)?;
        let mut xz_writer = lzma_rust2::XzWriter::new(
            BufWriter::with_capacity(BUFFER_SIZE, out_file),
            lzma_rust2::XzOptions::with_preset(level.clamp(0, 9) as u32),
        )?;
        let mut copy_buf = vec![0u8; BUFFER_SIZE];
        let mut copied_bytes = 0i64;
        loop {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }
            let n = tar_reader.read(&mut copy_buf)?;
            if n == 0 {
                break;
            }
            xz_writer.write_all(&copy_buf[..n])?;
            copied_bytes += n as i64;
            let done = total_bytes
                .saturating_add(copied_bytes)
                .min(compression_total);
            if on_progress(done, compression_total, &out_name).is_err() {
                return Err("Operation cancelled".into());
            }
        }
        let mut w = xz_writer.finish()?;
        w.flush()?;
        drop(tar_reader);
        drop(tar_guard);
        if on_progress(compression_total, compression_total, &out_name).is_err() {
            return Err("Operation cancelled".into());
        }
        return Ok(written_bytes);
    }

    let file = File::create(part_path)?;
    let writer = BufWriter::with_capacity(BUFFER_SIZE, file);

    match format_str.to_ascii_uppercase().as_str() {
        "TAR" => {
            let mut tar = tar::Builder::new(writer);
            let written =
                write_tar_entries(&mut tar, sources, output_path, part_path, total_bytes, cancel_token, on_progress)?;
            let mut w = tar.into_inner()?;
            w.flush()?;
            Ok(written)
        }
        "TAR.GZ" => {
            let comp = if level == 0 {
                Compression::none()
            } else {
                Compression::new(level.clamp(1, 9) as u32)
            };
            let enc = GzEncoder::new(writer, comp);
            let mut tar = tar::Builder::new(enc);
            let written =
                write_tar_entries(&mut tar, sources, output_path, part_path, total_bytes, cancel_token, on_progress)?;
            let enc = tar.into_inner()?;
            let mut w = enc.finish()?;
            w.flush()?;
            Ok(written)
        }
        "TAR.BZ2" => {
            let enc = bzip2::write::BzEncoder::new(
                writer,
                bzip2::Compression::new(level.clamp(1, 9) as u32),
            );
            let mut tar = tar::Builder::new(enc);
            let written =
                write_tar_entries(&mut tar, sources, output_path, part_path, total_bytes, cancel_token, on_progress)?;
            let enc = tar.into_inner()?;
            let mut w = enc.finish()?;
            w.flush()?;
            Ok(written)
        }
        "TAR.ZST" => {
            let enc = zstd::Encoder::new(writer, level.clamp(1, 9))?;
            let mut tar = tar::Builder::new(enc);
            let written =
                write_tar_entries(&mut tar, sources, output_path, part_path, total_bytes, cancel_token, on_progress)?;
            let enc = tar.into_inner()?;
            let mut w = enc.finish()?;
            w.flush()?;
            Ok(written)
        }
        _ => Err("Not a TAR format".into()),
    }
}

fn entry_mode(path: &Path) -> u32 {
    #[cfg(unix)]
    {
        use std::os::unix::fs::PermissionsExt;
        fs::metadata(path)
            .map(|m| m.permissions().mode() & 0o777)
            .unwrap_or(0o644)
    }
    #[cfg(not(unix))]
    {
        let _ = path;
        0o644
    }
}

fn write_tar_entries<W: Write>(
    tar: &mut tar::Builder<W>,
    sources: &[PathBuf],
    output_path: &Path,
    part_path: &Path,
    total_bytes: i64,
    cancel_token: crate::CancelToken,
    on_progress: &mut impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i64, Box<dyn std::error::Error + Send + Sync>> {
    let mut written_bytes = 0i64;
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
            let rel_key = rel.to_string_lossy().replace('\\', "/");
            if !seen_entries.insert(rel_key) {
                continue;
            }

            if entry.file_type().is_dir() {
                tar.append_dir(rel, entry.path())?;
            } else if entry.file_type().is_file() {
                let name = entry.file_name().to_string_lossy();
                let meta = entry.metadata()?;
                let mut header = tar::Header::new_gnu();
                header.set_size(meta.len());
                header.set_mode(entry_mode(entry.path()));
                let mtime = meta
                    .modified()
                    .ok()
                    .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
                    .map(|d| d.as_secs())
                    .unwrap_or(0);
                header.set_mtime(mtime);
                header.set_cksum();

                let mut reader = BufReader::with_capacity(BUFFER_SIZE, File::open(entry.path())?);
                {
                    let mut progress_reader = super::ProgressReader {
                        inner: &mut reader,
                        cancel_token,
                        total_bytes,
                        written_bytes: &mut written_bytes,
                        current_name: &name,
                        on_progress,
                    };
                    tar.append_data(&mut header, rel, &mut progress_reader)?;
                }
                if on_progress(written_bytes, total_bytes, &name).is_err() {
                    return Err("Operation cancelled".into());
                }
            }
        }
    }
    tar.finish()?;
    Ok(written_bytes)
}
