# NBoard Plus — Agent Notes

## What this is
Android IME. Kotlin + Jetpack Compose UI, Rust core (borno-engine) over JNI,
dynamic JSON layouts, .bornolang language packs. License GPL-3.0.

**Brand:** NBoard Plus (`io.github.ilimon.nboard`), fork of KieBoard+
(Aapan19/Kiebord), fork of original Kiebord (JayedAhsan/Kiebord).
See FORK.md for full attribution chain.

**Repo:** `ilimon/NBoard` (renamed from `ilimon/Kiebord`).
De-brand sweep completed: promo removed, URLs repointed, CLA workflow
disabled (`cla.yml.disabled`). Star CTA in AboutScreen + README.
Release pending after user review — no tag pushed yet.

## Branding assets
- **Source SVGs & brand docs:** `docs/brand/` (mark.svg, wordmark.svg,
  lockups, brand-sheet.svg, palette.svg/png, adaptive icon sources, art sources)
- **Android launcher icons:** `app/src/main/res/`
  - Adaptive: `mipmap-anydpi-v26/ic_launcher.xml` + `ic_launcher_round.xml`
    referencing `drawable/ic_launcher_foreground.xml`,
    `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`
  - Legacy PNGs: `mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher.png`
    (+ `_round.png` variants)
- **In-app branding:** `drawable-xxxhdpi/ic_about_brand.png` (240px),
  `ic_settings_brand.png` (96px), with `-night` variants
- **Notification icon:** `drawable-xxxhdpi/ic_stat_nboard.png` (96px,
  white-on-transparent)
- **IME subtype icon:** `feature/ime/src/main/res/drawable/ic_kiebord_top.xml`
  (vector, ন mark)
- **Store assets:** `store/` (icon-512.png, feature-graphic.png, release-banner.png)
- **Social preview:** `.github/social-preview.png` (1280x640)
- **Palette:** ink-navy `#0F1A24`, paper `#F6F1E7`, coral `#F2603B`, emerald `#0E8A6E`
- **Safe zone:** foreground content fits 66dp circle on 108dp canvas (verified
  in brand README: farthest point 30.97dp from center, limit 33dp)

## Build & test — VERIFIED COMMANDS
- Debug APK: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Instrumented: `./gradlew connectedAndroidTest`
- Rust tests: `cargo test --manifest-path native/borno-engine/Cargo.toml`
- Rust benchmarks: `cargo bench --manifest-path native/borno-engine/Cargo.toml`
- Rust Android build: `cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../../feature/ime/src/main/jniLibs build --release`
- Toolchain: SDK 36, NDK 26.2.11394342, JDK 17, Rust 1.100+, AGP 9.0.1, Kotlin 2.2.10

## CI / Release Workflows
- **CI** (`.github/workflows/ci.yml`): Runs on push to main, PRs, and
  workflow_dispatch. Two jobs: `kotlin` (./gradlew testDebugUnitTest) and
  `rust` (cargo test). Both must pass.
- **Release** (`.github/workflows/release.yml`): Triggered on `v*` tags or
  workflow_dispatch. Decodes KEYSTORE_B64 secret, builds signed APK,
  verifies with apksigner, creates GitHub Release.

## Code map
- Input path: `feature/ime/src/main/java/com/codepotro/borno/feature/ime/KiebordService.kt`
- Rust FFI entry points: `feature/ime/.../NativeEngine.kt` (Kotlin), `native/borno-engine/src/lib.rs` (Rust JNI)
- Suggestion ranking: `native/borno-engine/src/dictionary/mod.rs`; cursor-aware prefix in `ComposingWordUtils.suggestionPrefix()`
- Layout loader: `core/data/.../layout/LayoutRepository.kt`
- Language pack loader: `core/data/.../langpack/LanguagePackRepository.kt`
- Clipboard handling: `feature/ime/.../clipboard/SandboxedClipboardManager.kt` + `ClipboardSensitiveDetector.kt`
- Quick-action resolver: `feature/ime/.../action/QuickActionResolver.kt`
- Settings screens: `app/src/main/java/com/codepotro/borno/kiebord/ui/settings/`

## Signing
- **SHA-256 fingerprint:** `94:31:83:76:1F:A7:0D:F7:9C:67:00:A8:62:6A:F7:62:2C:20:63:7C:E0:92:6F:C4:FA:61:B7:CC:26:CD:4C:BE`
- **Alias:** `nboard`
- Keystore stored as GitHub Secret `KEYSTORE_B64` (PKCS12 format)
- Passwords in secrets: `KEYSTORE_PASSWORD`, `KEY_PASSWORD`
- **Never commit keystore files, passwords, or base64 blobs.**
- Backup is in `.keys/EXPORT.txt` (gitignored) — retrieve before sandbox dies.

## How to release
1. Set 4 GitHub Secrets on `ilimon/NBoard`:
   - `KEYSTORE_B64` = base64 of PKCS12 keystore
   - `KEYSTORE_PASSWORD` = keystore password
   - `KEY_ALIAS` = `nboard`
   - `KEY_PASSWORD` = key password (same as keystore password)
2. Push tag: `git tag v1.0.4 && git push origin v1.0.1`
3. Release workflow runs automatically, builds signed APK, verifies
   signature, creates GitHub Release.
4. Verify: `apksigner verify --print-certs` on the APK should show
   SHA-256 fingerprint matching the value above.

## Conventions
- Minimal diffs. No drive-by reformatting.
- One logical change per commit. Message states WHY.
- Tests: JUnit4 for Kotlin, built-in `#[cfg(test)]` for Rust.
- New strings go in `app/src/main/res/values/strings.xml`.

## Hard rules
- No telemetry. No network call without explicit user opt-in.
- Never log clipboard contents, keystrokes, or user text.
- Do not remove GPL-3.0 headers or CLA references.
- Stop and ask before: dependency swaps, schema migrations of layouts or
  packs, any licensing-relevant change, any change to the IME's
  network permissions.
- Never commit keystore files, passwords, or base64-encoded secrets.

## Known upstream issues still open here
- Auto-caps after keyboard reopen (test coverage added, behavior verified)
- Symbols page with dedicated number row (wired, needs UI verification)
- Shift-hold during gesture typing (casing applied, needs device verification)
- Quick-action customization (wired, settings screen not connected to nav)

## Lightweight Polish (feature/lightweight-polish branch)
- **ShortcutRegistry**: `feature/ime/.../action/ShortcutRegistry.kt` — maps action tokens to TextAction
- **SpacebarFont**: `feature/ime/.../ui/SpacebarFont.kt` — Hadi font for Bengali labels, default for Latin
- **NBoard Exclusive themes**: `core/theme/src/main/assets/themes/nboard_exclusive_themes.json` — 4 built-in themes
- **ThemeCategory.NBOARD_EXCLUSIVE**: New category, section between Originals and Custom Themes
- Draft PR: https://github.com/ilimon/NBoard/pull/10 (NOT merged)
