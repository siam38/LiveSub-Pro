package com.siam38.livesubpro

import com.siam38.livesubpro.speech.SherpaEndpointTuning
import org.junit.Assert.assertTrue
import org.junit.Test

class SherpaEndpointTuningTest {

    @Test
    fun pauseSeconds_endpointsAtShortPhrasePause() {

        assertTrue(SherpaEndpointTuning.PAUSE_SECONDS <= 0.6f)
        assertTrue(SherpaEndpointTuning.PAUSE_SECONDS > 0.2f)
    }

    @Test
    fun maxSegmentSeconds_capsContinuousSpeechWellBelowSherpaDefault() {
        assertTrue(SherpaEndpointTuning.MAX_SEGMENT_SECONDS <= 8.0f)
        assertTrue(SherpaEndpointTuning.MAX_SEGMENT_SECONDS >= 5.0f)
    }

    @Test
    fun sensitivityPresets_orderFromFastToAccurate() {
        val fastPause = SherpaEndpointTuning.pauseSecondsFor("fast")
        val balancedPause = SherpaEndpointTuning.pauseSecondsFor("balanced")
        val accuratePause = SherpaEndpointTuning.pauseSecondsFor("accurate")
        assertTrue(fastPause < balancedPause && balancedPause < accuratePause)

        val fastMax = SherpaEndpointTuning.maxSegmentSecondsFor("fast")
        val balancedMax = SherpaEndpointTuning.maxSegmentSecondsFor("balanced")
        val accurateMax = SherpaEndpointTuning.maxSegmentSecondsFor("accurate")
        assertTrue(fastMax < balancedMax && balancedMax < accurateMax)
    }
}
