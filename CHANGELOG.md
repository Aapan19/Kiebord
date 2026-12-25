# Changelog

All notable changes to NBoard Plus are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Changed
- De-brand sweep: removed promo/support/donation links (jayed.me support button, README support section)
- Repointed all functional URLs from `ilimon/Kiebord` → `ilimon/NBoard`
- Disabled upstream CLA workflow (`cla.yml` → `cla.yml.disabled`); GPL-3.0 governs contributions
- Added Star CTA (AboutScreen + README)
- Rewrote README Overview/Features to describe NBoard Plus instead of upstream Kiebord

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
