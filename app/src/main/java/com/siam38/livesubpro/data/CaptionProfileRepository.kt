package com.siam38.livesubpro.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

data class CaptionProfile(
    val id: String = newTranscriptId(),
    val name: String,
    val sourceLanguage: String,
    val targetLanguage: String,
    val textSizeSp: Float = 20f,
    val showOriginal: Boolean = true,
    val proOnly: Boolean = false,
    val translationEnabled: Boolean = true
)

interface CaptionProfileRepository {
    suspend fun list(): List<CaptionProfile>
    suspend fun save(profile: CaptionProfile)
    suspend fun delete(id: String): Boolean
}

class FileCaptionProfileRepository private constructor(private val file: File) : CaptionProfileRepository {
    constructor(context: Context) : this(File(context.filesDir, "caption_profiles.json"))
    internal constructor(file: File, forTesting: Boolean = true) : this(file)

    private val mutex = Mutex()

    override suspend fun list(): List<CaptionProfile> = mutex.withLock {
        withContext(Dispatchers.IO) { read().map(::fromJson) }
    }

    override suspend fun save(profile: CaptionProfile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val profiles = read().map(::fromJson).filterNot { it.id == profile.id } + profile
            atomicWrite(JSONArray(profiles.map(::toJson)).toString())
        }
    }

    override suspend fun delete(id: String): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val profiles = read().map(::fromJson)
            val next = profiles.filterNot { it.id == id }
            if (next.size == profiles.size) {
                false
            } else {
                atomicWrite(JSONArray(next.map(::toJson)).toString())
                true
            }
        }
    }

    private fun read(): List<JSONObject> = try {
        if (file.exists()) {
            val a = JSONArray(file.readText())
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }
        } else {
            emptyList()
        }
    } catch (_: Throwable) {
        emptyList()
    }

    private fun atomicWrite(contents: String) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temp).use { stream ->
            stream.write(contents.toByteArray(Charsets.UTF_8))
            stream.fd.sync()
        }
        try {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Throwable) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun toJson(p: CaptionProfile) = JSONObject()
        .put("id", p.id)
        .put("name", p.name)
        .put("source", p.sourceLanguage)
        .put("target", p.targetLanguage)
        .put("size", p.textSizeSp)
        .put("original", p.showOriginal)
        .put("pro", p.proOnly)
        .put("translate", p.translationEnabled)

    private fun fromJson(o: JSONObject) = CaptionProfile(
        id = o.optString("id").ifBlank { newTranscriptId() },
        name = o.optString("name"),
        sourceLanguage = o.optString("source"),
        targetLanguage = o.optString("target"),
        textSizeSp = o.optDouble("size", 20.0).toFloat(),
        showOriginal = o.optBoolean("original", true),
        proOnly = o.optBoolean("pro", false),
        translationEnabled = o.optBoolean("translate", true)
    )
}
