package com.siam38.livesubpro

import com.siam38.livesubpro.speech.TinyAsrEventParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAsrEventParserTest {

    @Test
    fun parsePushEvents_handlesCommitAndPartialInSameChunk() {
        val json = """
            [
              {"type":"commit","words":[{"text":"Hello,","start":0.4,"end":0.7},{"text":"world.","start":0.7,"end":1.1}]},
              {"type":"partial","open":[{"text":"Next","start":1.2,"end":1.5}],"tail":[{"text":"line","start":1.5,"end":1.8}]}
            ]
        """.trimIndent()

        val events = TinyAsrEventParser.parsePushEvents(json)
        assertEquals(2, events.size)
        assertEquals("Hello, world.", events[0].text)
        assertTrue(events[0].accepted)
        assertEquals("Next line", events[1].text)
        assertFalse(events[1].accepted)
    }

    @Test
    fun parsePushEvents_honorsJoinTrueForChineseAndPunctuation() {
        val json = """
            [
              {"type":"commit","words":[
                {"text":"你","join":true},
                {"text":"好","join":true},
                {"text":"世","join":true},
                {"text":"界","join":true},
                {"text":"。","join":true}
              ]}
            ]
        """.trimIndent()

        val events = TinyAsrEventParser.parsePushEvents(json)
        assertEquals(1, events.size)
        assertEquals("你好世界。", events[0].text)
        assertTrue(events[0].accepted)
    }

    @Test
    fun parsePushEvents_skipsEouEventsAndMalformedJsonSafely() {
        val eouOnly = """[{"type":"eou","at":3.1,"p":0.93}]"""
        assertTrue(TinyAsrEventParser.parsePushEvents(eouOnly).isEmpty())
        assertTrue(TinyAsrEventParser.parsePushEvents("[]").isEmpty())
        assertTrue(TinyAsrEventParser.parsePushEvents(null).isEmpty())
        assertTrue(TinyAsrEventParser.parsePushEvents("{broken json").isEmpty())
    }

    @Test
    fun parseFinishEvents_prefersCommittedAndFallsBackToPartial() {
        val committedJson = """
            [
              {"type":"commit","words":[{"text":"Final"},{"text":"sentence."}]},
              {"type":"partial","open":[{"text":"ignored"}],"tail":[]}
            ]
        """.trimIndent()
        assertEquals(listOf("Final sentence."), TinyAsrEventParser.parseFinishEvents(committedJson))

        val partialOnlyJson = """
            [
              {"type":"partial","open":[{"text":"Cut"},{"text":"off..."}],"tail":[]}
            ]
        """.trimIndent()
        assertEquals(listOf("Cut off..."), TinyAsrEventParser.parseFinishEvents(partialOnlyJson))
    }
}
