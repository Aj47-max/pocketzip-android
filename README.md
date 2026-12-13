# PocketZip

**PocketZip** is a lightweight, privacy-friendly, open-source Android app for extracting `.zip` archives and compressing files or folders into `.zip` files.

[![Android CI](https://github.com/Aj47-max/pocketzip-android/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Aj47-max/pocketzip-android/actions/workflows/android-ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

## Features

- **Unzip Archives**
  - Preview all files, folders, and sizes inside a `.zip` before extracting.
  - Extract into any folder picked via Android's Storage Access Framework (SAF).
  - Safe conflict handling: choose between auto-renaming (`file (1).txt`) or overwriting existing files.
  - Open `.zip` files directly from other file managers (`ACTION_VIEW`).
- **Create ZIP Files**
  - Select multiple normal files (`*/*`) or an entire folder recursively (preserving subfolder structure).
  - Choose compression level: **Fast**, **Balanced**, or **Maximum**.
  - Custom output archive name and direct **Share ZIP** action after creation.
  - Receive files shared from other apps (`ACTION_SEND` / `ACTION_SEND_MULTIPLE`).
- **Privacy & Security First**
  - **Zero broad storage permissions** (`MANAGE_EXTERNAL_STORAGE` is not used).
  - **100% offline** — no internet permission, no ads, no analytics.
  - **Zip-Slip protection** — `ZipPathSanitizer` validates and blocks path traversal (`../`), absolute paths, drive prefixes, and null bytes.

## Tech Stack

- **Language:** Kotlin 2.0
- **UI:** Jetpack Compose + Material 3 (Dynamic Color + Light/Dark theme)
- **Storage:** Android Storage Access Framework (`DocumentFile` + `ContentResolver`)
- **Concurrency:** Kotlin Coroutines with cooperative cancellation
- **Build:** Gradle Kotlin DSL + Version Catalog (`libs.versions.toml`)

## Project Structure

```text
app/src/main/java/com/pocketzip/app/
├── MainActivity.kt                  # Edge-to-edge activity, SAF launchers, Share/View intents
├── ui/
│   ├── PocketZipScreen.kt           # Material 3 Compose UI (Unzip & Create Zip tabs)
│   ├── PocketZipViewModel.kt        # StateFlow & coroutine task management
│   └── theme/Theme.kt               # Material 3 dynamic & fallback color schemes
├── util/
│   └── Formatters.kt                # Byte formatting & archive filename helpers
└── zip/
    ├── SafZipRepository.kt          # Android SAF adapter with cached directory lookup
    ├── ZipPathSanitizer.kt          # Zip-Slip prevention & filename deduplication
    └── ZipStreamEngine.kt           # Pure JVM streaming ZIP/Unzip engine
```

## Building from Source

### Prerequisites
- Android Studio Ladybug (or newer)
- JDK 17
- Android SDK 35 (Min SDK 24)

### Build & Test Commands

```bash
# Run JVM unit tests
gradle testDebugUnitTest

# Build debug APK
gradle assembleDebug
```

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.

## License

This project is licensed under the [MIT License](LICENSE).
