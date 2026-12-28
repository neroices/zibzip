mod format;
mod rar;
mod sevenz;
mod single;
mod tar;
mod zip;

#[cfg(test)]
mod tests;

use std::fs;
use std::path::{Path, PathBuf};
use walkdir::WalkDir;

pub use format::{ArchiveEntryData, Format, detect_format, strip_format_suffix};
pub use zip::{add_zip_entries, remove_zip_entries};

pub const BUFFER_SIZE: usize = 256 * 1024;
pub(crate) const SPACE_CHECK_BYTES: i64 = 8 * 1024 * 1024;
const FREE_SPACE_MARGIN: u64 = 64 * 1024 * 1024;

pub(crate) fn ensure_free_space(
    dir: &Path,
    needed: i64,
) -> Result<(), Box<dyn std::error::Error + Send + Sync>> {
    let Some(free) = free_space(dir) else {
        return Ok(());
    };
    let needed = needed.max(0) as u64;
    if needed.saturating_add(FREE_SPACE_MARGIN) > free {
        return Err(format!(
            "No space left on device: need {} bytes, {} available",
            needed, free
        )
        .into());
    }
    Ok(())
}

#[cfg(unix)]
fn free_space(dir: &Path) -> Option<u64> {
    use std::os::unix::ffi::OsStrExt;
    let c_path = std::ffi::CString::new(dir.as_os_str().as_bytes()).ok()?;
    let mut stat: libc::statvfs = unsafe { std::mem::zeroed() };
    if unsafe { libc::statvfs(c_path.as_ptr(), &mut stat) } != 0 {
        return None;
    }
    Some(stat.f_bavail as u64 * stat.f_frsize as u64)
}

#[cfg(not(unix))]
fn free_space(_dir: &Path) -> Option<u64> {
    None
}

pub(crate) struct TempFileGuard<'a>(pub(crate) &'a Path, pub(crate) bool);

impl Drop for TempFileGuard<'_> {
    fn drop(&mut self) {
        if !self.1 {
            let _ = fs::remove_file(self.0);
        }
    }
}

pub(crate) fn part_path(target: &Path) -> PathBuf {
    let mut name = target
        .file_name()
        .map(|n| n.to_os_string())
        .unwrap_or_default();
    name.push(".zibzip-part");
    target.with_file_name(name)
}

pub(crate) fn commit_part(part: &Path, target: &Path) -> std::io::Result<()> {
    if let Ok(meta) = target.symlink_metadata()
        && meta.is_dir() {
            fs::remove_dir_all(target)?;
        }
    fs::rename(part, target)
}

pub(crate) fn create_target_dir(target: &Path) -> std::io::Result<()> {
    if let Ok(meta) = target.symlink_metadata()
        && !meta.is_dir() {
            let part = part_path(target);
            let _ = fs::remove_dir_all(&part);
            fs::create_dir(&part)?;
            let mut guard = TempFileGuard(&part, false);
            fs::rename(&part, target)?;
            guard.1 = true;
        }
    fs::create_dir_all(target)
}

pub(crate) fn ensure_parent_within_destination(
    dest_dir: &Path,
    dest_canonical: &Path,
    target: &Path,
) -> Result<(), String> {
    let mut ancestor = target.parent().unwrap_or(dest_dir);
    loop {
        match ancestor.canonicalize() {
            Ok(canonical) if canonical.starts_with(dest_canonical) => return Ok(()),
            Ok(_) => return Err("Zip-slip path traversal is unsupported".into()),
            Err(_) => {
                if ancestor == dest_dir {
                    return Err("Could not resolve extraction destination".into());
                }
                match ancestor.parent() {
                    Some(parent) if parent.starts_with(dest_dir) => ancestor = parent,
                    _ => return Err("Zip-slip path traversal is unsupported".into()),
                }
            }
        }
    }
}

pub(crate) fn set_modified(path: &Path, millis: Option<i64>) {
    let Some(millis) = millis.filter(|m| *m > 0) else {
        return;
    };
    let time = std::time::UNIX_EPOCH + std::time::Duration::from_millis(millis as u64);
    if let Ok(file) = fs::File::open(path) {
        let _ = file.set_times(fs::FileTimes::new().set_modified(time));
    }
}

