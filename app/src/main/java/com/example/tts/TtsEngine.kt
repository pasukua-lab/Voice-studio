package com.example.tts

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sin

enum class PlaybackStatus {
    IDLE,
    SYNTHESIZING,
    PLAYING,
    PAUSED,
}

data class TtsEngineState(
    val status: PlaybackStatus = PlaybackStatus.IDLE,
    val synthesisProgress: Float = 0f,
    val elapsedMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val waveformAmplitudes: List<Float> = defaultIdleWaveform(),
    val sampleRateHz: Int = 24_000,
)

data class ExportResult(
    val fileName: String,
    val durationMs: Long,
    val sampleRateHz: Int,
)

/**
 * Abstraction for offline neural TTS synthesis and playback.
 * Implementations are expected to remain self-contained and off-thread safe.
 */
interface TtsEngine {
    val state: StateFlow<TtsEngineState>

    fun synthesize(text: String, voiceWeights: Map<String, Float>, speed: Float)

    fun stop()

    fun pause()

    fun resume()

    fun exportWav(fileName: String): Result<ExportResult>
}

private fun defaultIdleWaveform(bars: Int = 36): List<Float> =
    List(bars) { index ->
        val normalized = index / (bars - 1).toFloat()
        0.16f + 0.10f * sin(normalized * Math.PI).toFloat()
    }

/**
 * Pure-Kotlin simulation of Kokoro-82M int8 TTS synthesis, playback timing,
 * and waveform telemetry so the Compose UI is 100% interactive without NDK/JNI.
 */
