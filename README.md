# LiveCap — Live Subtitles

> *Formerly **LiveSub Pro** — rebranded to **LiveCap** (`com.siam38.livecap`) with TinyASR v11 and the redesigned Coral Cinema Studio interface.*

Live subtitles and real-time translation for Android. Watch a video, drama, lecture, or stream and read live captions—either directly in the spoken language or translated into yours—in a floating overlay over any app.

Modified and engineered by **[SiAM](https://github.com/siam38)**, based on [LiveCaptionN](https://github.com/chartmann1590/LiveTranscribe-Android) by [Charles Hartmann](https://github.com/chartmann1590).

[![Latest release](https://img.shields.io/github/v/release/siam38/LiveCap?color=e11d48)](https://github.com/siam38/LiveCap/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/siam38/LiveCap/build.yml?label=build&color=2ea44f)](https://github.com/siam38/LiveCap/actions/workflows/build.yml)
[![License](https://img.shields.io/github/license/siam38/LiveCap?color=6366f1)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%209.0%2B%20(System%20Audio%2010%2B)-131822)](#requirements)
[![Kotlin](https://img.shields.io/github/languages/top/siam38/LiveCap?color=7f52ff)](https://github.com/siam38/LiveCap)
[![TinyASR](https://img.shields.io/badge/TinyASR-v11%20(75%2B%20langs)-e11d48)](https://huggingface.co/TelegramMessenger/TinyASR)
[![Sherpa-ONNX](https://img.shields.io/badge/Sherpa--ONNX-2.0.1-0f766e)](https://github.com/k2-fsa/sherpa-onnx)
[![APK size](https://img.shields.io/badge/APK-~55%20MB-334155)](https://github.com/siam38/LiveCap/releases/latest)

Speech is conditioned and recognized **on your device** with **[TinyASR v11](https://huggingface.co/TelegramMessenger/TinyASR)** (default, 75+ offline languages) or **[Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx)** streaming models, optionally translated on-device with Google ML Kit, and rendered in a customizable floating subtitle dock—with no account, no subscription, no analytics, and no ads.

<p align="center">
  <img src="docs/screenshots/video-subtitles.jpg" alt="LiveCap showing clean floating subtitles over fullscreen video" width="100%" />
  <br />
  <sub>Real-time Mandarin → English system-audio subtitles over fullscreen video with controls auto-hidden.</sub>
</p>

<p align="center">
  <img src="docs/screenshots/overlay-controls.jpg" alt="LiveCap expanded floating overlay controls with resize handles, quick toggles, and snap guide" width="100%" />
  <br />
  <sub>Tap the subtitle bar to reveal live controls (<code>A-</code>/<code>A+</code>, <code>TR</code>, <code>CC</code>, <code>Fit</code>, <code>Bg</code>, <code>Recent</code>), edge resize handles, and snap-to-center guides.</sub>
</p>

---

## Key Highlights

- **On-Device TinyASR v11 (Default) + Coexisting Sherpa-ONNX** — Ships with Telegram's 16 KB-aligned **TinyASR v11** native engine (`arm64-v8a`) supporting **75+ offline languages** with compact packs (~74 MB) and shared Silero VAD, coexisting cleanly alongside **Sherpa-ONNX 2.0.1**, **Android Built-in**, and **Remote Whisper**.
- **Cinema Studio UI & Coral Default Theme** — Four focused workspaces (**Live · Models · Overlay · Settings**) inside a sleek floating squircle dock with a gliding Coral rim beam, a reactive 15-bar live audio equalizer stage, high-contrast controls, vertical `LanguageRouteCard`, and 6 accent themes (Coral default, Cobalt, Amber, Mint, Iris, Wallpaper Material You) plus Light/Dark/Pure Black AMOLED modes.
- **Translate or Captions Only Mode** — Switch with one tap between live **Translate** mode and direct **Captions Only** transcription (zero translation overhead) from either the **Live** workspace or the floating overlay's `TR` toggle.
- **Reworked Floating Subtitle Overlay** — Clean rounded broadcast dock with balanced multi-line wrapping, smooth auto-fade silence clearing (`Never / 2s / 3s default / 5s / 8s / 12s`), drag-to-reposition with center/zone snap guides, side edge resize grips for instant width adjustment, tap-to-reveal HUD (`A-`/`A+`, `TR`, `CC`, `Fit`, `Bg`, `Recent` scroll-back copy peek), and pass-through touch lock.
- **Automatic App Language & Multi-Language UI** — Automatically follows your Android device language out of the box with **12 instant built-in offline UI packs** (English, Bengali, Chinese, Japanese, Korean, Spanish, French, Hindi, Arabic with RTL layout, Vietnamese, Indonesian, and Russian), plus on-device ML Kit UI localization with local caching for ~47 additional languages.
- **Resilient In-App Software Updater** — Dedicated **Settings → Software Update** screen with Stable / Pre-release channels, Markdown changelogs, live download progress, SHA-256 verification, direct Android installer handoff, and automatic GitHub Web/Atom fallback.
- **Signal-Conditioned Audio Capture & Flexible Engines** — Supports **System Audio** (`AudioPlaybackCapture` via `MediaProjection` on Android 10+) and **Microphone** capture with DC-offset filtering, adaptive gain (AGC), soft limiting, and 5-step endpoint sensitivity (`0.35s`–`1.25s`), plus **Google ML Kit** (~59 offline languages) and **LibreTranslate**.

---

## On-Device Speech Engines

Models are downloaded on demand in-app from HuggingFace into `noBackupFilesDir`:

- **TinyASR v11 *(Default · Recommended)*:** 75+ offline languages (Mandarin, Cantonese, English, Japanese, Korean, Bengali, Hindi, Spanish, French, Arabic, Russian, Vietnamese, Indonesian, Thai, and more) with compact `.tzf` packs + shared 1.9 MB Silero VAD.
- **Sherpa-ONNX 2.0.1 *(Alternative)*:** 11 languages across streaming Zipformer, Paraformer, and T-One CTC packs (`en-2023`, `zh-2025`, `bilingual-zh-en`, `ko-2024`, `fr-2023`, `ru-tone`, `yue-paraformer`, `multi-2025`).

---

## Architecture & Pipeline

```
AudioRecord (Mic / AudioPlaybackCapture 16 kHz Mono PCM16)
  │
  ▼
AudioPreprocessor (High-pass DC-blocker + Sample-Rate-Invariant AGC + Soft Limiter)
  │
  ▼
TinyASR v11 (Default, Silero VAD + 75+ langs) / Sherpa-ONNX 2.0.1 OnlineRecognizer
  │
  ▼
PartialHypothesisStabilizer (1..3 word & CJK phrase loop filter + 1-frame jitter hold)
  │
  ▼
CaptionForegroundService (Ordered final channel + Conflated clause preview + Glossary)
  │
  ├──► MlKitTranslationRepository / LibreTranslateRepository (Bypassed in Captions Only mode)
  ├──► OverlayController (Resizable broadcast dock with snap guides, HUD controls, auto-fade & lock)
  └──► TranscriptHistoryStore (Debounced atomic JSON store + FileProvider SRT/TXT/JSON)
```

---

## Requirements

- **Android 9.0 (API 28)+** for Microphone captioning; **Android 10 (API 29)+** for System Audio capture.
- **Recommended Hardware:** 64-bit ARM (`arm64-v8a`), 4 GB+ RAM, 4+ CPU cores for on-device TinyASR / Sherpa-ONNX + ML Kit. Devices below 2.5 GB RAM automatically fall back to Remote Whisper & LibreTranslate mode.

---

## Install & Setup

- **Package ID:** `com.siam38.livecap` (dev debug builds install side-by-side as `com.siam38.livecap.dev`).
- Download the latest signed APK from [Releases](https://github.com/siam38/LiveCap/releases/latest) or update directly in-app via **Settings → Software Update**.
- **Android 13+ Restricted Settings:** If *Display over other apps* is greyed out after sideloading, LiveCap includes a built-in step-by-step guide with a 1-tap **Open App Info** shortcut to unlock *Allow restricted settings*.
- **Upgrading from LiveSub Pro (`com.siam38.livesubpro`) or LiveCaptionN (`com.charles.livecaptionn`):** LiveCap automatically detects any remaining older version(s) before onboarding and guides you through removing them cleanly to avoid duplicate icons and reclaim old speech model storage.

---

## Contributors

- **[SiAM](https://github.com/siam38)** — Engineered LiveCap (formerly LiveSub Pro): TinyASR v11 integration, Cinema Studio UI, on-device Sherpa engine, floating broadcast overlay, and full feature set.
- **[Charles Hartmann](https://github.com/chartmann1590)** — Author of the original LiveCaptionN app this project is based on.

Bug reports and ideas are welcome through [Issues](https://github.com/siam38/LiveCap/issues), and pull requests are welcome too.

---

## Credits & License

- Modified and engineered by **[SiAM](https://github.com/siam38)**.
- Based on [LiveCaptionN / LiveTranscribe-Android](https://github.com/chartmann1590/LiveTranscribe-Android) by **[Charles Hartmann (chartmann1590)](https://github.com/chartmann1590)**.
- Speech recognition runtimes and models by [TelegramMessenger / TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) and [k2-fsa / sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx).
- Licensed under the [MIT License](LICENSE).
