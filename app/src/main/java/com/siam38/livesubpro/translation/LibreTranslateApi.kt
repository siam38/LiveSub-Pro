package com.siam38.livesubpro.translation

import com.squareup.moshi.Json
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class LibreLanguage(
    @param:Json(name = "code") val code: String,
    @param:Json(name = "name") val name: String
)

data class TranslateRequest(
    @param:Json(name = "q") val q: String,
    @param:Json(name = "source") val source: String,
    @param:Json(name = "target") val target: String,
    @param:Json(name = "format") val format: String = "text",
    @param:Json(name = "api_key") val apiKey: String? = null
)

data class TranslateResponse(
    @param:Json(name = "translatedText") val translatedText: String
)

interface LibreTranslateApi {
    @GET("languages")
    suspend fun languages(): List<LibreLanguage>

    @POST("translate")
    suspend fun translate(@Body request: TranslateRequest): TranslateResponse
}
