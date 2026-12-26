package com.charles.livecaptionn.translation

import android.util.Log
import com.charles.livecaptionn.BuildConfig
import com.charles.livecaptionn.data.SettingsRepository
import com.charles.livecaptionn.settings.CaptionSettings
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class LibreTranslateRepository(
    private val settingsRepository: SettingsRepository
) : TranslationRepository {

    private val sharedClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .writeTimeout(9, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
        }
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Volatile
    private var cachedBaseUrl: String? = null

    @Volatile
    private var cachedApi: LibreTranslateApi? = null

    private val cache = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > 300
    }

    private fun createApi(baseUrl: String): LibreTranslateApi {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(sharedClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(LibreTranslateApi::class.java)
    }

    private suspend fun api(): LibreTranslateApi {
        val settings = settingsRepository.settingsFlow.first()
        val url = settings.serverBaseUrl.trim().ifBlank { CaptionSettings.DEFAULT_BASE_URL }
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == url) return existing
        return synchronized(this) {
            if (cachedApi == null || cachedBaseUrl != url) {
                cachedApi = createApi(url)
                cachedBaseUrl = url
            }
            cachedApi!!
        }
    }

    override suspend fun translate(
        text: String,
        sourceCode: String,
        targetCode: String,
        autoDetect: Boolean
    ): String {
        val clean = text.trim()
        if (clean.isEmpty()) return clean
        if (targetCode.isBlank()) return clean

        val normalizedSrc = if (autoDetect || sourceCode.isBlank()) "auto" else normalizeCode(sourceCode)
        val normalizedDst = normalizeCode(targetCode)
        if (normalizedSrc == normalizedDst) return clean

        val cacheKey = "$normalizedSrc|$normalizedDst|$clean"
        synchronized(cache) { cache[cacheKey] }?.let { return it }

        return try {
            val req = TranslateRequest(
                q = clean,
                source = normalizedSrc,
                target = normalizedDst
            )
            val translated = api().translate(req).translatedText.trim()
            if (translated.isNotEmpty()) {
                synchronized(cache) { cache[cacheKey] = translated }
            }
            translated
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w("LibreTranslateRepo", "Translation failed.", t)
            ""
        }
    }

    private fun normalizeCode(code: String): String =
        when (val primary = code.trim().lowercase().substringBefore('-').substringBefore('_')) {
            "yue" -> "zh"
            else -> primary
        }
}
