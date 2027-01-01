# Snake Screen Search (SSS)

<picture>
  <source media="(prefers-color-scheme: dark)" srcset=".github/assets/banner_dark.svg">
  <img alt="Snake Screen Search" src=".github/assets/banner_light.svg">
</picture>

<p align="center">
  <img alt="MIT license" src="https://img.shields.io/badge/license-MIT-8FB5F6">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-8FB5F6">
  <img alt="Kotlin and Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-8FB5F6">
</p>

FOSS screen search, translation and text selection alternative to Circle to Search. Private, no telemetry, offline-first.

## Screenshots & GIFs

<!-- Add captures/GIFs here: launch, word selection & search, image selection & search, provider switching, results browsing -->

> **Note**: This is a personal weekend project I made to have a Circle to Search alternative on phones without Google. I didn't intend to make it public but I want to share it in case it's useful to others. I want to clarify that all of this project was made with AI, or "vibe-coded", if you don't like it being like that that's fine, I'm in a gray area on this topic and plus this was only a private project before.

## Features

- **Floating capsule**: bubble in 4 configurable positions (bottom by default), with **entry animation** (circle rising from bottom and expanding into the capsule) and **connected** dropdown menus drawn above the results that stay anchored when closed. The button can be hidden, leaving only the assistant shortcut or gesture bar; when hidden, the capsule slides in from below the screen.
- **Activation** via long press, **home button / assistant gesture**, **long press on the gesture bar** (compatible with One UI/Samsung and AOSP) or Assist button. Full-screen capture without system bars (no bitmap cropping), locks original orientation, revealed after entry animation.
- **100% local OCR with Tesseract**: `tessdata_best` models for Spanish and English, `tessdata_fast` for the rest; preprocessing (grayscale, dark theme inversion, scaling) and confidence filters. Only OCR boxes are used (not accessibility) to avoid false detections.
- **Tap selection**: a word is highlighted and shows Android-style selection handles that can be dragged to expand; toolbar with **Copy · Search · Translate**.
- **Free lasso**:
  - **closed** shape (circle/rectangle even if imperfect) → **always** captures the area as a **resizable rectangle** with 4 handles for **Copy text · Search image · Share**, even if it contains text;
  - **open line** over text → selects the words directly under/touched by the stroke.
- **100% local on-screen translation**: pressing Translate changes the capsule to `source → target` with connected lists; translates blocks per paragraph, adjusts size/position to cover the original text, restores on exit. No network: expanded offline ES↔EN dictionary (thousands of words and phrases) in `assets/dict`.
- **Search**:
  - Text: **Google** (with automatic fallback to Google News RSS / Google Books / Bing if direct HTML returns an anti-bot wall), DuckDuckGo, Wikipedia, Bing, Yandex, Brave and Mojeek.
  - Images: **Google** (including Lens upload), DuckDuckGo, Bing, Yandex (reverse search by crop), Openverse and Wikimedia Commons; Google Images falls back to Bing/Yandex if direct HTML returns no results.
  - Vertical selector connected to the capsule; automatically switches to image providers when searching an image.
  - Large results with **All / Images** tabs; tapping opens in browser.
  - Crops can be searched **without typing text** (direct upload or Yandex reverse search) and shared as PNG via the system picker.
  - **Local history with thumbnails**: image searches save a JPEG thumbnail of the crop in `filesDir/history`, with hash deduplication and cleanup on delete/trim; old text-format entries remain readable.
- **Category settings** on cards: Activation and capsule, Search, Languages, Appearance (includes **app language**), History and About.
- **App language**: catalog of 249 languages (follows system language by default) with UI translations in `assets/i18n`.
- **Expanded OCR/translation language lists** across the full catalog; system language detection.
- **Privacy**: no telemetry. OCR and translation are 100% local; network is only used when pressing **Search** or **Search image** with an explicit provider.

## Requirements

- Android 8.0 (API 26) or higher. **Android 11+ (API 30)** for screen capture via Accessibility.
- Overlay permission (*Appear on top of other apps*).
- SSS Accessibility Service (on-demand screen capture).
- JDK 17 and Android SDK to build.

## Build and install

