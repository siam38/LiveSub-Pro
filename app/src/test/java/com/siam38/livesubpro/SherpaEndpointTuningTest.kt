package com.siam38.livesubpro

import com.siam38.livesubpro.speech.SherpaEndpointTuning
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SherpaEndpointTuningTest {

    @Test
    fun defaultPauseSeconds_is085Seconds() {
        assertEquals(0.85f, SherpaEndpointTuning.PAUSE_SECONDS, 0.001f)
        assertEquals(0.85f, SherpaEndpointTuning.pauseSecondsFor("accurate"), 0.001f)
        assertEquals(0.85f, SherpaEndpointTuning.pauseSecondsFor("unknown"), 0.001f)
    }

    @Test
    fun maxSegmentSeconds_capsContinuousSpeechWellBelowSherpaDefault() {
        assertEquals(9.5f, SherpaEndpointTuning.MAX_SEGMENT_SECONDS, 0.001f)
        assertTrue(SherpaEndpointTuning.MAX_SEGMENT_SECONDS < 15.0f)
    }

    @Test
    fun sensitivityPresets_orderFromFastToPatientIncluding1s() {
        val fastPause = SherpaEndpointTuning.pauseSecondsFor("fast")
        val balancedPause = SherpaEndpointTuning.pauseSecondsFor("balanced")
        val accuratePause = SherpaEndpointTuning.pauseSecondsFor("accurate")
        val relaxedPause = SherpaEndpointTuning.pauseSecondsFor("relaxed")
        val patientPause = SherpaEndpointTuning.pauseSecondsFor("patient")
        assertEquals(1.00f, relaxedPause, 0.001f)
        assertEquals(1.25f, patientPause, 0.001f)
        assertTrue(
            fastPause < balancedPause &&
                balancedPause < accuratePause &&
                accuratePause < relaxedPause &&
                relaxedPause < patientPause
        )

        val fastMax = SherpaEndpointTuning.maxSegmentSecondsFor("fast")
        val balancedMax = SherpaEndpointTuning.maxSegmentSecondsFor("balanced")
        val accurateMax = SherpaEndpointTuning.maxSegmentSecondsFor("accurate")
        val relaxedMax = SherpaEndpointTuning.maxSegmentSecondsFor("relaxed")
        val patientMax = SherpaEndpointTuning.maxSegmentSecondsFor("patient")
        assertTrue(
            fastMax < balancedMax &&
                balancedMax < accurateMax &&
                accurateMax < relaxedMax &&
                relaxedMax < patientMax
        )
    }
}
