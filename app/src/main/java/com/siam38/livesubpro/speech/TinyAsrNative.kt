package com.siam38.livesubpro.speech

/**
 * JNI binding to `libtinyasr_jni.so` (Telegram's TinyASR v11 + Silero VAD static runtime).
 *
 * Loading is guarded safely so JVM unit tests and unsupported ABIs degrade gracefully
 * rather than crashing at class-init time.
 */
object TinyAsrNative {

    @Volatile
    var isAvailable: Boolean = false
        private set

    @Volatile
    var loadError: String? = null
        private set

    init {
        try {
            System.loadLibrary("tinyasr_jni")
            isAvailable = true
        } catch (t: Throwable) {
            isAvailable = false
            loadError = t.message ?: t::class.java.simpleName
        }
    }

    @JvmStatic
    external fun nativeVersion(): Int

    @JvmStatic
    external fun nativePinToBigCores(): Int

    @JvmStatic
    external fun nativeLoadFile(
        asrPath: String,
        vadPath: String,
        errOut: Array<String?>
    ): Long

    @JvmStatic
    external fun nativeSetThreads(modelPtr: Long, threads: Int)

    @JvmStatic
    external fun nativeGetLanguages(modelPtr: Long): Array<String>

    @JvmStatic
    external fun nativeFreeModel(modelPtr: Long)

    @JvmStatic
    external fun nativeSessionNew(
        modelPtr: Long,
        lang: String,
        beam: Int,
        lowCpu: Boolean,
        errOut: Array<String?>
    ): Long

    @JvmStatic
    external fun nativeSessionSetContext(
        sessionPtr: Long,
        title: String?,
        description: String?,
        caption: String?,
        score: Float
    )

    @JvmStatic
    external fun nativeSessionPush(
        sessionPtr: Long,
        pcm: FloatArray,
        count: Int
    ): ByteArray?

    @JvmStatic
    external fun nativeSessionFinish(sessionPtr: Long): ByteArray?

    @JvmStatic
    external fun nativeSessionFree(sessionPtr: Long)
}
