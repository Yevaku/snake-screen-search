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

<p align="center">
  <a href="https://github.com/Yevaku/snake-screen-search/releases/latest/download/snake-screen-search-v0.1.2.apk">
    <img alt="Download APK" src="https://img.shields.io/badge/Download-APK-8FB5F6?style=for-the-badge&logo=android">
  </a>
  &nbsp;
  <a href="https://github.com/Yevaku/snake-screen-search/releases">Releases</a>
</p>

FOSS screen search, translation and text selection alternative to Circle to Search. Private, no telemetry, offline-first.

> **Note**: I made this as a weekend project to get a Circle to Search alternative on phones without Google. It was originally private, but I'm sharing it in case it's useful to someone. It's fully vibe-coded, which I know isn't for everyone.
>
> If you'd rather not use a vibe-coded app, check out [Circle To Search by AKS-Labs](https://github.com/AKS-Labs/CircleToSearch#core-features). It's a pretty good project. I'm not affiliated with them btw.

## Screenshots & GIFs

<!-- Add captures/GIFs here: launch, word selection & search, image selection & search, provider switching, results browsing -->

## Features

- **Floating capsule**: bubble in 4 positions, entry animation, connected dropdown menus. Button can be hidden.
- **Activation**: long press, home/assistant gesture, gesture bar long press, or Assist button. Full-screen capture, no system bars.
- **Local OCR (Tesseract)**: 100% offline. `tessdata_best` for ES/EN, `tessdata_fast` for others.
- **Tap selection**: word highlight with Android-style handles. Toolbar: Copy · Search · Translate.
- **Free lasso**: closed shape → resizable crop (Copy text · Search image · Share). Open line → select words under stroke.
- **Local translation**: `source → target` capsule, paragraph blocks, offline ES↔EN dictionary in `assets/dict`. No network.
- **Search**: Text (Google, DuckDuckGo, Wikipedia, Bing, Yandex, Brave, Mojeek) and Images (Google/Lens, DuckDuckGo, Bing, Yandex reverse, Openverse, Wikimedia). The selected provider is the only one contacted. Results in All/Images tabs. Crops are searchable with Google/Yandex (image upload); other providers need a text query. PNG sharing via system picker.
- **Local history with thumbnails**: JPEG thumbnails in `filesDir/history`, hash dedup, cleanup on delete.
- **Settings**: category cards (Activation, Search, Languages, Appearance, History, About). App language: 249-language catalog.
- **Privacy**: no telemetry. Network only on explicit Search/Search image.

## Requirements

- Android 8.0 (API 26)+. Android 11+ (API 30) for screen capture via Accessibility.
- Overlay permission and SSS Accessibility Service.
- JDK 17 + Android SDK to build.

## Build and install

```bash
export JAVA_HOME="$HOME/.local/opt/jdk17"
export PATH="$JAVA_HOME/bin:$HOME/Android/Sdk/platform-tools:$PATH"
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Tesseract4Android needs JitPack on first build. Use `--offline` after.

## Usage

1. Open SSS, follow onboarding (overlay + accessibility). Optionally set as digital assistant.
2. Activate SSS. Hide floating button if you prefer gesture-only.
3. Long-press bubble or use assistant gesture to freeze screen.
4. Tap a word or draw a lasso (text → multi-select, image → crop).
5. Use selection capsule or base capsule (provider · search · translate all).
6. **X** closes capture; gear opens settings.

> Note: some system apps hide third-party overlays; use over launcher, browser, readers, etc.

## Privacy

- Online search sends your query and the selected provider's URL to that provider only. The app does not automatically contact Google, Bing, Yandex or any other engine when you chose one.
- Google web is rendered in an internal headless WebView so its JavaScript runs; only Google is contacted. Google result redirects are resolved with a Google request; the target site is contacted only when you tap Open.
- No telemetry, analytics, accounts or crash reporting.
- OCR (Tesseract) and translation (offline ES↔EN dictionary) run locally; no network.
- Image thumbnails are downloaded from the URL returned by the selected provider (provider CDN or result host) when you open the Images tab.
- History and thumbnails stay on the device; Android Auto Backup and device transfer are disabled.
- Default provider: DuckDuckGo (text and images). Change it in Settings → Search.

## Architecture

- **Kotlin + Jetpack Compose + Material 3 Expressive** (dynamic colors, MaterialShapes, expressive motion).
- **OverlayService**: `TYPE_APPLICATION_OVERLAY` for capsule and capture mode. OCR on dedicated thread.
- **SssAccessibilityService**: screen capture (`takeScreenshot`, API 30+), node reading fallback, gesture bar touch zone.
- **System assistant (`assist/`)**: voice interaction service + `SssAssistActivity` (ACTION_ASSIST).
- **OcrEngine**: Tesseract4Android (Apache 2.0), `tessdata_fast` in `assets/tessdata` (spa, eng, fra, deu, por, ita, rus).
- **LocalTranslator**: offline ES↔EN, dictionaries in `assets/dict`, no network.
- **SssPreferences**: SharedPreferences, JSON history (max 30, never leaves device), JPEG thumbnails.

## Projects used

- [Tesseract4Android](https://github.com/adaptech-cz/Tesseract4Android) — Apache 2.0
- [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) — Apache 2.0
- [Jetpack Compose](https://developer.android.com/jetpack/compose) — Apache 2.0
- [Material Components for Android](https://github.com/material-components/material-components-android) — Apache 2.0
- [AndroidX](https://developer.android.com/jetpack/androidx) — Apache 2.0
- [Kotlin](https://kotlinlang.org) — Apache 2.0

## Known limitations

- Translation is local ES↔EN only; not a neural model.
- OCR covers 7 languages; more can be added in `assets/tessdata`.
- Image search uses OCR text as query; Google/Yandex can also reverse-search a crop with image upload, other providers need a text query.
- Google web/images may return fewer results because Google shows a verification/captcha page or blocks automated requests; the app shows a provider-specific message and offers an "Open" button. Google web itself is rendered in an internal WebView so its JavaScript runs; Google Images may need scrolling/interaction to load lazy images.
- Yandex and Mojeek may return no results because they show a verification/captcha page or block automated requests; the app shows a provider-specific message.
- Android < 14 uses full-screen `takeScreenshot`; Android 14+ captures foreground window.
- Android < 11: no accessibility screen capture.
- Apps hiding third-party overlays won't show the capsule.

## License

MIT. See [LICENSE](LICENSE).
Tesseract4Android and `tessdata_fast` models under Apache 2.0.
