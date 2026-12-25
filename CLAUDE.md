# KieBoard+ fork - agent notes

## What this is
Android IME. Kotlin + Jetpack Compose UI, Rust core (borno-engine) over JNI,
dynamic JSON layouts, .bornolang language packs. License GPL-3.0.
Fork goal: stable, privacy-hardened personal fork of KieBoard+ with
cursor-aware suggestions and fewer upstream bugs.

## Build & test - VERIFIED COMMANDS
- Debug APK: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Instrumented: `./gradlew connectedAndroidTest`
- Rust: `cargo test --manifest-path native/borno-engine/Cargo.toml`
- Rust Android: `cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../../feature/ime/src/main/jniLibs build --release`
- Toolchain: SDK 35, NDK 26.2.11394342, JDK 17/21, Rust 1.75+, AGP 9.0.1, Kotlin 2.2.10

## Code map
- Input path: `feature/ime/src/main/java/com/codepotro/borno/feature/ime/KiebordService.kt`
- Rust FFI entry points: `feature/ime/src/main/java/com/codepotro/borno/feature/ime/NativeEngine.kt` (Kotlin side), `native/borno-engine/src/lib.rs` (Rust JNI exports)
- Suggestion ranking: `native/borno-engine/src/dictionary/mod.rs` (`get_suggestions`, `predict_next_words`); Kotlin wrapper in `NativeEngine.querySuggestions()` / `queryNextWords()`
- Layout loader: `core/data/src/main/java/com/codepotro/borno/data/layout/LayoutRepository.kt`
- Language pack loader: `core/data/src/main/java/com/codepotro/borno/data/langpack/LanguagePackRepository.kt`
- Clipboard handling: `feature/ime/src/main/java/com/codepotro/borno/feature/ime/clipboard/SandboxedClipboardManager.kt`
- Settings screens: `app/src/main/java/com/codepotro/borno/kiebord/ui/settings/`

## Conventions
- Minimal diffs. No drive-by reformatting.
- One logical change per commit. Message states WHY.
- Tests: JUnit4 for Kotlin, built-in `#[cfg(test)]` for Rust.
- New strings go in `app/src/main/res/values/strings.xml`; do not hardcode UI text.

## Hard rules
- No telemetry. No network call without explicit user opt-in.
- Never log clipboard contents, keystrokes, or user text.
- Do not remove GPL-3.0 headers or CLA references.
- Stop and ask before: dependency swaps, schema migrations of layouts or
  packs, any licensing-relevant change, any change to the IME's
  network permissions.

## Known upstream issues still open here
- Cursor-aware suggestions
- Auto-caps after keyboard reopen
- Symbols page with dedicated number row
- Shift-hold during gesture typing
- Quick-action customization toggles