#[cfg(unix)]
pub(crate) fn set_mode(path: &Path, mode: Option<u32>) {
    use std::os::unix::fs::PermissionsExt;
    if let Some(mode) = mode {
        let _ = fs::set_permissions(path, fs::Permissions::from_mode(mode & 0o777));
    }
}

#[cfg(not(unix))]
pub(crate) fn set_mode(_path: &Path, _mode: Option<u32>) {}

pub(crate) struct CountingReader<R> {
    pub(crate) inner: R,
    pub(crate) bytes_read: std::sync::Arc<std::sync::atomic::AtomicI64>,
}

impl<R: std::io::Read> std::io::Read for CountingReader<R> {
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        let n = self.inner.read(buf)?;
        self.bytes_read.fetch_add(n as i64, std::sync::atomic::Ordering::Relaxed);
        Ok(n)
    }
}

pub(crate) struct ProgressReader<'a, R, F> {
    pub(crate) inner: R,
    pub(crate) cancel_token: crate::CancelToken,
    pub(crate) total_bytes: i64,
    pub(crate) written_bytes: &'a mut i64,
    pub(crate) current_name: &'a str,
    pub(crate) on_progress: &'a mut F,
}

impl<R: std::io::Read, F: FnMut(i64, i64, &str) -> Result<(), ()>> std::io::Read
    for ProgressReader<'_, R, F>
{
    fn read(&mut self, buf: &mut [u8]) -> std::io::Result<usize> {
        if self.cancel_token.is_cancelled() {
            return Err(std::io::Error::other("Operation cancelled"));
        }
        let n = self.inner.read(buf)?;
        if n > 0 {
            *self.written_bytes += n as i64;
            if (self.on_progress)(*self.written_bytes, self.total_bytes, self.current_name).is_err() {
                return Err(std::io::Error::other("Operation cancelled"));
            }
        }
        Ok(n)
    }
}

pub fn list_entries(
    archive_path: &Path,
    password: Option<&str>,
) -> Result<Vec<ArchiveEntryData>, Box<dyn std::error::Error + Send + Sync>> {
    let file_name = archive_path
        .file_name()
        .map(|n| n.to_string_lossy())
        .unwrap_or_default();
    list_entries_with_format(archive_path, detect_format(&file_name), password)
}

pub fn list_entries_with_format(
    archive_path: &Path,
    format: Format,
    password: Option<&str>,
) -> Result<Vec<ArchiveEntryData>, Box<dyn std::error::Error + Send + Sync>> {
    let file_name = archive_path
        .file_name()
        .map(|n| n.to_string_lossy())
        .unwrap_or_default();

    match format {
        Format::Zip => zip::list_zip(archive_path),
        Format::SevenZ => sevenz::list_sevenz(archive_path, password),
        Format::Tar => tar::list_tar(archive_path, format),
        Format::TarGz | Format::TarBz2 | Format::TarXz | Format::TarZst => {
            tar::list_tar(archive_path, format)
        }
        Format::Gz | Format::Bz2 | Format::Xz | Format::Zst => {
            let meta = fs::metadata(archive_path)?;
            let stem = strip_format_suffix(&file_name, format);
            let name = if stem.is_empty() { "output" } else { stem };
            let mod_time = meta
                .modified()
                .ok()
                .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
                .map(|d| d.as_millis() as i64)
                .unwrap_or(0);

            Ok(vec![ArchiveEntryData {
                path: name.to_string(),
                is_directory: false,
                size: -1,
                compressed_size: meta.len() as i64,
                last_modified: mod_time,
                is_encrypted: false,
            }])
        }
        Format::Rar => rar::list_rar(archive_path),
        Format::Unknown => Err(format!("Unsupported archive format: {}", file_name).into()),
    }
}

pub fn extract_archive(
    archive_path: &Path,
    dest_dir: &Path,
    selection: Option<&[String]>,
    base_path: &str,
    password: Option<&str>,
    conflict_policy: i32, // 0: KeepBoth, 1: Overwrite, 2: Skip
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    let file_name = archive_path
        .file_name()
        .map(|n| n.to_string_lossy())
        .unwrap_or_default();
    extract_archive_with_format(
        archive_path,
        dest_dir,
        selection,
        base_path,
        password,
        detect_format(&file_name),
        conflict_policy,
        cancel_token,
        on_progress,
    )
}

