# Contributing to PocketZip

Thank you for your interest in contributing to **PocketZip**!

## Development Guidelines

1. **Fork & Branch:** Create a feature branch from `main` (e.g. `feat/password-zip` or `fix/saf-rename`).
2. **Code Style:** Follow official Kotlin formatting (`kotlin.code.style=official`) and keep core ZIP logic pure JVM inside `com.pocketzip.app.zip` so it remains unit-testable without Android dependencies.
3. **Security:** Any changes to archive extraction paths must preserve Zip-Slip protections and include unit tests in `ZipPathSanitizerTest` / `ZipStreamEngineTest`.
4. **Tests:** Run `gradle testDebugUnitTest` before submitting a PR.

## Pull Request Checklist

- [ ] Code compiles cleanly with no new warnings
- [ ] Unit tests pass (`gradle testDebugUnitTest`)
- [ ] No unnecessary Android permissions added to `AndroidManifest.xml`
