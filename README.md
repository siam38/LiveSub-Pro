<div align="center">
  <img src="docs/icon.svg" alt="KitsuSub icon" width="88" height="88" />
  <h1>KitsuSub</h1>
  <p><strong>Real-time on-device live captions and subtitle translation for Android.</strong></p>

  <p>
    <a href="https://github.com/siam38/KitsuSub/releases/latest">
      <img src="https://img.shields.io/github/v/release/siam38/KitsuSub?color=e11d48&label=release" alt="Latest release" />
    </a>
    <a href="https://github.com/siam38/KitsuSub/actions/workflows/build.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/siam38/KitsuSub/build.yml?label=build&color=2ea44f" alt="Build status" />
    </a>
    <img src="https://img.shields.io/badge/Android-9.0%2B-3ddc84?logo=android&logoColor=white" alt="Android 9.0+" />
    <a href="LICENSE">
      <img src="https://img.shields.io/github/license/siam38/KitsuSub?color=6366f1" alt="MIT License" />
    </a>
  </p>

  <p>
    <strong>English</strong> · <a href="README_CN.md">简体中文</a>
  </p>

  <p>
    <a href="https://github.com/siam38/KitsuSub/releases/latest">Download APK</a> ·
    <a href="#features">Features</a> ·
    <a href="#screenshots">Screenshots</a> ·
    <a href="#engines">Engines</a> ·
    <a href="#credits">Credits</a>
  </p>
</div>

---

**KitsuSub** captures system audio or microphone input, transcribes speech locally on your device, and displays clean live subtitles—original or translated—in a floating overlay over any app.

Made by **[SiAM](https://github.com/siam38)**. Open source, local-first, with no accounts, subscriptions, or ads.

## Screenshots

<p align="center">
  <img src="docs/screenshots/video-subtitles.jpg" alt="KitsuSub floating subtitles over fullscreen video" width="100%" />
</p>

<p align="center">
  <img src="docs/screenshots/overlay-controls.jpg" alt="KitsuSub floating overlay controls and resize handles" width="100%" />
</p>

<p align="center">
  <img src="docs/screenshots/live.jpg" alt="Live screen" width="23%" />
  &nbsp;
  <img src="docs/screenshots/models.jpg" alt="Models screen" width="23%" />
  &nbsp;
  <img src="docs/screenshots/engine-sheet.jpg" alt="Speech engine picker" width="23%" />
  &nbsp;
  <img src="docs/screenshots/settings.jpg" alt="Settings screen" width="23%" />
</p>

## Features

- **On-Device Speech Recognition** — Uses **TinyASR** by default (75+ offline languages with compact packs, Low-CPU battery saver, tunable beam accuracy, and built-in punctuation), with support for **Sherpa-ONNX**, **Android Built-in**, and **Remote Whisper**.
- **System Audio & Microphone** — Live captions for videos, streams, lectures, and calls (Android 10+ system audio, Android 9+ microphone) with adaptive gain (AGC), DC-offset filtering, and configurable endpoint sensitivity.
- **Offline & Self-Hosted Translation** — Real-time translation via on-device **Google ML Kit** (~59 languages) or self-hosted **LibreTranslate**, plus a 1-tap **Captions Only** mode for minimum latency.
- **Floating Subtitle Overlay** — Drag to reposition with snap guides, resize from the side edges, customize fonts/themes and silence auto-fade, lock touch pass-through, or tap to reveal quick HUD controls (`A-`/`A+`, `TR`, `CC`, `Fit`, `Bg`, `Recent`).
- **Themes & Localization** — Material You wallpaper theming plus curated accent palettes (Coral, Cobalt, Amber, Mint, Iris), Light / Dark / Pure Black (AMOLED) modes, and 12 built-in interface languages with RTL support.
- **Presets, Glossary & Exports** — Save quick language/overlay presets, define custom terminology replacements, search local transcript history, and export captions to `.srt`, `.txt`, or `.json`.

## Engines

Speech packs are downloaded on demand inside the app and stored locally for offline use.

| Engine | Languages | Mode | Notes |
| :--- | :--- | :--- | :--- |
| **TinyASR *(Default)*** | 75+ languages | Offline | Compact packs (~34–74 MB), Silero VAD, punctuation, Low-CPU & Beam 1/2/4 |
| **Sherpa-ONNX** | 11 languages | Offline | Streaming Zipformer, Paraformer & T-One CTC models |
| **Android Built-in** | Device-supported | OS | Microphone-only fallback, no model download |
| **Remote Whisper** | Server-dependent | Self-hosted | Connects to your own Whisper ASR HTTP server |

**Translation:** On-device **Google ML Kit** (~59 languages) or self-hosted **LibreTranslate**.

## Download & Requirements

- **Download:** Grab the latest signed APK (`com.siam38.kitsusub`) from **[GitHub Releases](https://github.com/siam38/KitsuSub/releases/latest)**.
- **Minimum OS:** Android 9.0 (Microphone) / Android 10 (System Audio).
- **Recommended Hardware:** 64-bit ARM (`arm64-v8a`), 4 GB+ RAM for smooth offline recognition.
- **Android 13+ Sideloading:** If *Display over other apps* is greyed out after installing the APK, open **App Info → ⋮ → Allow restricted settings**.

## Credits

- Inspired from [LiveCaptionN / LiveTranscribe-Android](https://github.com/chartmann1590/LiveTranscribe-Android) by Charles Hartmann.
- [TelegramMessenger / TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) — On-device neural speech recognition engine and models.
- [k2-fsa / sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) — Offline streaming ASR runtime and models.
- [Silero VAD](https://github.com/snakers4/silero-vad) — Voice activity detection.
- [Google ML Kit](https://developers.google.com/ml-kit/language/translation) & [LibreTranslate](https://github.com/LibreTranslate/LibreTranslate) — Translation engines.

## License

This project is licensed under the [MIT License](LICENSE) — see the [LICENSE](LICENSE) file for details.