pub fn extract_archive_with_format(
    archive_path: &Path,
    dest_dir: &Path,
    selection: Option<&[String]>,
    base_path: &str,
    password: Option<&str>,
    format: Format,
    conflict_policy: i32, // 0: KeepBoth, 1: Overwrite, 2: Skip
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    extract_archive_with_conflict(
        archive_path,
        dest_dir,
        selection,
        base_path,
        password,
        format,
        conflict_policy,
        cancel_token,
        on_progress,
        |_, _, _, _, _| 0,
    )
}

pub fn extract_archive_with_conflict(
    archive_path: &Path,
    dest_dir: &Path,
    selection: Option<&[String]>,
    base_path: &str,
    password: Option<&str>,
    format: Format,
    conflict_policy: i32, // 0: KeepBoth, 1: Overwrite, 2: Skip, 3: Ask
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
    on_conflict: impl FnMut(&str, i64, i64, i64, i64) -> i32,
) -> Result<i32, Box<dyn std::error::Error + Send + Sync>> {
    fs::create_dir_all(dest_dir)?;
    let file_name = archive_path
        .file_name()
        .map(|n| n.to_string_lossy())
        .unwrap_or_default();

    let base = base_path.trim_matches('/');

    let match_fn = move |path: &str| -> bool {
        if let Some(sel) = selection {
            for s in sel {
                let s_clean = s.trim_matches('/');
                if path == s_clean || path.starts_with(&format!("{}/", s_clean)) {
                    return true;
                }
            }
            false
        } else {
            true
        }
    };

    let rel_fn = move |path: &str| -> String {
        if base.is_empty() {
            path.to_string()
        } else if let Some(stripped) = path.strip_prefix(base) {
            stripped.trim_matches('/').to_string()
        } else {
            path.to_string()
        }
    };

    let dest_canonical = dest_dir.canonicalize()?;
    let active_policy = std::cell::Cell::new(conflict_policy);
    let conflict_cb = std::cell::RefCell::new(on_conflict);
    let resolve_target = |rel_path: &str, is_dir_entry: bool, incoming_size: i64, incoming_modified: i64| -> Result<Option<PathBuf>, String> {
        if rel_path.is_empty() {
            return Ok(None);
        }
        let rel = Path::new(rel_path);
        for comp in rel.components() {
            match comp {
                std::path::Component::Normal(_) | std::path::Component::CurDir => {}
                _ => return Err("Zip-slip path traversal is unsupported".into()),
            }
        }
        let target = dest_dir.join(rel);
        ensure_parent_within_destination(dest_dir, &dest_canonical, &target)?;

        let exists = target.symlink_metadata().is_ok();
        if !exists {
            return Ok(Some(target));
        }
        if target.is_dir() && is_dir_entry {
            return Ok(Some(target));
        }

        let policy = match active_policy.get() {
            3 => {
                if cancel_token.is_cancelled() {
                    return Err("Operation cancelled".into());
                }
                let meta = fs::metadata(&target).ok();
                let existing_size = meta.as_ref().map(|m| m.len() as i64).unwrap_or(0);
                let existing_modified = meta
                    .as_ref()
                    .and_then(|m| m.modified().ok())
                    .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
                    .map(|d| d.as_millis() as i64)
                    .unwrap_or(0);
                let display_name = target
                    .file_name()
                    .map(|n| n.to_string_lossy().into_owned())
                    .unwrap_or_else(|| rel_path.to_string());
                let code = (conflict_cb.borrow_mut())(
                    &display_name,
                    existing_size,
                    existing_modified,
                    incoming_size,
                    incoming_modified,
                );
                let action = code & 0x0F;
                let apply_all = (code & 0x10) != 0;
                if action == 3 || cancel_token.is_cancelled() {
                    return Err("Operation cancelled".into());
                }
                if apply_all && matches!(action, 0..=2) {
                    active_policy.set(action);
                }
                action
            }
            other => other,
        };

        Ok(match policy {
            1 => Some(target),
            2 => None,
            _ => {
                let parent = target.parent().unwrap_or(dest_dir);
                let file_name = target.file_name().ok_or("Invalid file name")?;
                Some(crate::file_ops::unique_child_path(parent, file_name))
            }
        })
    };

    match format {
        Format::Zip => zip::extract_zip(
            archive_path,
            dest_dir,
            password,
            &match_fn,
            &rel_fn,
            &resolve_target,
            cancel_token,
            on_progress,
        ),
        Format::SevenZ => sevenz::extract_sevenz(
            archive_path,
            dest_dir,
            password,
            &match_fn,
            &rel_fn,
            &resolve_target,
            cancel_token,
            on_progress,
        ),
        Format::Tar | Format::TarGz | Format::TarBz2 | Format::TarXz | Format::TarZst => {
            tar::extract_tar(
                archive_path,
                dest_dir,
                format,
                &match_fn,
                &rel_fn,
                &resolve_target,
                cancel_token,
                on_progress,
            )
        }
        Format::Gz | Format::Bz2 | Format::Xz | Format::Zst => single::extract_single(
            archive_path,
            dest_dir,
            format,
            &rel_fn,
            &resolve_target,
            cancel_token,
            on_progress,
        ),
        Format::Rar => rar::extract_rar(
            archive_path,
            dest_dir,
            password,
            &match_fn,
            &rel_fn,
            &resolve_target,
            cancel_token,
            on_progress,
        ),
        Format::Unknown => Err(format!("Unsupported format: {}", file_name).into()),
    }
}