class MockTtsEngine(
    private val scope: CoroutineScope,
) : TtsEngine {

    private val _state = MutableStateFlow(TtsEngineState())
    override val state: StateFlow<TtsEngineState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var lastBaseEnvelope: List<Float> = defaultIdleWaveform()
    private var lastNormalizedWeights: Map<String, Float> = emptyMap()
    private var lastSpeed: Float = 1.0f

    override fun synthesize(text: String, voiceWeights: Map<String, Float>, speed: Float) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        activeJob?.cancel()

        // TODO(sherpa-onnx): Normalize speaker weights and compute blended Kokoro speaker
        //  embedding vector: blendedEmbedding = sum(weight * voicesMap[voiceId]).
        val weightSum = voiceWeights.values.sum().takeIf { it > 0f } ?: 1f
        lastNormalizedWeights = voiceWeights.mapValues { (_, w) -> w / weightSum }
        lastSpeed = speed.coerceIn(0.5f, 2.0f)

        // TODO(sherpa-onnx): Replace duration estimate with actual generated PCM sample count
        //  from OfflineTts.generate(text, sid/embedding, speed) at 24,000 Hz.
        val estimatedBaseMs = ((trimmed.length / 13.5f) * 1000f).roundToLong().coerceIn(1_800L, 45_000L)
        val adjustedDurationMs = (estimatedBaseMs / lastSpeed).roundToLong().coerceAtLeast(1_200L)
        lastBaseEnvelope = generateEnvelope(trimmed, lastNormalizedWeights)

        activeJob = scope.launch {
            _state.update {
                it.copy(
                    status = PlaybackStatus.SYNTHESIZING,
                    synthesisProgress = 0f,
                    elapsedMs = 0L,
                    totalDurationMs = adjustedDurationMs,
                    waveformAmplitudes = defaultIdleWaveform(),
                )
            }

            // TODO(sherpa-onnx): Invoke Kokoro-82M int8 ONNX Runtime inference on Dispatchers.Default
            //  and stream progress callbacks before feeding float32 samples into AudioTrack.
            val synthesisSteps = 14
            for (step in 1..synthesisSteps) {
                if (!isActive) return@launch
                delay(38L)
                val progress = step / synthesisSteps.toFloat()
                _state.update {
                    it.copy(
                        synthesisProgress = progress,
                        waveformAmplitudes = lastBaseEnvelope.mapIndexed { idx, amp ->
                            val reveal = if (idx / lastBaseEnvelope.size.toFloat() <= progress) 1f else 0.25f
                            (amp * reveal).coerceIn(0.10f, 1.0f)
                        },
                    )
                }
            }

            runPlaybackLoop(startElapsedMs = 0L, totalDurationMs = adjustedDurationMs)
        }
    }

    override fun pause() {
        val current = _state.value
        if (current.status != PlaybackStatus.PLAYING) return
        activeJob?.cancel()
        // TODO(sherpa-onnx): Call audioTrack.pause() while retaining PCM cursor position.
        _state.update {
            it.copy(status = PlaybackStatus.PAUSED)
        }
    }

    override fun resume() {
        val current = _state.value
        if (current.status != PlaybackStatus.PAUSED) return
        val remainingFrom = current.elapsedMs
        val total = current.totalDurationMs
        if (remainingFrom >= total) {
            stop()
            return
        }
        activeJob?.cancel()
        activeJob = scope.launch {
            // TODO(sherpa-onnx): Call audioTrack.play() to resume buffered 24 kHz PCM output.
            runPlaybackLoop(startElapsedMs = remainingFrom, totalDurationMs = total)
        }
    }

    override fun stop() {
        activeJob?.cancel()
        // TODO(sherpa-onnx): Stop & flush AudioTrack and cancel any active ONNX Runtime session run.
        _state.update {
            it.copy(
                status = PlaybackStatus.IDLE,
                synthesisProgress = 0f,
                elapsedMs = 0L,
                waveformAmplitudes = defaultIdleWaveform(),
            )
        }
    }

    override fun exportWav(fileName: String): Result<ExportResult> {
        val sanitized = fileName.trim().ifEmpty { "voice_studio_export.wav" }
        val duration = max(_state.value.totalDurationMs, 2_400L)
        // TODO(sherpa-onnx): Encode the synthesized 24,000 Hz FloatArray PCM buffer to 16-bit
        //  little-endian PCM, prepend a 44-byte RIFF/WAVE header, and write to app-private
        //  exports directory or MediaStore Downloads collection.
        return Result.success(
            ExportResult(
                fileName = sanitized,
                durationMs = duration,
                sampleRateHz = _state.value.sampleRateHz,
            )
        )
    }

    private suspend fun CoroutineScope.runPlaybackLoop(
        startElapsedMs: Long,
        totalDurationMs: Long,
    ) {
        _state.update {
            it.copy(
                status = PlaybackStatus.PLAYING,
                synthesisProgress = 1f,
                elapsedMs = startElapsedMs,
                totalDurationMs = totalDurationMs,
            )
        }

        val tickMs = 50L
        var elapsed = startElapsedMs
        var tickCount = 0
        while (isActive && elapsed < totalDurationMs) {
            delay(tickMs)
            elapsed = (elapsed + tickMs).coerceAtMost(totalDurationMs)
            tickCount++
            val animatedBars = lastBaseEnvelope.mapIndexed { idx, base ->
                val pulse = 0.72f + 0.28f * abs(sin((tickCount * 0.35 + idx * 0.55))).toFloat()
                (base * pulse).coerceIn(0.14f, 1.0f)
            }
            _state.update {
                it.copy(
                    elapsedMs = elapsed,
                    waveformAmplitudes = animatedBars,
                )
            }
        }

        if (isActive) {
            _state.update {
                it.copy(
                    status = PlaybackStatus.IDLE,
                    elapsedMs = 0L,
                    waveformAmplitudes = defaultIdleWaveform(),
                )
            }
        }
    }

    private fun generateEnvelope(
        text: String,
        weights: Map<String, Float>,
        bars: Int = 36,
    ): List<Float> {
        val seed = text.hashCode() xor weights.entries.fold(17) { acc, (k, v) ->
            31 * acc + k.hashCode() + (v * 100).toInt()
        }
        return List(bars) { idx ->
            val phase = (idx * 0.42f) + ((seed and 0xFF) / 40f)
            val harmonic = 0.45f + 0.38f * abs(sin(phase)) + 0.14f * abs(sin(phase * 2.1f))
            harmonic.coerceIn(0.18f, 0.98f)
        }
    }
}
