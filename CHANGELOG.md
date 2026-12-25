# Changelog

All notable changes to NBoard Plus are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [1.0.4] — 2026-12-25

### Fixed
- Keyboard toolbar icon: replaced broken scaled VectorDrawable with proper
  24dp stroke-based ন mark matching other toolbar icons
- Settings toolbar icon: tintable VectorDrawable matching other icons
- Custom themes now applied immediately when keyboard becomes visible
  (was only refreshing for adaptive themes)
- Theme import: prevents silent overwrites on ID collision via
  ensureUniqueThemeId()
- About screen: Star CTA as card, Maintainer=ilimon, Jayed Ahsan Saad
  moved to Contributor
- All icons replaced with rebuilt v2 pack (launcher, adaptive, in-app,
  notification)

### Changed
- Disabled resource shrinking (was stripping adaptive icon drawables)

## [1.0.3] — 2026-12-25

### Fixed
- Fixed launch crash: Compose `painterResource(R.mipmap.ic_launcher)` resolved
  to adaptive icon XML on API 26+, which does not render reliably in Compose.
  Changed to `R.drawable.ic_launcher_foreground` (plain VectorDrawable).
- Disabled `isShrinkResources` — resource shrinking could strip vector
  drawables referenced only by the adaptive icon XML.

## [1.0.2] — 2026-12-25

### Fixed
- Enabled v1 (JAR) signing alongside v2 for APK compatibility with tools
  that only verify v1 signatures (some file managers reported "Signature:
  Verified failed" on v2-only APKs)
- Release builds now fail loudly in CI if signing env vars are missing
  (previously silently built unsigned APK)
- Removed debug-APK fallback in release workflow
- Added certificate subject (CN=NBoard Plus) check to signature verification

## [1.0.1] — 2026-12-25

### Added
- NBoard Plus branding assets (launcher icons, in-app branding, docs/brand/, store assets)
- Star CTA (AboutScreen + README)

### Changed
- Full de-brand: removed support/donation links, jayed.me URLs, stale Kiebord links
- Repo renamed to `ilimon/NBoard`; all functional URLs repointed
- Disabled upstream CLA workflow (`cla.yml` → `cla.yml.disabled`); GPL-3.0 governs contributions
- Rewrote README Overview/Features to describe NBoard Plus
- Attribution understated: names kept as plain text, personal-site links removed

## [1.0.0] — 2026-12-25

### Added
- CI pipeline (`.github/workflows/ci.yml`) running Kotlin and Rust tests on every push/PR
- Rust criterion benchmarks with recorded baseline (`native/borno-engine/bench/BASELINE.md`)
- Dependabot for Gradle and Cargo dependencies
- Emoji fuzzy search with Levenshtein typo tolerance and category filter
- Clipboard sensitive-data detection (OTP, Luhn card numbers, password-like tokens)
- Quick-action customization: enable/disable/remap long-press actions
- FORK.md documenting attribution chain and fork-specific changes

### Fixed
- Cursor-aware suggestions: rank against word before cursor, not end-of-text
- Number row preference now correctly applied to symbols layouts
- Shift-hold during gesture typing now applies correct casing
- Auto-caps after keyboard reopen respects cursor position (test coverage added)

### Changed
- Rebranded from "KieBoard+" to "NBoard Plus"
- `applicationId`: `io.github.ilimon.nboard` (was `com.codepotro.borno.kiebord.plus`)
- Version: 1.0.0 (versionCode 1)

### Removed
- Dead JNI functions (`ping()`, `transliterateBorno()`, `getDictionaryMetadata()`)
- Duplicate imports in 3 files
- Origin Tech promo badge from README

### Security
- Clipboard history never stores OTPs, card numbers, or password-like tokens
- Signing key stored as GitHub Secret, never committed to repository

## [Upstream] — KieBoard+ 1.0.3

All changes from the upstream KieBoard+ fork (Aapan19/Kiebord) are
incorporated. See the upstream repository for the full upstream changelog.
