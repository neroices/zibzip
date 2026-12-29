<p align="center">
  <img src="docs/icon.png" alt="Zibby, the ZibZip mascot" width="96" height="96" />
</p>

<h1 align="center">ZibZip</h1>

<p align="center">
  An archive and file manager for Android, built with Jetpack Compose, Material 3, and a native Rust core.
</p>

All file, archive, and media operations run offline with no ads, analytics, or tracking. The `INTERNET` permission is used only to check for and download updates from GitHub Releases. Requires Android 11+ (API 30+).

## Features

### Archive management

- Browse archive contents directly without extracting to disk first.
- Edit ZIP archives in place (add, replace, or delete entries without re-packing).
- Create and extract ZIP, 7z, TAR, and RAR archives.
- Protect created ZIP and 7z archives with AES-256 encryption (with optional file-name hiding for 7z), and decrypt password-protected ZIP, 7z, and RAR archives.
- Extract to a new subfolder, the current folder, or a picked destination with conflict handling (ask, replace, skip, or rename) and optional source deletion after archive verification.

### File management

- Switch between list and grid folder views with configurable item sizes and sorting.
- Browse Recent files, file Categories, pinned Quick access shortcuts, and storage volumes from the Library tab.
- Restore or permanently delete items from a dedicated Trash view.
- Access internal storage, SD cards, and USB OTG drives (plus optional Shizuku access for `Android/data` and `Android/obb`).
- Open files shared from other apps or picked with the system file and photo pickers.
- Hand files to other apps' upload pickers, honoring single or multiple selection and MIME filters.
- Inspect unknown binaries, including ELF `.so` and `.bin` files, with a magic-detected type, metadata, and a hex preview.
- Track copy, move, compress, and extract jobs in a minimizable progress sheet with keep-screen-on support, background notifications, transfer speed, and cancellation.
- Cache thumbnails for media files, album art, APK icons, and images inside unencrypted ZIP archives, and show language icons for code files.

### Built-in viewers

- Play videos in AndroidX Media3 using touch gestures and adjustable playback speeds.
- Listen to audio in the background with a drag-to-minimize mini player, album accent colors, and synced `.lrc` lyrics.
- Read PDF documents with pinch-to-zoom, a page thumbnail strip, and an inverted dark mode.
- Inspect images with pinch-to-zoom, rotation, EXIF metadata lookup, and a freeform crop with aspect presets, save or save-as-copy, and non-destructive original restore.
- Edit code and plain text in Sora Editor with async syntax highlighting, 2D scrolling, word wrap, search, and Markdown preview.

## Supported formats

### Archives

Compressed archive formats accept compression levels from `0` (Store) to `9` (Max).

| Format | Extensions | Capabilities |
| :--- | :--- | :--- |
| ZIP | `.zip`, `.cbz`, `.jar` | Browse, extract, create, edit in place, AES-256 encrypt/decrypt |
| 7z | `.7z` | Browse, extract, create, AES-256 encrypt/decrypt, header encryption |
| RAR | `.rar` | Reads RAR 1.5 through 7.0; creates RAR 5.0; password decrypt |
| TAR | `.tar`, `.tar.gz`, `.tgz`, `.tar.bz2`, `.tbz2`, `.tbz`, `.tar.xz`, `.txz`, `.tar.zst` | Browse, extract, and create uncompressed `.tar` or compressed tarballs |
| Single file | `.gz`, `.bz2`, `.xz`, `.zst` | Direct single-file compression and extraction |

### Media, documents, and code

| Category | Supported formats |
| :--- | :--- |
| Documents and images | PDF, JPG, PNG, GIF, WebP, BMP, HEIC/HEIF, AVIF, SVG |
| Video | MP4, MKV, WebM, AVI, MOV, 3GP, M4V, FLV |
| Audio | MP3, FLAC, WAV, OGG, M4A, AAC, OPUS, AMR, MID |
| Syntax highlighting | Kotlin, Java, Python, JavaScript, TypeScript, Rust, C, C++, Go, Shell Script, HTML, XML, CSS, JSON, YAML, TOML, SQL, Markdown, Properties / INI, Lyrics (LRC), Diff / Patch |

## Building

### Prerequisites

Install JDK 21, Android NDK `30.0.16248370`, and Rust with [`cargo-ndk`](https://github.com/bbqsrc/cargo-ndk):

```bash
cargo install cargo-ndk
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
```

### Debug APK

Builds the native library for `arm64-v8a` alongside the debug APK:

```bash
./gradlew assembleDebug
```

### Tests and static analysis

Builds the host Rust library (`cargoBuildHost`) and runs unit tests, Detekt, and Android lint:

```bash
./gradlew testDebugUnitTest detekt lintDebug
```

The native core has its own tests:

```bash
cd rust && cargo test
```

## Translations

Community translations are welcome through GitHub pull requests. See [the translation guide](TRANSLATING.md) to add or update a `values-<lang>/strings.xml` file and verify it with `./gradlew lintDebug`.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
