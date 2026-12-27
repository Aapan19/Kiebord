# KieBoard+
**A community fork of [Kiebord (Borno Community Edition)](https://github.com/JayedAhsan/Kiebord) by [Jayed Ahsan Saad](https://jayed.me).**
<p align="center">
<img width="128" height="128" alt="KieBoard+ icon" src="docs/images/kieboardplus-icon.png" />
</p>

<p align="center">বাংলা ও ইংরেজি লেখার জন্য ফ্রি, ওপেন সোর্স অ্যান্ড্রয়েড কিবোর্ড</p>

<table>
  <tr>
<td><img width="512" alt="স্বাধীন layout, light theme" src="docs/images/layout-swadhin.jpg" /></td>
<td><img width="512" alt="English layout, dark theme" src="docs/images/layout-english.jpg" /></td>
  </tr>
</table>

[![CI Build](https://github.com/Aapan19/Kiebord/actions/workflows/publish.yml/badge.svg?branch=main)](https://github.com/Aapan19/Kiebord/actions/workflows/publish.yml)
[![Latest Release](https://img.shields.io/github/v/release/Aapan19/Kiebord?include_prereleases&label=Latest%20Release)](https://github.com/Aapan19/Kiebord/releases)
[![Android](https://img.shields.io/badge/Platform-Android%207.0%2B%20(API%2024%2B)-blue)](https://developer.android.com)
[![Rust](https://img.shields.io/badge/Engine-Rust%20NDK-orange)](https://www.rust-lang.org)
[![Kotlin](https://img.shields.io/badge/UI-Jetpack%20Compose-purple)](https://developer.android.com/jetpack/compose)
[![License](https://img.shields.io/badge/License-GPL%203.0-green.svg)](https://www.gnu.org/licenses/gpl-3.0)
---
<a href="https://origintech.live/products/kiebord" target="_blank"><img src="https://origintech.live/badge.svg" alt="Kiebord — featured on Origin Tech" width="200" height="44"></a>

A free, open-source input method editor (IME) for Android built with Jetpack Compose and a native Rust engine.

---
## What KieBoard+ adds

KieBoard+ keeps the features of the original Kiebord and adds:

### Bangla typing
* **স্বাধীন (Swadhin):** a smart Bengali phonetic layout with its own word list and suggestion ranking. *(Next release:* up to 20 suggestions, and word-plus-ending suggestions such as `amarta` → আমারটা.*)*
* **কার after backspace:** type a vowel after a consonant and it joins as a কার, with suggestions for the whole word.
* **Undo correction with backspace:** bring back what you typed (can be turned off).
* **Multilingual Typing** for স্বাধীন, বর্ণ ফোনেটিক and অভ্র.
* **Learned-word backup and restore.**

### Tools
* **Spell checker** *(next release)*: offline Bangla and English red underlines with suggestions, in apps that use the Android spell checker.
* **Stylish Text** *(next release)*: type English letters in 25 Unicode styles.
* **GIFs and stickers** *(next release)*: your own files, in named packs, with backup.
* **Translator:** on-device (ML Kit, Bergamot) and online engines, using your own API keys.
* **Split keyboard**, with a toolbar shortcut.
* **Toolbar:** up to 7 tools of your choice *(more than 5 from the next release)*.
* **Autofill suggestions** in the toolbar (Android 11+, in supported apps).
* **Clipboard:** recent screenshots, pinning, a history on/off switch, and no saving of clips marked sensitive.
* **Emoji:** size setting and last-used emoji while the symbols keyboard is open.

It installs as a separate app (`com.codepotro.borno.kiebord.plus`), so it can sit beside the original.

---

## Install

1. Download an APK from [Releases](https://github.com/Aapan19/Kiebord/releases). Most phones need the `arm64-v8a` Full APK. Medium has no ML Kit, Lite is online translation only, and older 32-bit phones use the `armeabi-v7a` Full APK.
2. Open KieBoard+ and follow the steps to enable and select the keyboard.
3. Some features need a one-time setup, described below.

Features marked *(next release)* are already in the source code but not yet in a downloadable release.

---
## Setting up features

"Settings" below means the KieBoard+ app's own settings, unless it says *phone settings*. The **toolbar drawer** opens from the icon at the left end of the toolbar. Menu names in phone settings differ between brands.

### স্বাধীন and Multilingual Typing
* Turn on স্বাধীন in **Settings > Keyboard Layouts**, then switch layouts with the 🌐 key.
* To mix Bangla and English, turn on **Settings > Preferences > Multilingual Typing**, then pick the English or Bangla suggestion to keep typing in that language.

### Spell checker *(next release)*
1. Open **phone settings** and search for **Spell checker** (usually under *Languages & input*).
2. Turn it on and choose **KieBoard+** as the spell checker.
3. **The first time, restart your phone once.**
4. Type a wrong word followed by a space, then tap the underlined word to see suggestions.

Some apps show no underlines at all.

### Toolbar
* Open the toolbar drawer and drag a tool up to the toolbar, or drag a toolbar icon down to remove it.

### Stylish Text *(next release)*
1. Switch to an English (Latin) layout.
2. Open the toolbar drawer, tap **Stylish Text** and choose a style.
3. Choose **Normal typing** to stop.

While a style is on, suggestions and glide typing are off. It does not work in password, email or web address fields.

### GIFs and stickers *(next release)*
1. Open them from **Stickers** in the toolbar drawer, or the GIF button in the emoji panel.
2. Tap **+ New pack**, then **+ Add** to choose files from your phone (up to 8 MB each).
3. Tap a picture to send it; long-press it to remove it.

Only apps that accept images from a keyboard can receive them.

### Clipboard and screenshots
* Keep history on in **Settings > Clipboard**.
* To see recent screenshots, open the clipboard panel and tap **Allow** for photo access.

### Autofill suggestions
* Needs Android 11 or newer and an autofill service (such as Google) turned on in **phone settings**. Some apps, such as Chrome, show their own bar instead.

### Translator
* For offline translation, download the language models in **Settings > Translator**.
* For online engines, add your own API key (**Settings > API**).

### Voice typing
* Turn it on in **Settings > Voice Typing** and grant the microphone permission.

### Split keyboard
* Turn it on from the **Split** tool in the toolbar drawer, or in **Settings > Preferences**. It applies in landscape and on large screens.

### Backup
* **Settings > Backup & Restore** saves learned words, stickers *(next release)*, clipboard and personal dictionary to files. Do this before uninstalling or changing phones.

---
## Overview

Kiebord is the result of over 6 years of development on Borno Keyboard, heavily relying on its foundational transliteration architecture while introducing improved gesture typing, spatial touch modeling, and optimized runtime performance.

The codebase represents an extensive modernization from legacy Java and C++ into modern Kotlin, Jetpack Compose, and a pure Rust core (`borno-engine`), with every migration step manually audited, refined, and verified.

---

## Features

Kiebord comes with the essential features you need for everyday typing, without bloat or complicated configuration menus. Additional capabilities will be implemented gradually.

### Supported Layouts

| Language | Layouts |
|---|---|
| Bangla | স্বাধীন (Swadhin), Borno Phonetic, Avro Phonetic, Borno Easy, National (BSTI), Probhat, Khipro, Unijoy *(Extension)* |
| English | QWERTY, Borno Math |
| Arabic | Arabic (with dedicated Harakat / diacritics row) |
| Turkish *(Extension)* | Türkçe (Q), Türkçe (Compact), Türkçe (F) |

*Additional languages, layouts, and dictionaries can be installed as `.bornolang` packs via **Settings > Language Extensions** (available through the in-app catalog or sideloaded from device storage). Custom layouts can also be added by placing JSON layout files in `assets/layouts/`.*

### Input & Editing
* **Gesture Typing**: Swipe-to-type support across supported layouts.
* **Next-Word Predictions**: On-device candidate completions and next-word suggestions.
* **Spacebar & Backspace Gestures**: Slide across the spacebar to navigate the cursor; slide left from the backspace key to quickly erase words.
* **Clipboard Manager**: History of copied text with pin/unpin support.
* **Text Editing Panel**: Dedicated directional arrows, text selection handles, copy, cut, paste, undo, and redo.
* **Emoji Picker**: Built-in emoji panel with search (WIP) and category tabs.
* **Voice Typing**: Direct speech-to-text input via the system voice recognizer.
* **One-Handed Mode & Resizing**: Toggleable left/right one-handed modes and adjustable keyboard height.
* **Haptic Feedback**: Keypress vibration support.
* **Themes**: Themes curated from Borno Keyboard.
* **Straightforward Settings**: Clean, uncluttered preference screens without confusing toggles.

---

## Project Structure

```
kiebord/
├── app/                  # Application entry point, onboarding, and settings UI
├── core/
│   ├── common/           # Shared models (KeyDef, KeyType, etc.)
│   ├── data/             # Preferences datastore and layout repositories
│   └── theme/            # Theme models and theme parser
├── feature/
│   └── ime/              # InputMethodService implementation, Compose canvas, and JNI bindings
├── native/
│   └── borno-engine/     # Rust native library (spatial model, trie dictionaries, BornoTSF)
└── docs/                 # Layout and theme development specifications
```

---

## Building from Source

### Prerequisites
* Android Studio Ladybug / Meerkat or Android SDK command-line tools
* JDK 17 or 21
* Android SDK Platform 35
* Android NDK `26.2.11394342`
* Rust 1.75+ with `cargo-ndk` (only required if modifying native Rust sources)

### Build Commands

Clone the repository:
```bash
git clone https://github.com/Aapan19/Kiebord.git
cd Kiebord
```

Build the debug APK:
```bash
./gradlew assembleDebug
```

Build the release APK:
```bash
./gradlew assembleRelease
```

Build the release Android App Bundle (for Google Play):
```bash
./gradlew bundleRelease
```

Binary dictionary assets (`.dict`) are tracked in the repository. To compile the native Rust engine (`borno-engine`) into `libborno_engine.so`:

```bash
cd native/borno-engine
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../../feature/ime/src/main/jniLibs build --release
```

---

## Support the Original Author

If you find Kiebord helpful, you can support its ongoing maintenance and development:
* [Support Kiebord](https://jayed.me/support-kiebord)

---

## Organization & Maintainer

* **Organization**: [Codepotro](https://codepotro.com)
* **Lead Maintainer**: [Jayed Ahsan Saad](https://jayed.me) ([@JayedAhsan](https://github.com/JayedAhsan))
* **KieBoard+ Contributor**: Shahjalal Aapan ([@Aapan19](https://github.com/Aapan19))

---

## License

This project is licensed under the **GNU General Public License v3.0 (GPL-3.0)**. See the `LICENSE` file for the full license text.

All contributions are subject to the [Contributor License Agreement (CLA)](CLA.md), granting **Codepotro** dual-licensing rights for the Borno keyboard ecosystem.
