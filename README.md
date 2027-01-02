# LiveCap — Live Subtitles

Real-time on-device live captions and translation for Android. Watch any video, drama, lecture, stream, or call and read crisp subtitles—either directly in the spoken language or translated into yours—in a floating cinema overlay over any app.

Made by **[SiAM](https://github.com/siam38)** — local-first, open source, with zero accounts, zero subscriptions, zero analytics, and zero ads.

[![Latest release](https://img.shields.io/github/v/release/siam38/LiveCap?color=e11d48)](https://github.com/siam38/LiveCap/releases/latest)
[![Build](https://img.shields.io/github/actions/workflow/status/siam38/LiveCap/build.yml?label=build&color=2ea44f)](https://github.com/siam38/LiveCap/actions/workflows/build.yml)
[![License](https://img.shields.io/github/license/siam38/LiveCap?color=6366f1)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android%209.0%2B%20(System%20Audio%2010%2B)-131822)](#requirements)
[![Kotlin](https://img.shields.io/github/languages/top/siam38/LiveCap?color=7f52ff)](https://github.com/siam38/LiveCap)
[![TinyASR](https://img.shields.io/badge/TinyASR-v11%20(75%2B%20langs)-e11d48)](https://huggingface.co/TelegramMessenger/TinyASR)
[![Sherpa-ONNX](https://img.shields.io/badge/Sherpa--ONNX-2.0.1-0f766e)](https://github.com/k2-fsa/sherpa-onnx)
[![APK size](https://img.shields.io/badge/APK-~55%20MB-334155)](https://github.com/siam38/LiveCap/releases/latest)

---

## Floating Subtitle Experience

<p align="center">
  <img src="docs/screenshots/video-subtitles.jpg" alt="LiveCap rendering crisp floating subtitles over fullscreen video" width="100%" />
  <br />
  <sub>Real-time Mandarin → English system-audio subtitles over fullscreen video with HUD controls auto-hidden.</sub>
</p>

<p align="center">
  <img src="docs/screenshots/overlay-controls.jpg" alt="LiveCap floating overlay controls with side resize grips and snap guides" width="100%" />
  <br />
  <sub>Tap the subtitle bar to reveal live controls (<code>A-</code>/<code>A+</code>, <code>TR</code>, <code>CC</code>, <code>Fit</code>, <code>Bg</code>, <code>Recent</code>), side resize grips, and center snap guides.</sub>
</p>

---

## Coral Cinema Studio Interface

<p align="center">
  <table>
    <tr>
      <td align="center" width="33%">
        <img src="docs/screenshots/models.jpg" alt="LiveCap Models hub with TinyASR status and Speech & Audio controls" width="230" /><br />
        <strong>Models Hub</strong><br />
        <sub>TinyASR packs, Low-CPU saver, beam accuracy &amp; audio DSP</sub>
      </td>
      <td align="center" width="33%">
        <img src="docs/screenshots/engine-sheet.jpg" alt="LiveCap Speech Engine selector highlighting TinyASR v11" width="230" /><br />
        <strong>Speech Engine Picker</strong><br />
        <sub>TinyASR v11 (75+ langs) alongside Sherpa-ONNX, Built-in &amp; Whisper</sub>
      </td>
      <td align="center" width="33%">
        <img src="docs/screenshots/settings.jpg" alt="LiveCap Settings with Coral default palette, AMOLED mode and History" width="230" /><br />
        <strong>Settings &amp; Themes</strong><br />
        <sub>Coral default + 5 accents, AMOLED dark, 12 UI languages &amp; exports</sub>
      </td>
    </tr>
  </table>
</p>

---

## What's Inside LiveCap v2.2

### On-Device Speech & Translation Engines
- **TinyASR v11 *(Default · Recommended)*:** Ships with a 16 KB page-aligned native `arm64-v8a` runtime supporting **75+ offline languages** with compact packs (~34–74 MB), shared 1.9 MB Silero VAD, built-in punctuation & custom glossary boost, **Battery & Heat Saver (Low-CPU)** mode, and 3-tier **Caption Accuracy** (`Fast Beam 1` / `Balanced Beam 2` / `Best Beam 4`).
- **Seamless Engine Coexistence:** Switch anytime between **TinyASR v11**, **Sherpa-ONNX 2.0.1** (11 streaming languages), **Android Built-in**, and **Remote Whisper** without losing downloaded packs.
- **Offline & Self-Hosted Translation:** On-device **Google ML Kit** neural translation (~59 languages) plus self-hosted **LibreTranslate** support, or bypass translation completely with 1-tap **Captions Only** mode for minimum latency.

### Coral Cinema Studio UI & Navigation
- **Reorganized 4-Tab Workspace (`Live · Models · Overlay · Settings`):** Low-profile floating squircle dock with a gliding Coral top rim beam on phones and an adaptive side rail on tablets and foldables.
- **Cinema Broadcast Stage (`Live`):** Ambient Coral stage spotlight, live 15-bar reactive audio equalizer, morphing Start/Stop pill, untruncated vertical `LanguageRouteCard` with animated swap, tabular latency/CPU/RAM telemetry, and crisp single-line `Pause` / `Lock` controls.
- **6 Curated Palettes + AMOLED:** **Coral** default alongside **Cobalt**, **Amber**, **Mint**, **Iris**, and **Wallpaper (Material You)**, with Light, Dark, System, and **Pure Black (AMOLED)** canvas options plus matching Coral adaptive icon and splash screen.
- **12 Instant Built-In UI Languages:** Automatically matches your Android system language across English, বাংলা, 中文, 日本語, 한국어, Español, Français, हिन्दी, العربية (with full RTL layout), Tiếng Việt, Bahasa Indonesia, and Русский — plus cached on-device UI localization for ~47 additional languages.

### Broadcast Floating Overlay & Productivity
- **Live Overlay Studio (`Overlay`):** 16:9 cinema preview (Night / Daylight / Split backdrops), font & theme presets (**Cinema Dark**, **Broadcast Yellow**, borderless **Outline Only**), auto-fade silence timeout (`Never / 2s / 3s / 5s / 8s / 12s`), drag repositioning with magnetic snap guides, side-edge resize grips, recent cue copy peek, and pass-through touch lock.
- **Saved Presets, Custom Glossary & Exports (`Settings`):** 1-tap language/style presets, custom terminology & proper-noun replacement glossary, local **Transcript History** with search and `FileProvider`-backed `.srt`, `.txt`, and `.json` exports, plus an Android **Quick Settings Tile**.
- **Built-In Updater, Guided Setup & Issue Reporter:** Dedicated **Software Update** screen with formatted release changelogs, SHA-256 verification, and Stable/Pre-release channels; guided Onboarding with collapsible Android 13+ Restricted Settings helper; and a structured GitHub Issue Reporter sheet with optional privacy-safe diagnostics.

---

## On-Device Speech Engines

All speech packs are downloaded on demand over HTTPS directly from pinned HuggingFace repositories into app-private `noBackupFilesDir`:

| Engine | Languages | Typical Pack Size | Highlights |
| :--- | :--- | :--- | :--- |
| **TinyASR v11 *(Default)*** | **75+ languages** (`en`, `zh`, `yue`, `ja`, `ko`, `bn`, `hi`, `es`, `fr`, `ar`, `ru`, `vi`, `id`, `th`, and 60+ more) | ~34–74 MB + 1.9 MB Silero VAD | Compact, low memory, embedded punctuation, Low-CPU mode, tunable beam width |
| **Sherpa-ONNX 2.0.1** | **11 languages** (`en`, `zh`, `yue`, `ja`, `ko`, `fr`, `ru`, `ar`, `id`, `th`, `vi`) | ~73–339 MB | Streaming Zipformer, Paraformer & T-One CTC, bilingual ZH+EN pack |
| **Android Built-in** | Device-supported languages | 0 MB | Microphone-only fallback with zero download |
| **Remote Whisper** | Server-dependent | 0 MB | Connects to a user-hosted Whisper ASR endpoint |

---

## Architecture & Audio Pipeline

```
AudioRecord (System Audio via MediaProjection / Microphone · 16 kHz Mono PCM16)
  │
  ▼
AudioPreprocessor (High-pass DC-offset filter + Sample-Rate-Invariant AGC + Soft Limiter)
  │
  ▼
TinyASR v11 (Default · Silero VAD + 75+ langs)  /  Sherpa-ONNX 2.0.1 OnlineRecognizer
  │
  ▼
PartialHypothesisStabilizer (Word & CJK phrase loop filter + jitter hold)
  │
  ▼
CaptionForegroundService (Ordered final channel + Conflated clause preview + Custom Glossary)
  │
  ├──► MlKitTranslationRepository / LibreTranslateRepository (Bypassed in Captions Only)
  ├──► OverlayController (Resizable cinema dock, HUD controls, snap guides, auto-fade & lock)
  └──► TranscriptHistoryStore (Atomic local JSON store + FileProvider SRT/TXT/JSON export)
```

---

## Requirements

- **Android 9.0 (API 28)+** for Microphone captioning; **Android 10 (API 29)+** for System Audio capture (`AudioPlaybackCapture`).
- **Recommended Hardware:** 64-bit ARM (`arm64-v8a`), 4 GB+ RAM, 4+ CPU cores for smooth on-device TinyASR / Sherpa-ONNX + ML Kit operation. Lower-memory devices can switch to Remote Whisper + LibreTranslate anytime.

---

## Install & Setup

- **Package ID:** `com.siam38.livecap` (dev debug builds install side-by-side as `com.siam38.livecap.dev`).
- Download the latest signed APK from [GitHub Releases](https://github.com/siam38/LiveCap/releases/latest) or update directly in-app via **Settings → Software Update**.
- **Android 13+ Restricted Settings:** If *Display over other apps* is greyed out after sideloading, LiveCap includes a built-in step-by-step unlock guide with a 1-tap **Open App Info** shortcut.
- **Upgrading from LiveSub Pro (`com.siam38.livesubpro`):** LiveCap detects any older installed version before onboarding and walks you through removing it cleanly to prevent duplicate icons and reclaim old offline model storage.

---

## Feedback & Contributing

Bug reports, model feedback, and feature ideas are welcome via [GitHub Issues](https://github.com/siam38/LiveCap/issues) (or directly in-app via **Settings → Report an Issue**). Pull requests are welcome too.

---

## Credits

- Originally based on [LiveCaptionN / LiveTranscribe-Android](https://github.com/chartmann1590/LiveTranscribe-Android) by Charles Hartmann.

## License

Made by **[SiAM](https://github.com/siam38)** and released under the [MIT License](LICENSE).
