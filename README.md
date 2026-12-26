# LiveSub Pro

Live subtitles for Android. Watch a video, drama, lecture or stream in another language and read it in yours, in a floating box over any app.

Modified and engineered by **[SiAM](https://github.com/siam38)**, based on [LiveCaptionN](https://github.com/chartmann1590/LiveTranscribe-Android) by [Charles Hartmann](https://github.com/chartmann1590).

[![Latest release](https://img.shields.io/github/v/release/siam38/LiveSub-Pro?color=2546d0)](https://github.com/siam38/LiveSub-Pro/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/siam38/LiveSub-Pro/build.yml?label=build&color=2ea44f)](https://github.com/siam38/LiveSub-Pro/actions/workflows/build.yml)
[![License](https://img.shields.io/github/license/siam38/LiveSub-Pro?color=6366f1)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%209.0%2B%20(System%20Audio%2010%2B)-131822)](#requirements)
[![Kotlin](https://img.shields.io/github/languages/top/siam38/LiveSub-Pro?color=7f52ff)](https://github.com/siam38/LiveSub-Pro)
[![Sherpa-ONNX](https://img.shields.io/badge/Sherpa--ONNX-2.0.1-0f766e)](https://github.com/k2-fsa/sherpa-onnx)
[![APK size](https://img.shields.io/badge/APK-~53%20MB-334155)](https://github.com/siam38/LiveSub-Pro/releases/latest)

Speech is conditioned and recognized **on your device** with [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx) streaming models, translated on-device with Google ML Kit, and presented in a responsive broadcast subtitle dock — with no account, no subscription, no analytics, and no ads.

---

## Key Highlights

- **Broadcast-Grade Floating Subtitles with Auto-Fade Silence Clearing** — Subtitles smoothly fade out after a configurable silence timeout (`Off / 3s / 5s / 8s / 12s`) so quiet scenes never stay stuck on the last spoken sentence. Includes progressive clause-boundary previews on every utterance, borderless outline-only mode (`0%` opacity + text shadow), width/alignment/max-lines/corner-radius controls, bilingual stacking order, tap-to-reveal auto-hiding controls (`A-`/`A+`/`CC`/Recent scroll-back copy peek), and pass-through touch lock.
- **Broadcast Studio UI & Dedicated Settings** — Organized into 4 clean workspaces (**Live**, **Overlay**, **Tools**, **Settings**) with Light/Dark/System themes, a live 16:9 cinema preview, custom presets, case-aware glossary, Quick Settings Tile (`QuickCaptionTileService`), and `FileProvider`-backed `.srt`, `.txt`, and `.json` exports.
- **Modern In-App Software Updater** — Dedicated **Settings → Software Update** screen with Stable / Pre-release channel selection, formatted Markdown changelogs, live download speed/progress, SHA-256 package verification, and direct Android installer handoff.
- **Signal-Conditioned Audio Capture & Configurable Sensitivity** — Supports **System Audio** (`AudioPlaybackCapture` via `MediaProjection` on Android 10+) and **Microphone** capture with DC-offset filtering, sample-rate-invariant AGC, soft limiting, and configurable endpoint sensitivity (`Fast 0.35s` / `Balanced 0.50s` / `Accurate 0.85s`).
- **On-Device & Self-Hosted Engines** — Supports **On-Device Sherpa-ONNX**, **Android Built-in**, and **Remote Whisper** speech recognition alongside **Google ML Kit** (~59 offline languages including Cantonese `yue → zh`) and **LibreTranslate** (with optional API key).

---

## On-Device Speech Models (Sherpa-ONNX 2.0.1)

Models are downloaded on demand in-app from HuggingFace into `noBackupFilesDir`:

| Model ID | Display Name | Supported Languages | Size | Architecture |
| :--- | :--- | :--- | :--- | :--- |
| `en-2023` | **English (Fast Streaming)** | English (`en`) | ~73 MB | Streaming Zipformer Transducer (INT8) |
| `zh-2025` | **Chinese (2025, Chinese only)** | Mandarin Chinese (`zh`) | ~167 MB | Streaming Zipformer Transducer (INT8) |
| `bilingual-zh-en` | **Chinese + English (bilingual)** | Chinese (`zh`), English (`en`) | ~199 MB | Streaming Zipformer Transducer (INT8) |
| `ko-2024` | **Korean** | Korean (`ko`) | ~132 MB | Streaming Zipformer Transducer (INT8) |
| `fr-2023` | **French** | French (`fr`) | ~128 MB | Streaming Zipformer Transducer (INT8) |
| `ru-tone` | **Russian** | Russian (`ru`) | ~144 MB | Streaming T-One CTC |
| `yue-paraformer` | **Cantonese + Chinese + English** | Cantonese (`yue`), Chinese (`zh`), English (`en`) | ~239 MB | Streaming Paraformer (INT8) |
| `multi-2025` | **Multilingual (8-language pack)** | Japanese (`ja`), Arabic (`ar`), Indonesian (`id`), Thai (`th`), Vietnamese (`vi`), Russian (`ru`), Chinese (`zh`), English (`en`) | ~339 MB | Streaming Zipformer + BPE (INT8) |

> **Compatibility Fallback:** If you already have `bilingual-zh-en` or `multi-2025` installed, LiveSub Pro automatically reuses it when you select English (`en`) or Chinese (`zh`) without forcing an extra download.

---

## Architecture & Pipeline

```
AudioRecord (Mic / AudioPlaybackCapture 16 kHz Mono PCM16)
  │
  ▼
AudioPreprocessor (High-pass DC-blocker + Sample-Rate-Invariant AGC + Soft Limiter)
  │
  ▼
Sherpa-ONNX 2.0.1 OnlineRecognizer (Configurable 0.35s / 0.50s / 0.85s endpointing)
  │
  ▼
PartialHypothesisStabilizer (1..3 word & CJK phrase loop filter + 1-frame jitter hold)
  │
  ▼
CaptionForegroundService (Ordered final channel + Conflated clause preview + Glossary)
  │
  ├──► MlKitTranslationRepository / LibreTranslateRepository (Cached offline / LRU)
  ├──► OverlayController (Broadcast dock with auto-fade silence clear, lock & scroll-back)
  └──► TranscriptHistoryStore (Debounced atomic JSON store + FileProvider SRT/TXT/JSON)
```

---

## Requirements

- **Android 9.0 (API 28)+** for Microphone captioning; **Android 10 (API 29)+** for System Audio capture.
- **Recommended Hardware:** 64-bit ARM (`arm64-v8a`), 4 GB+ RAM, 4+ CPU cores for on-device Sherpa-ONNX + ML Kit. Devices below 2.5 GB RAM automatically fall back to Remote Whisper & LibreTranslate mode.

---

## Install & Release Signing

- **Package ID:** `com.siam38.livesubpro` (dev debug builds install side-by-side as `com.siam38.livesubpro.dev`).
- Download the latest APK from [Releases](https://github.com/siam38/LiveSub-Pro/releases) or update directly in-app via **Settings → Software Update**.
- **CI Release Signing:** Configure `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and `KEY_PASSWORD` in GitHub Repository Secrets for persistent release signing across updates.

---

## Contributors

- **[SiAM](https://github.com/siam38)** — Modified and engineered LiveSub Pro: the redesign, on-device Sherpa engine, dashboard, floating box and current feature set.
- **[Charles Hartmann](https://github.com/chartmann1590)** — Author of the original LiveCaptionN app this project is based on.

Bug reports and ideas are welcome through [Issues](https://github.com/siam38/LiveSub-Pro/issues), and pull requests are welcome too.

---

## Credits & License

- Modified and engineered by **[SiAM](https://github.com/siam38)**.
- Based on [LiveCaptionN / LiveTranscribe-Android](https://github.com/chartmann1590/LiveTranscribe-Android) by **[Charles Hartmann (chartmann1590)](https://github.com/chartmann1590)**.
- Speech recognition runtime and models by [k2-fsa / sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx).
- Licensed under the [MIT License](LICENSE).