pub fn create_archive(
    sources: &[PathBuf],
    output_path: &Path,
    format_str: &str,
    level: i32,
    password: Option<&str>,
    cancel_token: crate::CancelToken,
    on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i64, Box<dyn std::error::Error + Send + Sync>> {
    create_archive_with_options(
        sources,
        output_path,
        format_str,
        level,
        password,
        false,
        cancel_token,
        on_progress,
    )
}

pub fn create_archive_with_options(
    sources: &[PathBuf],
    output_path: &Path,
    format_str: &str,
    level: i32,
    password: Option<&str>,
    encrypt_header: bool,
    cancel_token: crate::CancelToken,
    mut on_progress: impl FnMut(i64, i64, &str) -> Result<(), ()>,
) -> Result<i64, Box<dyn std::error::Error + Send + Sync>> {
    let parent = output_path
        .parent()
        .ok_or("Invalid destination directory")?;
    fs::create_dir_all(parent)?;

    let part_path = output_path.with_extension(format!(
        "{}.part",
        output_path
            .extension()
            .map(|e| e.to_string_lossy())
            .unwrap_or_default()
    ));

    let mut total_bytes = 0i64;
    for src in sources {
        for entry in WalkDir::new(src) {
            if cancel_token.is_cancelled() {
                return Err("Operation cancelled".into());
            }
            if let Ok(entry) = entry {
                let p = entry.path();
                if p == output_path || p == part_path {
                    continue;
                }
                if entry.file_type().is_file()
                    && let Ok(meta) = entry.metadata() {
                        total_bytes += meta.len() as i64;
                    }
            }
        }
    }

    ensure_free_space(parent, total_bytes)?;

    let result = match format_str.to_ascii_uppercase().as_str() {
        "ZIP" => zip::create_zip(
            sources,
            output_path,
            &part_path,
            level,
            password,
            total_bytes,
            cancel_token,
            &mut on_progress,
        ),
        "7Z" => sevenz::create_sevenz(
            sources,
            output_path,
            &part_path,
            level,
            password,
            encrypt_header,
            total_bytes,
            cancel_token,
            &mut on_progress,
        ),
        "TAR" | "TAR.GZ" | "TAR.BZ2" | "TAR.XZ" | "TAR.ZST" => tar::create_tar(
            sources,
            output_path,
            &part_path,
            format_str,
            level,
            total_bytes,
            cancel_token,
            &mut on_progress,
        ),
        "GZ" | "BZ2" | "XZ" | "ZST" => single::create_single(
            sources,
            &part_path,
            format_str,
            level,
            total_bytes,
            cancel_token,
            &mut on_progress,
        ),
        "RAR" => rar::create_rar(
            sources,
            output_path,
            &part_path,
            level,
            password,
            total_bytes,
            cancel_token,
            &mut on_progress,
        ),
        _ => Err(format!("Unsupported format: {}", format_str).into()),
    };

    match result {
        Ok(bytes) => {
            if cancel_token.is_cancelled() {
                let _ = fs::remove_file(&part_path);
                return Err("Operation cancelled".into());
            }
            fs::rename(&part_path, output_path)?;
            Ok(bytes)
        }
        Err(e) => {
            let _ = fs::remove_file(&part_path);
            Err(e)
        }
    }
}
