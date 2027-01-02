<div align="center">
  <img src="docs/icon.svg" alt="KitsuSub 图标" width="88" height="88" />
  <h1>KitsuSub</h1>
  <p><strong>适用于 Android 的实时端侧字幕与翻译悬浮窗应用。</strong></p>

  <p>
    <a href="https://github.com/siam38/KitsuSub/releases/latest">
      <img src="https://img.shields.io/github/v/release/siam38/KitsuSub?color=e11d48&label=release" alt="最新版本" />
    </a>
    <a href="https://github.com/siam38/KitsuSub/actions/workflows/build.yml">
      <img src="https://img.shields.io/github/actions/workflow/status/siam38/KitsuSub/build.yml?label=build&color=2ea44f" alt="构建状态" />
    </a>
    <img src="https://img.shields.io/badge/Android-9.0%2B-3ddc84?logo=android&logoColor=white" alt="Android 9.0+" />
    <a href="LICENSE">
      <img src="https://img.shields.io/github/license/siam38/KitsuSub?color=6366f1" alt="MIT 许可证" />
    </a>
  </p>

  <p>
    <a href="README.md">English</a> · <strong>简体中文</strong>
  </p>

  <p>
    <a href="https://github.com/siam38/KitsuSub/releases/latest">下载 APK</a> ·
    <a href="#功能特性">功能特性</a> ·
    <a href="#界面预览">界面预览</a> ·
    <a href="#语音与翻译引擎">引擎支持</a> ·
    <a href="#致谢">致谢</a>
  </p>
</div>

---

**KitsuSub** 可实时采集系统音频或麦克风声音，在本地设备完成语音识别，并将原文或译文以清爽的悬浮字幕形式显示在任意应用上方。

由 **[SiAM](https://github.com/siam38)** 开发。开源、本地优先，无需账号、无订阅、无广告。

## 界面预览

<p align="center">
  <img src="docs/screenshots/video-subtitles.jpg" alt="KitsuSub 全屏视频悬浮字幕效果" width="100%" />
</p>

<p align="center">
  <img src="docs/screenshots/overlay-controls.jpg" alt="KitsuSub 悬浮窗快捷控制与边缘缩放" width="100%" />
</p>

<p align="center">
  <img src="docs/screenshots/live.jpg" alt="实时字幕主界面" width="23%" />
  &nbsp;
  <img src="docs/screenshots/models.jpg" alt="模型与音频管理" width="23%" />
  &nbsp;
  <img src="docs/screenshots/engine-sheet.jpg" alt="语音识别引擎选择" width="23%" />
  &nbsp;
  <img src="docs/screenshots/settings.jpg" alt="外观与设置界面" width="23%" />
</p>

## 功能特性

- **端侧离线语音识别** — 默认内置 **TinyASR**（支持 75+ 种离线语言，模型体积小巧，自带标点、低功耗省电模式与 3 档解码精度），同时支持 **Sherpa-ONNX**、**Android 系统内置识别** 与 **远程 Whisper**。
- **系统音频与麦克风采集** — 适用于视频、剧集、直播、网课与通话字幕（Android 10+ 支持系统内录，Android 9+ 支持麦克风），内置自适应增益（AGC）、直流偏移滤波与可调断句灵敏度。
- **离线与自托管翻译** — 支持端侧 **Google ML Kit**（约 59 种离线语言）与自托管 **LibreTranslate**，并可一键切换至 **仅字幕模式** 获得最低延迟。
- **可自定义悬浮字幕条** — 支持拖动定位与居中吸附、左右边缘实时调节宽度、多种字体与主题样式、静音自动淡出、防误触穿透锁定，以及轻触展开快捷控制栏（`A-`/`A+`、`TR`、`CC`、`Fit`、`Bg`、`Recent`）。
- **主题外观与多语言界面** — 支持 Material You 壁纸取色与多款精选配色（珊瑚红、钴蓝、琥珀、薄荷、鸢尾），提供浅色、深色与纯黑（AMOLED）模式，内置 12 种界面语言并支持 RTL 布局。
- **预设、词库与字幕导出** — 支持一键切换语言/样式预设、自定义专有名词替换词库、本地字幕历史检索，以及导出为 `.srt`、`.txt` 或 `.json` 文件。

## 语音与翻译引擎

离线语音模型可在应用内按需下载并保存于本地，无需持续联网。

| 引擎 | 支持语言 | 运行方式 | 说明 |
| :--- | :--- | :--- | :--- |
| **TinyASR *（默认）*** | 75+ 种语言 | 端侧离线 | 轻量模型包（约 34–74 MB）、Silero VAD、内置标点、低功耗模式与 Beam 1/2/4 |
| **Sherpa-ONNX** | 11 种语言 | 端侧离线 | 流式 Zipformer、Paraformer 与 T-One CTC 模型 |
| **Android 系统内置** | 取决于设备 | 系统内置 | 仅支持麦克风输入，无需下载模型 |
| **远程 Whisper** | 取决于服务端 | 自托管 | 连接你自建的 Whisper HTTP 识别接口 |

**翻译引擎：** 端侧离线 **Google ML Kit**（约 59 种语言）或自托管 **LibreTranslate**。

## 下载与运行要求

- **下载安装：** 前往 **[GitHub Releases](https://github.com/siam38/KitsuSub/releases/latest)** 下载最新签名版 APK（包名：`com.siam38.kitsusub`）。
- **系统要求：** Android 9.0+（麦克风）/ Android 10+（系统内录）。
- **推荐配置：** 64 位 ARM（`arm64-v8a`），4 GB 及以上内存以获得流畅的离线识别体验。
- **Android 13+ 侧载提示：** 若侧载安装后无法开启“显示在其他应用上层”权限，请前往 **应用信息 → 右上角 ⋮ → 允许受限设置**。

## 致谢

- 灵感来源于 Charles Hartmann 的 [LiveCaptionN / LiveTranscribe-Android](https://github.com/chartmann1590/LiveTranscribe-Android)。
- [TelegramMessenger / TinyASR](https://huggingface.co/TelegramMessenger/TinyASR) — 端侧神经语音识别引擎与离线模型。
- [k2-fsa / sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) — 离线流式语音识别运行时与模型。
- [Silero VAD](https://github.com/snakers4/silero-vad) — 语音活动检测模型。
- [Google ML Kit](https://developers.google.com/ml-kit/language/translation) & [LibreTranslate](https://github.com/LibreTranslate/LibreTranslate) — 离线与自托管翻译引擎。

## 许可证

本项目基于 [MIT License](LICENSE) 开源，详见 [LICENSE](LICENSE) 文件。