```bash
export JAVA_HOME="$HOME/.local/opt/jdk17"
export PATH="$JAVA_HOME/bin:$HOME/Android/Sdk/platform-tools:$PATH"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Tesseract4Android download requires JitPack access the first time (`settings.gradle.kts`). Subsequent builds can use `--offline`.

## Usage

1. Open SSS and follow the onboarding (overlay and accessibility permissions). Optionally set SSS as the digital assistant (home button / assistant gesture).
2. Activate SSS. You can hide the **floating button** if you prefer using only the home/gesture shortcut.
3. Long-press the bubble, use the home button/assistant gesture, or the Assist button to freeze the screen.
4. **Tap a word** to select it or **draw a lasso**:
   - lasso over text → multi-word selection;
   - lasso over an image/area → crop to search or share.
5. Use the selection capsule (copy/search/translate/share) or the base capsule (provider · search bar · translate all).
6. **X** closes capture mode; the gear opens settings.

> Note: some system apps (e.g. Android Settings) hide third-party overlays; use it over the launcher, browser, readers, etc.

## Architecture

- **Kotlin + Jetpack Compose + Material 3 Expressive** with dynamic colors (Material You), `MaterialShapes`, `ButtonGroup`/`ToggleButton`, `LoadingIndicator`, expressive motion and reduced animation support. Settings on vertical cards by category and illustrated onboarding.
- **OverlayService**: `TYPE_APPLICATION_OVERLAY` window for the capsule and capture mode; OCR on a dedicated thread. Respects the hidden floating button and hides while SSS's own UI is in foreground.
- **SssAccessibilityService**: screen capture (`takeScreenshot`, API 30+), node reading as fallback, and gesture bar touch zone (long press opens SSS; swipe up forwards Home/Recents).
- **System assistant (`assist/`)**: `SssVoiceInteractionService`, session and `SssAssistActivity` (ACTION_ASSIST) to activate SSS with long-press Home or assistant gesture. If the manufacturer doesn't allow requesting the role from the app, opens the system digital assistant selector.
- **OcrEngine**: Tesseract4Android (Apache 2.0) with `tessdata_fast` in `assets/tessdata` (`spa`, `eng`, `fra`, `deu`, `por`, `ita`, `rus`), PSM sparse text and confidence filter.
- **LocalTranslator**: offline ES↔EN translation with dictionaries in `assets/dict` (thousands of words/phrases), language detection and text fitting; no network requests.
- **SssPreferences**: SharedPreferences for configuration and local JSON history (max 30 entries, never leaves the device), with JPEG thumbnails of crops and compatibility with the previous format.

## Projects used

- [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) — Apache 2.0
- [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) — Apache 2.0
- [ML Kit Text Recognition](https://developers.google.com/ml-kit/vision/text-recognition) — Google ML Kit (proprietary SDK)
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — Apache 2.0
- [Material Components for Android](https://github.com/material-components/material-components-android) — Apache 2.0
- [AndroidX](https://developer.android.com/jetpack/androidx) — Apache 2.0
- [Kotlin](https://kotlinlang.org) — Apache 2.0

## Known limitations

- Translation is local and offline; the ES↔EN dictionary covers common vocabulary and phrases, but it's not a neural model and quality on long texts is limited. Lists include all catalog languages for future local expansions.
- Included OCR covers seven languages; more `*.traineddata` can be added in `assets/tessdata` and registered in `OcrLanguage`.
- Image search uses the OCR text of the area as query when available; if no text, uses reverse search by crop (Google Lens if available or Yandex as fallback), without SDK or proprietary services.
- On Android < 14 capture uses full-screen `takeScreenshot` (API 30+); on Android 14+ captures the foreground window at full size to exclude system bars without cropping the image.
- On Android < 11 screen capture via Accessibility is not available.
- Apps that hide third-party overlays don't show the capsule.

## Roadmap

See [PROJECT_ROADMAP.md](PROJECT_ROADMAP.md) and [TECHNICAL_SPEC.md](TECHNICAL_SPEC.md).

## License

This project is licensed under the MIT License - see [LICENSE](LICENSE).
Tesseract4Android and `tessdata_fast` models are distributed under Apache 2.0.
