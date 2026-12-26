package com.siam38.livesubpro.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class TranscriptHistoryStore private constructor(
    private val file: File,
    private val debounceWriteMs: Long
) {

    constructor(context: Context) : this(
        file = File(context.filesDir, "transcript_history.json"),
        debounceWriteMs = DEFAULT_FLUSH_DEBOUNCE_MS
    )

    internal constructor(file: File, forTesting: Boolean = true) : this(
        file = file,
        debounceWriteMs = if (forTesting) 0L else DEFAULT_FLUSH_DEBOUNCE_MS
    )

    private val mutex = Mutex()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var flushJob: Job? = null
    @Volatile private var dirty = false
    @Volatile private var policy = HistoryPolicy()
    private var cachedEntries: MutableList<TranscriptEntry>? = null

    suspend fun add(entry: TranscriptEntry) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!policy.retainHistory) {
                flushJob?.cancel()
                dirty = false
                cachedEntries = mutableListOf()
                file.delete()
                backup.delete()
                return@withContext
            }
            val list = loadLocked()
            list.add(entry)
            while (list.size > policy.maxEntries) list.removeAt(0)
            if (debounceWriteMs <= 0L) {
                persistLocked(list)
            } else {
                dirty = true
                scheduleFlushLocked()
            }
        }
    }

    suspend fun flush() = mutex.withLock {
        withContext(Dispatchers.IO) {
            flushJob?.cancel()
            flushJob = null
            if (dirty) {
                val list = cachedEntries ?: return@withContext
                persistLocked(list)
                dirty = false
            }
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
            flushJob?.cancel()
            persistLocked(list)
            dirty = false
            true
        }
    }

    suspend fun deleteById(id: String): Boolean = mutex.withLock {
        withContext(Dispatchers.IO) {
            val list = loadLocked()
            val removed = list.removeAll { it.id == id }
            if (!removed) return@withContext false
            flushJob?.cancel()
            persistLocked(list)
            dirty = false
            true
        }
    }

    suspend fun setPolicy(newPolicy: HistoryPolicy) = mutex.withLock {
        policy = newPolicy
        withContext(Dispatchers.IO) {
            flushJob?.cancel()
            if (!newPolicy.retainHistory) {
                cachedEntries = mutableListOf()
                dirty = false
                file.delete()
                backup.delete()
            } else {
                val list = loadLocked()
                while (list.size > newPolicy.maxEntries) list.removeAt(0)
                persistLocked(list)
                dirty = false
            }
        }
    }

    suspend fun export(): TranscriptExport = TranscriptExport(getAll())

    suspend fun clear() = mutex.withLock {
        withContext(Dispatchers.IO) {
            flushJob?.cancel()
            dirty = false
            cachedEntries = mutableListOf()
            file.delete()
            backup.delete()
        }
    }

    private fun scheduleFlushLocked() {
        flushJob?.cancel()
        flushJob = ioScope.launch {
            delay(debounceWriteMs)
            mutex.withLock {
                if (!dirty) return@withLock
                val snapshot = cachedEntries?.toList() ?: return@withLock
                persistLocked(snapshot)
                dirty = false
            }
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

    companion object {
        private const val DEFAULT_FLUSH_DEBOUNCE_MS = 1_500L
    }
}

data class HistoryPolicy(val maxEntries: Int = 500, val retainHistory: Boolean = true) {
    init { require(maxEntries > 0) }
}
