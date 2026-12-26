package com.charles.livecaptionn.translation

import android.util.Log
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * On-device translation powered by Google ML Kit.
 *
 * Ref-counts active [Translator] calls so LRU eviction never closes an
 * in-flight translator mid-inference, caches ready language pairs to skip
 * redundant `downloadModelIfNeeded` Play Services IPC on every line, and
 * maintains a 300-entry exact-match translation LRU cache.
 */
class MlKitTranslationRepository : TranslationRepository {

    private class ManagedTranslator(val delegate: Translator) {
        private val inFlight = AtomicInteger(0)
        private val closeRequested = AtomicBoolean(false)
        private val closed = AtomicBoolean(false)

        fun tryAcquire(): Boolean {
            if (closeRequested.get() || closed.get()) return false
            inFlight.incrementAndGet()
            if (closeRequested.get() || closed.get()) {
                release()
                return false
            }
            return true
        }

        fun release() {
            if (inFlight.decrementAndGet() <= 0 && closeRequested.get()) {
                closeNow()
            }
        }

        fun requestClose() {
            closeRequested.set(true)
            if (inFlight.get() <= 0) {
                closeNow()
            }
        }

        private fun closeNow() {
            if (closed.compareAndSet(false, true)) {
                try { delegate.close() } catch (_: Throwable) {}
            }
        }
    }

    private val translators = object : LinkedHashMap<String, ManagedTranslator>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ManagedTranslator>): Boolean {
            if (size > MAX_ACTIVE_TRANSLATORS) {
                eldest.value.requestClose()
                return true
            }
            return false
        }
    }

    // Pairs verified as downloaded during this process lifetime so we don't pay a
    // Play Services Task IPC hop on every single live subtitle cue.
    private val readyPairs = ConcurrentHashMap.newKeySet<String>()

    // Live partials and repeated phrases hit an exact-match LRU cache.
    private val cache = object : LinkedHashMap<String, String>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: Map.Entry<String, String>) = size > 300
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

        val src = resolveMlKitLang(sourceCode)
        val dst = resolveMlKitLang(targetCode)
        if (src == null || dst == null) {
            Log.w(TAG, "ML Kit does not support pair $sourceCode -> $targetCode; passing text through.")
            return clean
        }
        if (src == dst) return clean

        val pairKey = "$src|$dst"
        val cacheKey = "$pairKey|$clean"
        synchronized(cache) { cache[cacheKey] }?.let { return it }

        return try {
            val managed = acquireTranslator(src, dst)
            try {
                if (pairKey !in readyPairs) {
                    ensureModelDownloaded(managed.delegate)
                    readyPairs.add(pairKey)
                }
                val translated = translateBlocking(managed.delegate, clean).trim()
                if (translated.isNotEmpty()) {
                    synchronized(cache) { cache[cacheKey] = translated }
                }
                translated
            } finally {
                managed.release()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            readyPairs.remove(pairKey)
            Log.w(TAG, "ML Kit translation failed for $sourceCode->$targetCode", t)
            ""
        }
    }

    override suspend fun prewarm(sourceCode: String, targetCode: String) {
        val src = resolveMlKitLang(sourceCode) ?: return
        val dst = resolveMlKitLang(targetCode) ?: return
        if (src == dst) return
        val pairKey = "$src|$dst"
        if (pairKey in readyPairs) return
        try {
            val managed = acquireTranslator(src, dst)
            try {
                ensureModelDownloaded(managed.delegate)
                readyPairs.add(pairKey)
                Log.i(TAG, "ML Kit model ready for $sourceCode -> $targetCode")
            } finally {
                managed.release()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "ML Kit prewarm failed for $sourceCode -> $targetCode", t)
        }
    }

    /**
     * Ensures the source->target model is downloaded, propagating failures
     * (unlike [prewarm], which swallows them for the caption service).
     */
    suspend fun requireModel(sourceCode: String, targetCode: String) {
        val src = resolveMlKitLang(sourceCode) ?: return
        val dst = resolveMlKitLang(targetCode) ?: return
        if (src == dst) return
        val pairKey = "$src|$dst"
        if (pairKey in readyPairs) return
        val managed = acquireTranslator(src, dst)
        try {
            ensureModelDownloaded(managed.delegate)
            readyPairs.add(pairKey)
            Log.i(TAG, "ML Kit model ready for $sourceCode -> $targetCode")
        } finally {
            managed.release()
        }
    }

    @Synchronized
    private fun acquireTranslator(src: String, dst: String): ManagedTranslator {
        val key = "$src|$dst"
        translators[key]?.let { existing ->
            if (existing.tryAcquire()) return existing
            translators.remove(key)
        }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(src)
            .setTargetLanguage(dst)
            .build()
        val created = ManagedTranslator(Translation.getClient(options))
        created.tryAcquire()
        translators[key] = created
        return created
    }

    private suspend fun ensureModelDownloaded(translator: Translator) = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine<Unit> { cont ->
            val conditions = DownloadConditions.Builder().build()
            translator.downloadModelIfNeeded(conditions)
                .addOnSuccessListener { if (cont.isActive) cont.resume(Unit) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
        }
    }

    private suspend fun translateBlocking(translator: Translator, text: String): String =
        suspendCancellableCoroutine { cont ->
            translator.translate(text)
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { e -> if (cont.isActive) cont.resumeWithException(e) }
        }

    override fun close() {
        readyPairs.clear()
        val toClose = synchronized(this) {
            val current = translators.values.toList()
            translators.clear()
            current
        }
        toClose.forEach { it.requestClose() }
    }

    companion object {
        private const val TAG = "MlKitTranslator"
        private const val MAX_ACTIVE_TRANSLATORS = 6

        internal fun resolveMlKitLang(code: String): String? {
            val normalized = when (val primary = code.trim().lowercase().substringBefore('-').substringBefore('_')) {
                "yue" -> "zh"
                "iw" -> "he"
                "in" -> "id"
                else -> primary
            }
            return TranslateLanguage.fromLanguageTag(normalized)
        }
    }
}
