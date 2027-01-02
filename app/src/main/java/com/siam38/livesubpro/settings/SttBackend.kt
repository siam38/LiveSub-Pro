package com.siam38.livesubpro.settings

enum class SttBackend(val label: String) {
    LOCAL_TINYASR("On-device TinyASR"),
    LOCAL_SHERPA("On-device Sherpa"),
    REMOTE_WHISPER("Remote Whisper"),
    ANDROID_BUILT_IN("Android Built-in");

    val isOnDevice: Boolean
        get() = this == LOCAL_TINYASR || this == LOCAL_SHERPA

    companion object {
        fun fromName(name: String): SttBackend =
            entries.firstOrNull { it.name == name } ?: LOCAL_TINYASR
    }
}
