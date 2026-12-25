# NBoard Plus — Fork Documentation

## What this fork is

**NBoard Plus** (`io.github.ilimon.nboard`) is a personal fork of
[KieBoard+](https://github.com/Aapan19/Kiebord), which is itself a fork of
the original [Kiebord](https://github.com/JayedAhsan/Kiebord) by
[Jayed Ahsan Saad](https://jayed.me) / [Codepotro](https://codepotro.com).

It installs as a separate app alongside the original Kiebord and KieBoard+
because it uses a different `applicationId`.

## Attribution chain

```
Jayed Ahsan Saad / Codepotro
  └── Kiebord (original, GPL-3.0, CLA)
        └── Aapan19/Kiebord ("KieBoard+")
              └── ilimon/NBoard ("NBoard Plus")
```

All original attribution, license (GPL-3.0), and CLA terms are preserved
for upstream reference. See `CLA.md` and `LICENSE` for details.

## Contributions

GPL-3.0 governs contributions to this fork. No CLA is required.
The upstream CLA workflow (`.github/workflows/cla.yml`) is disabled
(`cla.yml.disabled`) as it references the upstream Codepotro CLA.

## De-brand sweep

De-brand sweep completed: promo/support/donation links removed, functional
URLs repointed to `ilimon/NBoard`, upstream CLA workflow disabled.
Branding assets live in `docs/brand/`.

## What this fork changes vs upstream

### Branding
- `applicationId`: `io.github.ilimon.nboard` (was `com.codepotro.borno.kiebord.plus`)
- App name: "NBoard Plus" (was "KieBoard+")
- Version: 1.0.0 (versionCode 1)
- Visual identity: NBoard Plus brand pack in `docs/brand/` (SVGs, palette,
  brand sheet). Android resources use vector drawables
  (`ic_launcher_foreground/background/monochrome`) + raster PNGs per density.
  Source: `app/src/main/res/`

### Features added/fixed in this fork
- **Cursor-aware suggestions**: Suggestions rank against the word before
  the cursor, not end-of-text (`ComposingWordUtils.suggestionPrefix`)
- **Clipboard sensitive-data detection**: OTP, card numbers (Luhn), and
  password-like tokens are never stored in clipboard history
- **Emoji fuzzy search**: Levenshtein-based typo tolerance + category filter
- **Number row preference**: Wired into symbols layout resolution
- **Shift-hold during gesture typing**: Gesture results respect shift state
- **Dead code removal**: Removed unused JNI functions and duplicate imports
- **CI pipeline**: Kotlin + Rust tests on every push/PR
- **Rust benchmarks**: Criterion benchmarks with recorded baseline
- **Dependabot**: Automated dependency updates (Gradle + Cargo)

### Backport candidates (changes that could go upstream)
- Cursor-aware suggestions (`ComposingWordUtils.suggestionPrefix`)
- Clipboard sensitive-data detection (`ClipboardSensitiveDetector`)
- Emoji fuzzy search (`EmojiSearchCatalog.fuzzySearch`)
- Number row preference wiring in `resolveSymbolsLayout`
- Shift-state casing for gesture typing
- CI pipeline (`.github/workflows/ci.yml`)
- Dead code removal (JNI functions, duplicate imports)

### Fork-only changes (should not go upstream)
- Rebranding (applicationId, app name, version)
- NBoard Plus visual identity (`docs/brand/`, launcher icons, in-app assets)
- Release signing configuration
- CHANGELOG.md for v1.0.0

## Building

See [README.md](README.md) for build instructions.

## License

GPL-3.0. See [LICENSE](LICENSE). The upstream CLA in [CLA.md](CLA.md)
applies only to contributions to the original upstream project; it does
not govern this fork.
