package com.example

import com.example.model.VoiceBlendSlot
import com.example.model.formatBlendFormula
import com.example.model.formatDurationMs
import com.example.tts.MockTtsEngine
import com.example.tts.PlaybackStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VoiceStudioUnitTest {

    @Test
    fun `formatBlendFormula formats weights and voice names cleanly`() {
        val slots = listOf(
            VoiceBlendSlot("af_heart", 0.50f),
            VoiceBlendSlot("af_sarah", 0.30f),
            VoiceBlendSlot("bf_emma", 0.20f),
        )
        assertEquals("Mix: 0.5× Heart + 0.3× Sarah + 0.2× Emma", formatBlendFormula(slots))
    }

    @Test
    fun `formatDurationMs formats minutes and seconds`() {
        assertEquals("00:00", formatDurationMs(0L))
        assertEquals("00:08", formatDurationMs(8_400L))
        assertEquals("01:05", formatDurationMs(65_000L))
    }

    @Test
    fun `MockTtsEngine synthesizes plays pauses stops and exports wav`() = runTest {
        val engineScope = TestScope(testScheduler)
        val engine = MockTtsEngine(engineScope)

        engine.synthesize(
            text = "Testing offline voice studio synthesis.",
            voiceWeights = mapOf("af_heart" to 0.5f, "af_sarah" to 0.5f),
            speed = 1.0f,
        )

        engineScope.advanceTimeBy(100L)
        assertEquals(PlaybackStatus.SYNTHESIZING, engine.state.value.status)

        engineScope.advanceTimeBy(700L)
        assertEquals(PlaybackStatus.PLAYING, engine.state.value.status)

        engine.pause()
        assertEquals(PlaybackStatus.PAUSED, engine.state.value.status)

        val export = engine.exportWav("test_mix.wav")
        assertTrue(export.isSuccess)
        assertEquals("test_mix.wav", export.getOrThrow().fileName)
        assertEquals(24_000, export.getOrThrow().sampleRateHz)

        engine.stop()
        assertEquals(PlaybackStatus.IDLE, engine.state.value.status)
        assertEquals(0L, engine.state.value.elapsedMs)
    }
}
