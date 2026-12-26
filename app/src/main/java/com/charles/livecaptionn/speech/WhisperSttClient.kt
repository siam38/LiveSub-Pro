package com.charles.livecaptionn.speech

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class TranscribeOutcome(
    val text: String,
    val errorMessage: String? = null
)

class WhisperSttClient(
    private val client: OkHttpClient = defaultClient()
) {
    suspend fun transcribe(wavData: ByteArray, sttUrl: String, languageCode: String?): TranscribeOutcome =
        withContext(Dispatchers.IO) {
            try {
                val cleanUrl = sttUrl.trim()
                if (cleanUrl.isBlank()) {
                    return@withContext TranscribeOutcome("", "Speech-to-text URL is empty")
                }
                val separator = if ("?" in cleanUrl) "&" else "?"
                val validLang = languageCode
                    ?.trim()
                    ?.takeIf { it.isNotBlank() && !it.equals("auto", ignoreCase = true) }
                val languageParam = validLang?.let {
                    "&language=${URLEncoder.encode(it, "UTF-8")}"
                }.orEmpty()
                val url = "${cleanUrl}${separator}task=transcribe$languageParam"

                val body = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart(
                        "audio_file", "audio.wav",
                        wavData.toRequestBody("audio/wav".toMediaType())
                    )
                    .build()

                val request = Request.Builder().url(url).post(body).build()

                client.newCall(request).execute().use { response ->
                    val bodyStr = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@use TranscribeOutcome(
                            "",
                            "Speech server error HTTP ${response.code}"
                        )
                    }
                    try {
                        TranscribeOutcome(JSONObject(bodyStr).optString("text", "").trim())
                    } catch (_: Exception) {
                        TranscribeOutcome("", "Speech server returned invalid response")
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w("WhisperSttClient", "STT request failed", t)
                TranscribeOutcome("", sttFailureMessage(sttUrl, t))
            }
        }

    private fun sttFailureMessage(sttUrl: String, t: Throwable): String {
        val host = runCatching { URL(sttUrl.trim()).host.lowercase() }.getOrNull()
        return when (t) {
            is SocketTimeoutException -> "Speech server timed out (check URL and network)"
            is UnknownHostException -> "Speech server host not found"
            is ConnectException -> {
                if (host == "localhost" || host == "127.0.0.1" || host == "::1") {
                    "Cannot connect to speech server at $host. Forward the port with adb reverse tcp:9000 tcp:9000 or use an HTTPS server URL."
                } else {
                    "Cannot connect to speech server"
                }
            }
            else -> {
                val msg = t.message.orEmpty()
                if (msg.contains("CLEARTEXT", ignoreCase = true)) {
                    "Cleartext HTTP is blocked for remote hosts. Use HTTPS or localhost via adb reverse."
                } else {
                    "Speech request failed"
                }
            }
        }
    }

    companion object {
        private fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
