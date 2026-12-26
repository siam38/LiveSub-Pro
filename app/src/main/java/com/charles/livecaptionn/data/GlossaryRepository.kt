package com.charles.livecaptionn.data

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

data class GlossaryEntry(
    val id: String = newTranscriptId(),
    val phrase: String,
    val replacement: String,
    val caseSensitive: Boolean = false
)

fun applyGlossary(text: String, entries: List<GlossaryEntry>): String =
    entries.filter { it.phrase.isNotEmpty() }
        .sortedByDescending { it.phrase.length }
        .fold(text) { result, e ->
            // String.replace(..., ignoreCase) treats replacement literally, avoiding
            // Regex.replace crashes when replacement contains '$' or '\'.
            result.replace(e.phrase, e.replacement, ignoreCase = !e.caseSensitive)
        }

interface GlossaryRepository {
    suspend fun list(): List<GlossaryEntry>
    suspend fun save(entry: GlossaryEntry)
    suspend fun delete(id: String): Boolean
}

class FileGlossaryRepository private constructor(private val file: File) : GlossaryRepository {
    constructor(context: Context) : this(File(context.filesDir, "caption_glossary.json"))
    internal constructor(file: File, forTesting: Boolean = true) : this(file)

    private val mutex = Mutex()
    @Volatile private var cached: List<GlossaryEntry>? = null

    override suspend fun list(): List<GlossaryEntry> {
        cached?.let { return it }
        return mutex.withLock {
            cached?.let { return@withLock it }
            withContext(Dispatchers.IO) {
                read().map(::fromJson).also { cached = it }
            }
        }
    }

    override suspend fun save(entry: GlossaryEntry) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = cached ?: read().map(::fromJson)
            val next = current.filterNot { it.id == entry.id } + entry
            atomicWrite(JSONArray(next.map(::toJson)).toString())
            cached = next
        }
    }

    override suspend fun delete(id: String): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val current = cached ?: read().map(::fromJson)
            val next = current.filterNot { it.id == id }
            if (current.size == next.size) {
                false
            } else {
                atomicWrite(JSONArray(next.map(::toJson)).toString())
                cached = next
                true
            }
        }
    }

    private fun read(): List<JSONObject> = try {
        if (file.exists()) {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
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

    private fun toJson(e: GlossaryEntry) = JSONObject()
        .put("id", e.id)
        .put("phrase", e.phrase)
        .put("replacement", e.replacement)
        .put("caseSensitive", e.caseSensitive)

    private fun fromJson(o: JSONObject) = GlossaryEntry(
        id = o.optString("id").ifBlank { newTranscriptId() },
        phrase = o.optString("phrase"),
        replacement = o.optString("replacement"),
        caseSensitive = o.optBoolean("caseSensitive", false)
    )
}
