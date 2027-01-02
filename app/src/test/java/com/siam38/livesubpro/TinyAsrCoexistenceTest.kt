package com.siam38.livesubpro

import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.StreamingSttSession
import com.siam38.livesubpro.speech.SttFeedResult
import com.siam38.livesubpro.speech.TinyAsrModelStore
import com.siam38.livesubpro.translation.MlKitTranslationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TinyAsrCoexistenceTest {

    @Test
    fun sttBackend_roundTripAndOnDeviceClassification() {
        assertEquals(SttBackend.LOCAL_TINYASR, SttBackend.fromName("LOCAL_TINYASR"))
        assertEquals(SttBackend.LOCAL_SHERPA, SttBackend.fromName("LOCAL_SHERPA"))
        assertTrue(SttBackend.LOCAL_TINYASR.isOnDevice)
        assertTrue(SttBackend.LOCAL_SHERPA.isOnDevice)
        assertFalse(SttBackend.REMOTE_WHISPER.isOnDevice)
        assertFalse(SttBackend.ANDROID_BUILT_IN.isOnDevice)
    }

    @Test
    fun captionSettings_tinyAsrDefaultsPreserveThermalEfficiency() {
        val settings = CaptionSettings()
        assertTrue(settings.tinyAsrLowCpu)
        assertEquals(2, settings.tinyAsrBeamWidth)
    }

    @Test
    fun streamingSttSession_defaultMultiEventAdaptersPreserveSingleEventBackends() {
        val fake = object : StreamingSttSession {
            override fun feed(pcm: ByteArray, length: Int) = SttFeedResult("hello", accepted = false)
            override fun finish() = "final line"
            override fun close() {}
        }
        val events = fake.feedEvents(ShortArray(4), 4)
        assertEquals(1, events.size)
        assertEquals("hello", events.first().text)
        assertEquals(listOf("final line"), fake.finishEvents())
        assertEquals(0f, fake.lastConditionedRms)
    }

    @Test
    fun tinyAsrModelStore_hasTzfMagicValidatesHeaderStrictly() {
        val valid = File.createTempFile("tinyasr_valid", ".tzf")
        val corrupt = File.createTempFile("tinyasr_corrupt", ".tzf")
        try {
            valid.writeBytes(byteArrayOf('T'.code.toByte(), 'Z'.code.toByte(), 'F'.code.toByte(), '8'.code.toByte()))
            corrupt.writeBytes(byteArrayOf(0x1f, 0x8b.toByte(), 0x08, 0x00))
            assertTrue(TinyAsrModelStore.hasTzfMagic(valid))
            assertFalse(TinyAsrModelStore.hasTzfMagic(corrupt))
        } finally {
            valid.delete()
            corrupt.delete()
        }
    }

    @Test
    fun mlKitResolver_handlesTinyAsrRegionalAndScriptSubtags() {
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("zh-Hans"))
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("zh-Hant"))
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("en-US"))
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("ar-EG"))
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("hi-Deva"))
        assertNotNull(MlKitTranslationRepository.resolveMlKitLang("bn"))
    }

    @Test
    fun managedTinyAsrModel_defersNativeFreeUntilActiveSessionCloses() {
        var freeCalls = 0
        val model = com.siam38.livesubpro.speech.ManagedTinyAsrModel(nativePtr = 42L) {
            freeCalls += 1
        }
        assertTrue(model.tryAcquireSession())

        // Teardown requests free while capture session is still closing
        model.requestFree()
        assertEquals("Native model must NOT be freed while a session is still open", 0, freeCalls)
        assertFalse(model.isFreed)
        assertFalse("New sessions must be rejected once free is requested", model.tryAcquireSession())

        // Session finishes and closes -> now native free fires exactly once
        model.releaseSession()
        assertEquals(1, freeCalls)
        assertTrue(model.isFreed)

        // Repeated free calls must be no-ops
        model.requestFree()
        assertEquals(1, freeCalls)
    }
}
