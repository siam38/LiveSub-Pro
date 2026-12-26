package com.charles.livecaptionn.settings

enum class SttBackend(val label: String) {
    LOCAL_SHERPA("On-device Sherpa"),
    REMOTE_WHISPER("Remote Whisper"),
    ANDROID_BUILT_IN("Android Built-in");

    companion object {
        fun fromName(name: String): SttBackend =
            entries.firstOrNull { it.name == name } ?: LOCAL_SHERPA
    }
}
