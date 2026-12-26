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

class TranscriptHistoryStore private constructor(private val file: File) {

    constructor(context: Context) : this(File(context.filesDir, "transcript_history.json"))
    internal constructor(file: File, forTesting: Boolean = true) : this(file)

    private val mutex = Mutex()
    @Volatile private var policy = HistoryPolicy()
    private var cachedEntries: MutableList<TranscriptEntry>? = null

    suspend fun add(entry: TranscriptEntry) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!policy.retainHistory) {
                cachedEntries = mutableListOf()
                file.delete()
                backup.delete()
                return@withContext
            }
            val list = loadLocked()
            list.add(entry)
            while (list.size > policy.maxEntries) list.removeAt(0)
            persistLocked(list)
        }
    }

    suspend fun getAll(): List<TranscriptEntry> = mutex.withLock {
        withContext(Dispatchers.IO) {
            loadLocked().asReversed().toList()
        }
    }

    suspend fun delete(timestamp: Long): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val list = loadLocked()
            val removed = list.removeAll { it.timestamp == timestamp }
            if (!removed) return@withContext false
            persistLocked(list)
            true
        }
    }

    suspend fun deleteById(id: String): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val list = loadLocked()
            val removed = list.removeAll { it.id == id }
            if (!removed) return@withContext false
            persistLocked(list)
            true
        }
    }

    suspend fun setPolicy(newPolicy: HistoryPolicy) = mutex.withLock {
        policy = newPolicy
        withContext(Dispatchers.IO) {
            if (!newPolicy.retainHistory) {
                cachedEntries = mutableListOf()
                file.delete()
                backup.delete()
            } else {
                val list = loadLocked()
                while (list.size > newPolicy.maxEntries) list.removeAt(0)
                persistLocked(list)
            }
        }
    }

    suspend fun export(): TranscriptExport = TranscriptExport(getAll())

    suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) {
            cachedEntries = mutableListOf()
            file.delete()
            backup.delete()
        }
    }

    private fun loadLocked(): MutableList<TranscriptEntry> {
        cachedEntries?.let { return it }
        val arr = readArray()
        val parsed = mutableListOf<TranscriptEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parsed.add(
                TranscriptEntry(
                    timestamp = obj.optLong("timestamp", 0L),
                    originalText = obj.optString("originalText", ""),
                    translatedText = obj.optString("translatedText", ""),
                    sourceLanguage = obj.optString("sourceLanguage", ""),
                    targetLanguage = obj.optString("targetLanguage", ""),
                    id = obj.optString("id").ifBlank { legacyId(obj) }
                )
            )
        }
        cachedEntries = parsed
        return parsed
    }

    private fun persistLocked(list: List<TranscriptEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        atomicWrite(arr.toString())
    }

    private fun readArray(): JSONArray {
        return try {
            if (file.exists()) JSONArray(file.readText()) else JSONArray()
        } catch (_: Throwable) {
            try { if (backup.exists()) JSONArray(backup.readText()) else JSONArray() } catch (_: Throwable) { JSONArray() }
        }
    }

    private fun atomicWrite(contents: String) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(temp).use { stream -> stream.write(contents.toByteArray(Charsets.UTF_8)); stream.fd.sync() }
        if (file.exists()) Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING)
        try {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Throwable) {
            Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun legacyId(obj: JSONObject): String = "legacy-${obj.optLong("timestamp", 0L)}-${obj.optString("originalText").hashCode()}"

    private val backup get() = File(file.parentFile, "${file.name}.bak")

    private fun TranscriptEntry.toJson() = JSONObject().apply {
        put("id", id)
        put("timestamp", timestamp)
        put("originalText", originalText)
        put("translatedText", translatedText)
        put("sourceLanguage", sourceLanguage)
        put("targetLanguage", targetLanguage)
    }
}

data class HistoryPolicy(val maxEntries: Int = 500, val retainHistory: Boolean = true) {
    init { require(maxEntries > 0) }
}
