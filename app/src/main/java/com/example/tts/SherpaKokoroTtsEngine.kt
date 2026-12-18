package com.example.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.model.kokoroSpeakerId
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max

/**
 * Offline sherpa-onnx Kokoro engine. sherpa's GenerationConfig accepts one sid per
 * synthesis call, not a weighted speaker embedding. Multi-voice presets therefore use
 * their dominant positive-weight speaker rather than attempting an unsupported blend.
 */
class SherpaKokoroTtsEngine(context: Context, private val scope: CoroutineScope) : TtsEngine {
    private val app = context.applicationContext
    private val models = ModelManager(app)
    private val _state = MutableStateFlow(TtsEngineState())
    override val state: StateFlow<TtsEngineState> = _state.asStateFlow()

    @Volatile private var tts: OfflineTts? = null
    @Volatile private var track: AudioTrack? = null
    private var job: Job? = null
    @Volatile private var pcm = FloatArray(0)
    @Volatile private var sampleRate = 24_000

    private fun loadTts(): OfflineTts {
        tts?.let { return it }
        synchronized(this) {
            tts?.let { return it }
            val missing = models.missingAssets()
            require(missing.isEmpty()) {
                "Kokoro assets missing in ${models.modelDir.absolutePath}: ${missing.joinToString()}"
            }
            val config = OfflineTtsConfig(
                model = OfflineTtsModelConfig(
                    kokoro = OfflineTtsKokoroModelConfig(
                        model = models.modelFile.absolutePath,
                        voices = models.voicesFile.absolutePath,
                        tokens = models.tokensFile.absolutePath,
                        dataDir = models.espeakDataDir.absolutePath,
                    ),
                    numThreads = 2,
                    debug = false,
                    provider = "cpu",
                ),
            )
            return OfflineTts(config = config).also { tts = it }
        }
    }

    override fun synthesize(text: String, voiceWeights: Map<String, Float>, speed: Float) {
        val input = text.trim()
        if (input.isEmpty()) return
        stop()
        pcm = FloatArray(0)
        job = scope.launch(Dispatchers.Default) {
            try {
                val runtime = loadTts()
                val valid = voiceWeights.filter { (id, weight) -> kokoroSpeakerId(id) != null && weight.isFinite() && weight > 0f }
                require(valid.isNotEmpty()) { "Select a supported Kokoro voice before synthesizing." }
                val dominant = valid.maxWithOrNull(compareBy<Map.Entry<String, Float>> { it.value }.thenBy { it.key })!!.key
                val sid = kokoroSpeakerId(dominant) ?: error("Unknown Kokoro voice ID: $dominant")
                sampleRate = runtime.sampleRate().takeIf { it > 0 } ?: 24_000
                val minBuffer = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(4096)
                val output = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setBufferSizeInBytes(minBuffer * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                track = output
                output.play()
                val captured = ArrayList<Float>()
                var writtenSamples = 0L
                _state.value = TtsEngineState(status = PlaybackStatus.SYNTHESIZING, sampleRateHz = sampleRate)
                val audio = runtime.generateWithConfigAndCallback(
                    text = input,
                    config = GenerationConfig(sid = sid, speed = speed.coerceIn(0.5f, 2f), silenceScale = 0.2f),
                ) { samples ->
                    if (job?.isActive != true) return@generateWithConfigAndCallback 0
                    samples.forEach { captured.add(it) }
                    val shorts = ShortArray(samples.size) { i -> (samples[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort() }
                    var offset = 0
                    while (offset < shorts.size && job?.isActive == true) {
                        val count = output.write(shorts, offset, shorts.size - offset, AudioTrack.WRITE_BLOCKING)
                        if (count < 0) return@generateWithConfigAndCallback 0
                        offset += count
                    }
                    writtenSamples += samples.size
                    val elapsed = writtenSamples * 1000L / sampleRate
                    _state.update { it.copy(status = PlaybackStatus.PLAYING, synthesisProgress = 1f, elapsedMs = elapsed, totalDurationMs = elapsed, waveformAmplitudes = makeWaveform(samples), sampleRateHz = sampleRate) }
                    1
                }
                if (captured.isEmpty() && audio.samples.isNotEmpty()) captured.addAll(audio.samples.toList())
                pcm = captured.toFloatArray()
                val duration = pcm.size * 1000L / sampleRate
                while (job?.isActive == true && output.playbackHeadPosition.toLong() < pcm.size) delay(20)
                if (job?.isActive == true) _state.update { it.copy(status = PlaybackStatus.IDLE, elapsedMs = 0L, totalDurationMs = duration) }
                releaseTrack()
            } catch (error: Throwable) {
                releaseTrack()
                _state.update { it.copy(status = PlaybackStatus.IDLE, synthesisProgress = 0f) }
                Log.e("VoiceStudioTTS", error.message ?: "Kokoro synthesis failed", error)
            }
        }
    }

    override fun pause() {
        if (_state.value.status == PlaybackStatus.PLAYING) {
            runCatching { track?.pause() }
            _state.update { it.copy(status = PlaybackStatus.PAUSED) }
        }
    }

    override fun resume() {
        if (_state.value.status == PlaybackStatus.PAUSED) {
            runCatching { track?.play() }
            _state.update { it.copy(status = PlaybackStatus.PLAYING) }
        }
    }

    override fun stop() {
        job?.cancel()
        runCatching { track?.pause(); track?.flush(); track?.stop() }
        releaseTrack()
        _state.update { it.copy(status = PlaybackStatus.IDLE, synthesisProgress = 0f, elapsedMs = 0L) }
    }

    override fun exportWav(fileName: String): Result<ExportResult> = runCatching {
        val samples = pcm
        require(samples.isNotEmpty()) { "Generate speech before exporting WAV." }
        val name = File(fileName).name.let { if (it.endsWith(".wav", true)) it else "$it.wav" }
        val directory = File(app.filesDir, "exports")
        check(directory.exists() || directory.mkdirs()) { "Cannot create app exports directory." }
        val output = File(directory, name)
        val bytes = samples.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII)); putInt(36 + bytes)
            put("WAVE".toByteArray(Charsets.US_ASCII)); put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16); putShort(1.toShort()); putShort(1.toShort()); putInt(sampleRate)
            putInt(sampleRate * 2); putShort(2.toShort()); putShort(16.toShort())
            put("data".toByteArray(Charsets.US_ASCII)); putInt(bytes)
        }.array()
        output.outputStream().buffered().use { stream ->
            stream.write(header)
            val buffer = ByteBuffer.allocate(bytes).order(ByteOrder.LITTLE_ENDIAN)
            samples.forEach { buffer.putShort((it.coerceIn(-1f, 1f) * 32767f).toInt().toShort()) }
            stream.write(buffer.array())
        }
        ExportResult(output.absolutePath, samples.size * 1000L / sampleRate, sampleRate)
    }

    private fun makeWaveform(samples: FloatArray): List<Float> = List(36) { bar ->
        if (samples.isEmpty()) 0.1f else {
            val from = bar * samples.size / 36
            val until = max(from + 1, (bar + 1) * samples.size / 36).coerceAtMost(samples.size)
            var peak = 0f
            for (i in from until until) peak = max(peak, abs(samples[i]))
            peak.coerceIn(0.08f, 1f)
        }
    }

    private fun releaseTrack() {
        runCatching { track?.release() }
        track = null
    }
}
