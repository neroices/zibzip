use super::*;
use crate::CancelToken;
use std::fs;

#[test]
fn test_roundtrip_all_formats() {
    let temp_dir = std::env::temp_dir().join("zibzip_rust_test");
    let _ = fs::remove_dir_all(&temp_dir);
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    fs::write(src_dir.join("a.txt"), b"hello").unwrap();
    let sub = src_dir.join("sub");
    fs::create_dir_all(&sub).unwrap();
    fs::write(sub.join("b.bin"), vec![42u8; 300_000]).unwrap();
    fs::write(sub.join("empty.txt"), b"").unwrap();

    let formats = [
        ("out.zip", "ZIP"),
        ("out.7z", "7Z"),
        ("out.tar", "TAR"),
        ("out.tar.gz", "TAR.GZ"),
        ("out.tar.bz2", "TAR.BZ2"),
        ("out.tar.xz", "TAR.XZ"),
        ("out.tar.zst", "TAR.ZST"),
    ];

    for (fname, fmt) in formats {
        println!("Testing format: {}", fmt);
        let out_archive = temp_dir.join(fname);
        let sources = vec![src_dir.clone()];
        let res = create_archive(
            &sources,
            &out_archive,
            fmt,
            3,
            None,
            CancelToken::null(),
            |_, _, _| Ok(()),
        );
        assert!(
            res.is_ok(),
            "Failed to create format {}: {:?}",
            fmt,
            res.err()
        );

        let entries = list_entries(&out_archive, None).unwrap();
        assert!(
            entries.iter().any(|e| e.path == "src/a.txt"),
            "{}: a.txt listed (actual: {:?})",
            fmt,
            entries.iter().map(|e| &e.path).collect::<Vec<_>>()
        );

        let extract_dest = temp_dir.join(format!("dest_{}", fmt));
        let extract_res = extract_archive(
            &out_archive,
            &extract_dest,
            None,
            "",
            None,
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        );
        assert!(
            extract_res.is_ok(),
            "Failed to extract {}: {:?}",
            fmt,
            extract_res.err()
        );
        assert_eq!(fs::read(extract_dest.join("src/a.txt")).unwrap(), b"hello");
    }
    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_roundtrip_single_formats() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_single_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src_file = temp_dir.join("note.txt");
    fs::write(&src_file, b"single stream payload").unwrap();

    let single_formats = [
        ("note.txt.gz", "GZ"),
        ("note.txt.bz2", "BZ2"),
        ("note.txt.xz", "XZ"),
        ("note.txt.zst", "ZST"),
    ];

    for (fname, fmt) in single_formats {
        println!("Testing single format: {}", fmt);
        let out_archive = temp_dir.join(fname);
        let sources = vec![src_file.clone()];
        let res = create_archive(
            &sources,
            &out_archive,
            fmt,
            3,
            None,
            CancelToken::null(),
            |_, _, _| Ok(()),
        );
        assert!(
            res.is_ok(),
            "Failed to create single format {}: {:?}",
            fmt,
            res.err()
        );

        let entries = list_entries(&out_archive, None).unwrap();
        assert_eq!(entries.len(), 1);
        assert_eq!(entries[0].path, "note.txt");

        let extract_dest = temp_dir.join(format!("dest_{}", fmt));
        let extract_res = extract_archive(
            &out_archive,
            &extract_dest,
            None,
            "",
            None,
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        );
        assert!(
            extract_res.is_ok(),
            "Failed to extract {}: {:?}",
            fmt,
            extract_res.err()
        );
        assert_eq!(
            fs::read(extract_dest.join("note.txt")).unwrap(),
            b"single stream payload"
        );
    }
    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_add_zip_entries_preserves_hierarchy() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_add_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let zip_path = temp_dir.join("test.zip");

    // Create initial zip
    let init_file = temp_dir.join("init.txt");
    fs::write(&init_file, b"initial").unwrap();
    create_archive(
        &[init_file],
        &zip_path,
        "ZIP",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    // Create a folder tree to add: folder/sub/child.txt
    let folder = temp_dir.join("folder");
    let sub = folder.join("sub");
    fs::create_dir_all(&sub).unwrap();
    fs::write(sub.join("child.txt"), b"nested child").unwrap();

    // Add folder to zip root
    let added = add_zip_entries(
        &zip_path,
        "",
        &[folder],
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert!(added >= 1);

    let entries = list_entries(&zip_path, None).unwrap();
    let paths: Vec<String> = entries.into_iter().map(|e| e.path).collect();
    assert!(
        paths.iter().any(|p| p == "folder/sub/child.txt"),
        "Expected folder/sub/child.txt in zip, got: {:?}",
        paths
    );

    // Test removing entries
    let removed = remove_zip_entries(
        &zip_path,
        &["folder/sub/child.txt".to_string()],
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(removed, 1);

    let entries_after_remove = list_entries(&zip_path, None).unwrap();
    assert!(!entries_after_remove.iter().any(|e| e.path == "folder/sub/child.txt"));
    assert!(entries_after_remove.iter().any(|e| e.path == "init.txt"));

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_tar_preserves_mtime() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_tar_mtime_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let test_file = temp_dir.join("test.txt");
    fs::write(&test_file, b"content").unwrap();
    let tar_path = temp_dir.join("test.tar");

    create_archive(
        &[test_file],
        &tar_path,
        "TAR",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let entries = list_entries(&tar_path, None).unwrap();
    assert_eq!(entries.len(), 1);
    assert!(entries[0].last_modified > 0, "Tar entry must have non-zero last_modified");

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_zip_part_extension_editing() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_zip_part_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let zip_path = temp_dir.join("test.zip.part");

    let init_file = temp_dir.join("init.txt");
    fs::write(&init_file, b"initial payload").unwrap();
    create_archive(
        &[init_file],
        &zip_path,
        "ZIP",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let extra_file = temp_dir.join("extra.txt");
    fs::write(&extra_file, b"extra payload").unwrap();

    // Adding entries to an archive named .part must not truncate it to 0 bytes
    let added = add_zip_entries(
        &zip_path,
        "",
        &[extra_file],
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(added, 1);

    {
        let file = std::fs::File::open(&zip_path).unwrap();
        let mut archive = ::zip::ZipArchive::new(file).unwrap();
        assert_eq!(archive.len(), 2);
        let names: Vec<String> = (0..archive.len())
            .map(|i| archive.by_index(i).unwrap().name().unwrap().to_string())
            .collect();
        assert!(names.iter().any(|n| n == "init.txt"));
        assert!(names.iter().any(|n| n == "extra.txt"));
    }

    let removed = remove_zip_entries(
        &zip_path,
        &["extra.txt".to_string()],
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(removed, 1);

    {
        let file = std::fs::File::open(&zip_path).unwrap();
        let mut archive = ::zip::ZipArchive::new(file).unwrap();
        assert_eq!(archive.len(), 1);
        let name = archive.by_index(0).unwrap().name().unwrap().to_string();
        assert_eq!(name, "init.txt");
    }

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_archive_creation_into_self() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_self_pack_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    fs::write(src_dir.join("file.txt"), b"test content").unwrap();

    // Create archive directly inside the folder being compressed
    let out_archive = src_dir.join("out.zip");
    create_archive(
        &[src_dir.clone()],
        &out_archive,
        "ZIP",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let entries = list_entries(&out_archive, None).unwrap();
    let paths: Vec<String> = entries.into_iter().map(|e| e.path).collect();
    // Must NOT contain out.zip or out.zip.part inside the archive
    assert!(paths.iter().any(|p| p.ends_with("file.txt")));
    assert!(!paths.iter().any(|p| p.contains("out.zip")));

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_zip_extract_with_password_on_directories_and_mixed_entries() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_zip_pw_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    let sub_dir = src_dir.join("subdir");
    fs::create_dir_all(&sub_dir).unwrap();
    fs::write(sub_dir.join("nested.txt"), b"nested content").unwrap();
    fs::write(src_dir.join("root.txt"), b"root content").unwrap();

    let out_archive = temp_dir.join("pw.zip");
    create_archive(
        &[src_dir.clone()],
        &out_archive,
        "ZIP",
        3,
        Some("secret123"),
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let dest_dir = temp_dir.join("dest");
    let extract_res = extract_archive(
        &out_archive,
        &dest_dir,
        None,
        "",
        Some("secret123"),
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    );
    assert!(
        extract_res.is_ok(),
        "Failed to extract password protected zip: {:?}",
        extract_res.err()
    );
    assert_eq!(
        fs::read(dest_dir.join("src/subdir/nested.txt")).unwrap(),
        b"nested content"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_tar_symlink_traversal_rejected() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_tar_slip_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let tar_path = temp_dir.join("slip.tar");

    {
        let tar_file = fs::File::create(&tar_path).unwrap();
        let mut builder = ::tar::Builder::new(tar_file);

        let mut header = ::tar::Header::new_gnu();
        header.set_entry_type(::tar::EntryType::Symlink);
        header.set_size(0);
        header.set_cksum();
        builder
            .append_link(&mut header, "evil_link", "../../outside_target")
            .unwrap();
        builder.finish().unwrap();
    }

    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&dest_dir).unwrap();
    let res = extract_archive(
        &tar_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    );
    assert!(res.is_err(), "Extraction of traversal symlink should fail");

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_sevenz_extraction_cancellation_from_progress() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_sevenz_cancel_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    let file_path = src_dir.join("data.txt");
    fs::write(&file_path, b"some non-trivial payload data to extract").unwrap();

    let archive_path = temp_dir.join("test.7z");
    create_archive(
        &[file_path],
        &archive_path,
        "7z",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Should create test 7z archive");

    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&dest_dir).unwrap();

    let res = extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Err(()), // Trigger cancellation immediately on progress
    );

    assert!(res.is_err(), "Extraction must fail when cancelled via progress");
    let err_str = res.err().unwrap().to_string();
    assert!(
        err_str.to_lowercase().contains("cancelled"),
        "Error message should mention cancellation: {}",
        err_str
    );

    let extracted_target = dest_dir.join("data.txt");
    assert!(
        !extracted_target.exists(),
        "Partial extracted target file must be cleaned up on cancellation"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_extract_file_collides_with_existing_dir() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_collision_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    let file_path = src_dir.join("conflict_item");
    fs::write(&file_path, b"file payload").unwrap();

    let archive_path = temp_dir.join("test.zip");
    create_archive(
        &[file_path],
        &archive_path,
        "zip",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Should create test zip archive");

    // Case 1: KeepBoth (policy 0) when dest has a directory named conflict_item
    let dest_dir = temp_dir.join("dest_keepboth");
    fs::create_dir_all(&dest_dir).unwrap();
    fs::create_dir_all(dest_dir.join("conflict_item")).unwrap();

    let res = extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    );
    assert!(
        res.is_ok(),
        "KeepBoth extraction should succeed despite collision with dir"
    );
    assert!(dest_dir.join("conflict_item").is_dir());
    assert_eq!(
        fs::read(dest_dir.join("conflict_item (1)")).unwrap(),
        b"file payload"
    );

    // Case 2: Overwrite (policy 1) when dest has a directory named conflict_item
    let dest_dir_overwrite = temp_dir.join("dest_overwrite");
    fs::create_dir_all(&dest_dir_overwrite).unwrap();
    fs::create_dir_all(dest_dir_overwrite.join("conflict_item")).unwrap();

    let res = extract_archive(
        &archive_path,
        &dest_dir_overwrite,
        None,
        "",
        None,
        1,
        CancelToken::null(),
        |_, _, _| Ok(()),
    );
    assert!(
        res.is_ok(),
        "Overwrite extraction should succeed by replacing dir with file"
    );
    assert!(dest_dir_overwrite.join("conflict_item").is_file());
    assert_eq!(
        fs::read(dest_dir_overwrite.join("conflict_item")).unwrap(),
        b"file payload"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_sevenz_list_encrypted_entry() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_sevenz_enc_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src_file = temp_dir.join("secret.txt");
    fs::write(&src_file, b"top secret data").unwrap();

    let archive_path = temp_dir.join("encrypted.7z");
    sevenz_rust::compress_to_path_encrypted(&src_file, &archive_path, "password123".into())
        .expect("Should compress with password");

    // Case 1: When header is encrypted, listing with password reveals entries with is_encrypted = true
    let entries = list_entries(&archive_path, Some("password123"))
        .expect("Should list entries with password");
    assert!(!entries.is_empty(), "Entries list should not be empty");
    let entry = entries
        .iter()
        .find(|e| e.path.contains("secret.txt"))
        .unwrap();
    assert!(
        entry.is_encrypted,
        "7z entry in password-protected archive should be flagged as is_encrypted: true"
    );

    // Case 2: 7z archive with unencrypted header but encrypted content
    let unencrypted_header_path = temp_dir.join("enc_content_plain_header.7z");
    {
        let file = fs::File::create(&unencrypted_header_path).unwrap();
        let mut sz = sevenz_rust::ArchiveWriter::new(file).unwrap();
        sz.set_encrypt_header(false);
        sz.set_content_methods(vec![
            sevenz_rust::encoder_options::AesEncoderOptions::new("password123".into()).into(),
            sevenz_rust::EncoderMethod::LZMA2.into(),
        ]);
        sz.push_archive_entry(
            sevenz_rust::ArchiveEntry::from_path(&src_file, "secret.txt".to_string()),
            Some(fs::File::open(&src_file).unwrap()),
        )
        .unwrap();
        sz.finish().unwrap();
    }

    let entries_plain_hdr = list_entries(&unencrypted_header_path, None)
        .expect("Should list entries without password when header is unencrypted");
    assert!(!entries_plain_hdr.is_empty());
    let entry = entries_plain_hdr
        .iter()
        .find(|e| e.path.contains("secret.txt"))
        .unwrap();
    assert!(
        entry.is_encrypted,
        "7z entry with encrypted content should have is_encrypted: true without password"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_extract_compound_extension_collision_keep_both() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_compound_col_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    let file_path = src_dir.join("backup.tar.gz");
    fs::write(&file_path, b"tar gz payload").unwrap();

    let archive_path = temp_dir.join("test.zip");
    create_archive(
        &[file_path],
        &archive_path,
        "zip",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Should create test zip archive");

    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&dest_dir).unwrap();
    fs::write(dest_dir.join("backup.tar.gz"), b"existing file").unwrap();

    let res = extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    );
    assert!(
        res.is_ok(),
        "KeepBoth extraction should succeed on compound extension conflict"
    );
    assert_eq!(
        fs::read(dest_dir.join("backup (1).tar.gz")).unwrap(),
        b"tar gz payload"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_rar_roundtrip_and_mtime() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_rar_test_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    let sub_dir = src_dir.join("nested");
    fs::create_dir_all(&sub_dir).unwrap();
    fs::write(src_dir.join("hello.txt"), b"rar payload").unwrap();
    fs::write(sub_dir.join("data.bin"), vec![7u8; 64 * 1024]).unwrap();

    let rar_path = temp_dir.join("bundle.rar");
    create_archive(
        &[src_dir],
        &rar_path,
        "RAR",
        3,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Failed to create RAR archive");

    let entries = list_entries(&rar_path, None).expect("Failed to list RAR archive");
    let hello_entry = entries
        .iter()
        .find(|e| e.path == "src/hello.txt")
        .expect("Missing src/hello.txt in RAR listing");
    assert!(
        hello_entry.last_modified > 0,
        "RAR entry should preserve non-zero last_modified"
    );
    assert!(entries.iter().any(|e| e.path == "src/nested/data.bin"));

    let dest_dir = temp_dir.join("dest");
    let count = extract_archive(
        &rar_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Failed to extract RAR archive");
    assert!(count >= 2);
    assert_eq!(fs::read(dest_dir.join("src/hello.txt")).unwrap(), b"rar payload");
    assert_eq!(
        fs::read(dest_dir.join("src/nested/data.bin")).unwrap(),
        vec![7u8; 64 * 1024]
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_zip_datetime_millis() {
    let dt = ::zip::DateTime::from_date_and_time(2024, 1, 2, 3, 4, 4).unwrap();
    assert_eq!(1_704_164_644_000, super::zip::datetime_millis(dt));
}

#[test]
#[cfg(unix)]
fn test_archive_roundtrip_preserves_mode() {
    use std::os::unix::fs::PermissionsExt;

    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_mode_test_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src = temp_dir.join("secret.sh");
    fs::write(&src, b"#!/bin/sh\n").unwrap();
    fs::set_permissions(&src, fs::Permissions::from_mode(0o750)).unwrap();

    for (file_name, format) in [("mode.zip", "ZIP"), ("mode.tar", "TAR")] {
        let archive_path = temp_dir.join(file_name);
        create_archive(
            &[src.clone()],
            &archive_path,
            format,
            0,
            None,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .unwrap();

        let dest_dir = temp_dir.join(format!("dest_{}", format));
        extract_archive(
            &archive_path,
            &dest_dir,
            None,
            "",
            None,
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .unwrap();

        let mode = fs::metadata(dest_dir.join("secret.sh"))
            .unwrap()
            .permissions()
            .mode()
            & 0o777;
        assert_eq!(mode, 0o750, "{} did not preserve the file mode", format);
    }

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_zip_roundtrip_preserves_mtime() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_zip_mtime_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let test_file = temp_dir.join("old-photo.jpg");
    fs::write(&test_file, b"photo").unwrap();
    let stamp = std::time::UNIX_EPOCH + std::time::Duration::from_secs(1_600_000_000);
    fs::File::options()
        .write(true)
        .open(&test_file)
        .unwrap()
        .set_times(fs::FileTimes::new().set_modified(stamp))
        .unwrap();

    let archive_path = temp_dir.join("photo.zip");
    create_archive(
        &[test_file],
        &archive_path,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let entries = list_entries(&archive_path, None).unwrap();
    assert_eq!(entries.len(), 1);
    assert_eq!(entries[0].last_modified / 1000, 1_600_000_000);

    let dest_dir = temp_dir.join("dest");
    extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    let extracted = dest_dir.join("old-photo.jpg");
    let modified = fs::metadata(&extracted).unwrap().modified().unwrap();
    assert_eq!(
        modified.duration_since(std::time::UNIX_EPOCH).unwrap().as_secs(),
        1_600_000_000
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_copy_files_preserves_mtime() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_copy_mtime_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&src_dir).unwrap();
    fs::create_dir_all(&dest_dir).unwrap();
    let src = src_dir.join("note.txt");
    fs::write(&src, b"note").unwrap();
    let stamp = std::time::UNIX_EPOCH + std::time::Duration::from_secs(1_500_000_000);
    fs::File::options()
        .write(true)
        .open(&src)
        .unwrap()
        .set_times(fs::FileTimes::new().set_modified(stamp))
        .unwrap();

    let target = dest_dir.join("note.txt");
    crate::file_ops::copy_files(
        &[src],
        &[target.clone()],
        &dest_dir,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let modified = fs::metadata(&target).unwrap().modified().unwrap();
    assert_eq!(
        modified.duration_since(std::time::UNIX_EPOCH).unwrap().as_secs(),
        1_500_000_000
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_ensure_free_space_rejects_impossible_size() {
    let err = super::ensure_free_space(&std::env::temp_dir(), i64::MAX / 2).unwrap_err();
    assert!(
        err.to_string().contains("No space left"),
        "unexpected error: {}",
        err
    );
}

#[test]
fn test_cancelled_overwrite_keeps_existing_file() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_overwrite_cancel_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    let src_file = src_dir.join("payload.bin");
    fs::write(&src_file, vec![9u8; 1024 * 1024]).unwrap();

    let archive_path = temp_dir.join("test.zip");
    create_archive(
        &[src_file],
        &archive_path,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&dest_dir).unwrap();
    let target = dest_dir.join("payload.bin");
    fs::write(&target, b"original content").unwrap();

    let res = extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        1,
        CancelToken::null(),
        |_, _, _| Err(()),
    );

    assert!(res.is_err(), "Extraction must stop when cancelled");
    assert_eq!(fs::read(&target).unwrap(), b"original content");
    assert!(
        !dest_dir.join("payload.bin.zibzip-part").exists(),
        "Staging file must be removed when extraction fails"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_extract_name_containing_double_dots() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_double_dots_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    fs::write(src_dir.join("holiday..2024.txt"), b"vacation").unwrap();

    let archive_path = temp_dir.join("test.zip");
    create_archive(
        &[src_dir],
        &archive_path,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let dest_dir = temp_dir.join("dest");
    extract_archive(
        &archive_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("Names containing two dots are not path traversal");
    assert_eq!(
        fs::read(dest_dir.join("src/holiday..2024.txt")).unwrap(),
        b"vacation"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
#[cfg(unix)]
fn test_extract_rejects_symlink_parent_escape() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_symlink_parent_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_root = temp_dir.join("src");
    let escape_dir = src_root.join("escape");
    fs::create_dir_all(&escape_dir).unwrap();
    fs::write(escape_dir.join("pwned.txt"), b"escaped").unwrap();

    for (archive_name, format) in [("trap.zip", "ZIP"), ("trap.tar", "TAR")] {
        let archive_path = temp_dir.join(archive_name);
        create_archive(
            &[escape_dir.clone()],
            &archive_path,
            format,
            0,
            None,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .unwrap();

        let dest_dir = temp_dir.join(format!("dest_{format}"));
        let outside = temp_dir.join(format!("outside_{format}"));
        fs::create_dir_all(&dest_dir).unwrap();
        fs::create_dir_all(&outside).unwrap();
        std::os::unix::fs::symlink(&outside, dest_dir.join("escape")).unwrap();

        let res = extract_archive(
            &archive_path,
            &dest_dir,
            None,
            "",
            None,
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        );
        assert!(res.is_err(), "{} must reject writes through escaping symlink", format);
        assert!(
            !outside.join("pwned.txt").exists(),
            "{} escaped the destination directory",
            format
        );
    }

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_create_deduplicates_same_named_sources() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_dedup_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let dir_a = temp_dir.join("a");
    let dir_b = temp_dir.join("b");
    fs::create_dir_all(&dir_a).unwrap();
    fs::create_dir_all(&dir_b).unwrap();
    let first = dir_a.join("same.txt");
    let second = dir_b.join("same.txt");
    fs::write(&first, b"first").unwrap();
    fs::write(&second, b"second").unwrap();

    for (name, format) in [
        ("out.zip", "ZIP"),
        ("out.tar", "TAR"),
        ("out.tar.xz", "TAR.XZ"),
        ("out.7z", "7Z"),
    ] {
        let archive_path = temp_dir.join(name);
        create_archive(
            &[first.clone(), second.clone()],
            &archive_path,
            format,
            1,
            None,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .unwrap_or_else(|e| panic!("{} creation failed: {}", format, e));

        let entries = list_entries(&archive_path, None).unwrap();
        let same: Vec<_> = entries.iter().filter(|e| e.path == "same.txt").collect();
        assert_eq!(same.len(), 1, "{} wrote duplicate paths", format);

        let dest_dir = temp_dir.join(format!("dest_{format}"));
        extract_archive(
            &archive_path,
            &dest_dir,
            None,
            "",
            None,
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .unwrap();
        assert_eq!(fs::read(dest_dir.join("same.txt")).unwrap(), b"first");
    }

    let init_file = temp_dir.join("init.txt");
    fs::write(&init_file, b"initial").unwrap();
    let zip_path = temp_dir.join("edit.zip");
    create_archive(
        &[init_file],
        &zip_path,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    let added_a = dir_a.join("added.txt");
    let added_b = dir_b.join("added.txt");
    fs::write(&added_a, b"first added").unwrap();
    fs::write(&added_b, b"second added").unwrap();
    let added = add_zip_entries(
        &zip_path,
        "",
        &[added_a, added_b],
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(added, 1);
    let entries = list_entries(&zip_path, None).unwrap();
    let added_matches: Vec<_> = entries.iter().filter(|e| e.path == "added.txt").collect();
    assert_eq!(added_matches.len(), 1);
    let dest_dir = temp_dir.join("dest_added");
    extract_archive(
        &zip_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(fs::read(dest_dir.join("added.txt")).unwrap(), b"first added");

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_tar_extract_hard_link_entry() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_hardlink_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let tar_path = temp_dir.join("links.tar");
    {
        let tar_file = fs::File::create(&tar_path).unwrap();
        let mut builder = ::tar::Builder::new(tar_file);

        let mut header = ::tar::Header::new_gnu();
        header.set_size(11);
        header.set_mode(0o644);
        header.set_entry_type(::tar::EntryType::Regular);
        header.set_cksum();
        builder
            .append_data(&mut header, "real.txt", &mut &b"linked data"[..])
            .unwrap();

        let mut link_header = ::tar::Header::new_gnu();
        link_header.set_size(0);
        link_header.set_entry_type(::tar::EntryType::Link);
        link_header.set_cksum();
        builder
            .append_link(&mut link_header, "alias.txt", "real.txt")
            .unwrap();
        builder.finish().unwrap();
    }

    let dest_dir = temp_dir.join("dest");
    fs::create_dir_all(&dest_dir).unwrap();
    let count = extract_archive(
        &tar_path,
        &dest_dir,
        None,
        "",
        None,
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .expect("hard link entry should extract");
    assert_eq!(count, 2);
    assert_eq!(fs::read(dest_dir.join("real.txt")).unwrap(), b"linked data");
    assert_eq!(fs::read(dest_dir.join("alias.txt")).unwrap(), b"linked data");

    #[cfg(unix)]
    {
        use std::os::unix::fs::MetadataExt;
        let real = fs::metadata(dest_dir.join("real.txt")).unwrap();
        let alias = fs::metadata(dest_dir.join("alias.txt")).unwrap();
        assert_eq!(real.ino(), alias.ino(), "alias should be a hard link");
    }

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_tar_xz_cancel_during_compression_cleans_temp() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_tar_xz_cancel_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let source = temp_dir.join("large.bin");
    let source_len = 1024 * 1024;
    fs::write(&source, vec![3u8; source_len]).unwrap();
    let archive_path = temp_dir.join("cancel.tar.xz");

    let res = create_archive(
        &[source],
        &archive_path,
        "TAR.XZ",
        1,
        None,
        CancelToken::null(),
        |done, _, _| {
            if done > source_len as i64 {
                Err(())
            } else {
                Ok(())
            }
        },
    );
    assert!(res.is_err(), "cancellation during XZ compression must fail");
    assert!(!archive_path.exists());
    let leftovers: Vec<String> = fs::read_dir(&temp_dir)
        .unwrap()
        .filter_map(|e| e.ok())
        .map(|e| e.file_name().to_string_lossy().to_string())
        .filter(|name| name.starts_with("cancel.tar.xz"))
        .collect();
    assert!(leftovers.is_empty(), "temporary files left behind: {:?}", leftovers);

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_zip_edit_cancellation_interrupts_large_copy() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_zip_edit_cancel_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let big_file = temp_dir.join("big.bin");
    fs::write(&big_file, vec![5u8; 1024 * 1024]).unwrap();

    let zip_path = temp_dir.join("data.zip");
    create_archive(
        &[big_file.clone()],
        &zip_path,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    let before = list_entries(&zip_path, None).unwrap();
    assert_eq!(before.len(), 1);

    let remove_res = remove_zip_entries(
        &zip_path,
        &["missing.txt".to_string()],
        CancelToken::null(),
        |_, _, _| Err(()),
    );
    assert!(remove_res.is_err(), "remove must stop when progress fails");
    let after_remove = list_entries(&zip_path, None).unwrap();
    assert_eq!(after_remove.len(), 1);
    assert!(!temp_dir.join("data.zip.tmp_edit").exists());

    let add_res = add_zip_entries(
        &zip_path,
        "",
        &[big_file.clone()],
        0,
        None,
        CancelToken::null(),
        |_, _, _| Err(()),
    );
    assert!(add_res.is_err(), "add must stop when progress fails");
    let after_add = list_entries(&zip_path, None).unwrap();
    assert_eq!(after_add.len(), 1);
    assert!(!temp_dir.join("data.zip.tmp_edit").exists());

    let empty_zip = temp_dir.join("empty.zip");
    create_archive(
        &[],
        &empty_zip,
        "ZIP",
        0,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    let append_res = add_zip_entries(
        &empty_zip,
        "",
        &[big_file],
        0,
        None,
        CancelToken::null(),
        |_, _, _| Err(()),
    );
    assert!(append_res.is_err(), "append must stop when progress fails");
    assert!(list_entries(&empty_zip, None).unwrap().is_empty());
    assert!(!temp_dir.join("empty.zip.tmp_edit").exists());

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_create_reports_progress_inside_large_file() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_create_progress_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let source = temp_dir.join("large.bin");
    fs::write(&source, vec![7u8; 1024 * 1024]).unwrap();

    for (name, format) in [
        ("out.tar", "TAR"),
        ("out.tar.xz", "TAR.XZ"),
        ("out.7z", "7Z"),
    ] {
        let archive_path = temp_dir.join(name);
        let mut calls = 0;
        create_archive(
            &[source.clone()],
            &archive_path,
            format,
            1,
            None,
            CancelToken::null(),
            |_, _, _| {
                calls += 1;
                Ok(())
            },
        )
        .unwrap_or_else(|e| panic!("{} creation failed: {}", format, e));
        assert!(
            calls > 2,
            "{} should report progress while reading a large file, got {} call(s)",
            format,
            calls
        );
    }

    let _ = fs::remove_dir_all(&temp_dir);
}


#[test]
fn test_sevenz_password_and_header_encryption() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_7z_pw_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    fs::create_dir_all(&temp_dir).unwrap();
    let src = temp_dir.join("secret.txt");
    fs::write(&src, b"classified payload").unwrap();

    let open_hdr = temp_dir.join("open_header.7z");
    create_archive_with_options(
        &[src.clone()],
        &open_hdr,
        "7Z",
        1,
        Some("pw123"),
        false,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    let listed = list_entries(&open_hdr, None).unwrap();
    assert_eq!(listed.len(), 1);
    assert!(listed[0].is_encrypted);

    let bad_dest = temp_dir.join("bad_dest");
    assert!(
        extract_archive(
            &open_hdr,
            &bad_dest,
            None,
            "",
            Some("wrong"),
            0,
            CancelToken::null(),
            |_, _, _| Ok(()),
        )
        .is_err()
    );

    let ok_dest = temp_dir.join("ok_dest");
    extract_archive(
        &open_hdr,
        &ok_dest,
        None,
        "",
        Some("pw123"),
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(
        fs::read(ok_dest.join("secret.txt")).unwrap(),
        b"classified payload"
    );

    let hidden_hdr = temp_dir.join("hidden_header.7z");
    create_archive_with_options(
        &[src.clone()],
        &hidden_hdr,
        "7Z",
        0,
        Some("pw123"),
        true,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert!(list_entries(&hidden_hdr, None).is_err());
    let listed_hidden = list_entries(&hidden_hdr, Some("pw123")).unwrap();
    assert_eq!(listed_hidden.len(), 1);
    assert_eq!(listed_hidden[0].path, "secret.txt");

    let hidden_dest = temp_dir.join("hidden_dest");
    extract_archive(
        &hidden_hdr,
        &hidden_dest,
        None,
        "",
        Some("pw123"),
        0,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();
    assert_eq!(
        fs::read(hidden_dest.join("secret.txt")).unwrap(),
        b"classified payload"
    );

    let _ = fs::remove_dir_all(&temp_dir);
}

#[test]
fn test_extract_ask_conflict_callback_and_apply_all() {
    let temp_dir = std::env::temp_dir().join(format!(
        "zibzip_test_ask_conflict_{}",
        std::time::SystemTime::now()
            .duration_since(std::time::UNIX_EPOCH)
            .unwrap()
            .as_nanos()
    ));
    let src_dir = temp_dir.join("src");
    fs::create_dir_all(&src_dir).unwrap();
    fs::write(src_dir.join("a.txt"), b"new_a").unwrap();
    fs::write(src_dir.join("b.txt"), b"new_b").unwrap();

    let archive = temp_dir.join("items.zip");
    create_archive(
        &[src_dir.join("a.txt"), src_dir.join("b.txt")],
        &archive,
        "ZIP",
        1,
        None,
        CancelToken::null(),
        |_, _, _| Ok(()),
    )
    .unwrap();

    let dest = temp_dir.join("dest");
    fs::create_dir_all(&dest).unwrap();
    fs::write(dest.join("a.txt"), b"old_a").unwrap();
    fs::write(dest.join("b.txt"), b"old_b").unwrap();

    let mut prompts = 0;
    extract_archive_with_conflict(
        &archive,
        &dest,
        None,
        "",
        None,
        Format::Zip,
        3,
        CancelToken::null(),
        |_, _, _| Ok(()),
        |_name, existing_size, _, incoming_size, _| {
            prompts += 1;
            assert_eq!(existing_size, 5);
            assert_eq!(incoming_size, 5);
            1 | 16
        },
    )
    .unwrap();
    assert_eq!(prompts, 1);
    assert_eq!(fs::read(dest.join("a.txt")).unwrap(), b"new_a");
    assert_eq!(fs::read(dest.join("b.txt")).unwrap(), b"new_b");

    fs::write(dest.join("a.txt"), b"keep_a").unwrap();
    let cancelled = extract_archive_with_conflict(
        &archive,
        &dest,
        None,
        "",
        None,
        Format::Zip,
        3,
        CancelToken::null(),
        |_, _, _| Ok(()),
        |_, _, _, _, _| 3,
    );
    assert!(cancelled.is_err());
    assert_eq!(fs::read(dest.join("a.txt")).unwrap(), b"keep_a");

    let _ = fs::remove_dir_all(&temp_dir);
}
