package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.StudioPreferencesRepository
import com.example.model.KOKORO_VOICES
import com.example.model.ModelDownloadStatus
import com.example.model.StudioTab
import com.example.model.VoiceBlendPreset
import com.example.model.VoiceBlendSlot
import com.example.model.findKokoroVoice
import com.example.model.formatBlendFormula
import com.example.tts.MockTtsEngine
import com.example.tts.ModelManager
import com.example.tts.SherpaKokoroTtsEngine
import com.example.tts.PlaybackStatus
import com.example.tts.TtsEngine
import com.example.tts.TtsEngineState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class MainUiState(
    val activeTab: StudioTab = StudioTab.STUDIO,
    val scriptText: String = DEFAULT_SCRIPT,
    val maxCharacters: Int = MAX_SCRIPT_CHARACTERS,
    val isBlendingEnabled: Boolean = false,
    val isBlendingExpanded: Boolean = true,
    val singleVoiceId: String = "af_heart",
    val blendSlots: List<VoiceBlendSlot> = listOf(
        VoiceBlendSlot("af_heart", 0.50f),
        VoiceBlendSlot("af_sarah", 0.30f),
        VoiceBlendSlot("bf_emma", 0.20f),
    ),
    val speed: Float = 1.0f,
    val engineState: TtsEngineState = TtsEngineState(),
    val modelStatus: ModelDownloadStatus = ModelDownloadStatus.NOT_DOWNLOADED,
    val modelDownloadProgress: Float = 0f,
    val savedPresets: List<VoiceBlendPreset> = emptyList(),
    val isDarkTheme: Boolean = true,
    val savePresetDialogVisible: Boolean = false,
    val snackbarMessage: String? = null,
) {
    val activeVoiceBadgeText: String
        get() = if (isBlendingEnabled) {
            formatBlendFormula(blendSlots)
        } else {
            val voice = findKokoroVoice(singleVoiceId)
            "Voice: ${voice.displayName} (${voice.id})"
        }

    val activeVoiceWeights: Map<String, Float>
        get() = if (isBlendingEnabled) {
            blendSlots.associate { it.voiceId to it.weight }
        } else {
            mapOf(singleVoiceId to 1.0f)
        }

    val canSaveCurrentMix: Boolean
        get() = isBlendingEnabled && blendSlots.size in 2..3

    companion object {
        const val MAX_SCRIPT_CHARACTERS = 2000
        const val DEFAULT_SCRIPT =
            "Welcome to Voice Studio. Blend neural Kokoro voices completely offline at twenty-four kilohertz."
    }
}

class MainViewModel(
    private val preferencesRepository: StudioPreferencesRepository,
    engineProvider: (kotlinx.coroutines.CoroutineScope) -> TtsEngine = { scope -> MockTtsEngine(scope) },
) : ViewModel() {

    private val ttsEngine: TtsEngine = engineProvider(viewModelScope)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            ttsEngine.state.collect { engineState ->
                _uiState.update { it.copy(engineState = engineState) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.isDarkTheme.collect { dark ->
                _uiState.update { it.copy(isDarkTheme = dark) }
            }
        }
        viewModelScope.launch {
            preferencesRepository.isModelDownloaded.collect { downloaded ->
                _uiState.update { state ->
                    val nextStatus = when {
                        state.modelStatus == ModelDownloadStatus.DOWNLOADING -> ModelDownloadStatus.DOWNLOADING
                        downloaded -> ModelDownloadStatus.READY
                        else -> ModelDownloadStatus.NOT_DOWNLOADED
                    }
                    state.copy(
                        modelStatus = nextStatus,
                        modelDownloadProgress = if (downloaded) 1f else state.modelDownloadProgress,
                    )
                }
            }
        }
        viewModelScope.launch {
            preferencesRepository.savedPresets.collect { presets ->
                _uiState.update { it.copy(savedPresets = presets) }
            }
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun updateScriptText(newText: String) {
        val clipped = newText.take(MainUiState.MAX_SCRIPT_CHARACTERS)
        _uiState.update { it.copy(scriptText = clipped) }
    }

    fun clearScriptText() {
        ttsEngine.stop()
        _uiState.update { it.copy(scriptText = "") }
    }

    fun pasteScriptText(clipboardText: String?) {
        val clean = clipboardText?.trim().orEmpty()
        if (clean.isEmpty()) {
            showSnackbar("Clipboard is empty")
            return
        }
        val clipped = clean.take(MainUiState.MAX_SCRIPT_CHARACTERS)
        _uiState.update { it.copy(scriptText = clipped) }
        showSnackbar("Pasted ${clipped.length} characters")
    }

    fun toggleBlending(enabled: Boolean) {
        _uiState.update { state ->
            state.copy(
                isBlendingEnabled = enabled,
                isBlendingExpanded = if (enabled) true else state.isBlendingExpanded,
            )
        }
    }

    fun toggleBlendingExpanded() {
        _uiState.update { it.copy(isBlendingExpanded = !it.isBlendingExpanded) }
    }

    fun selectSingleVoice(voiceId: String) {
        _uiState.update { it.copy(singleVoiceId = voiceId) }
    }

    fun updateBlendSlotVoice(slotIndex: Int, newVoiceId: String) {
        _uiState.update { state ->
            val current = state.blendSlots.toMutableList()
            if (slotIndex !in current.indices) return@update state
            val existingIndex = current.indexOfFirst { it.voiceId == newVoiceId }
            if (existingIndex != -1 && existingIndex != slotIndex) {
                val displacedId = current[slotIndex].voiceId
                current[existingIndex] = current[existingIndex].copy(voiceId = displacedId)
            }
            current[slotIndex] = current[slotIndex].copy(voiceId = newVoiceId)
            state.copy(blendSlots = current)
        }
    }

    fun updateBlendSlotWeight(slotIndex: Int, targetWeight: Float) {
        _uiState.update { state ->
            val current = state.blendSlots
            if (slotIndex !in current.indices || current.size < 2) return@update state

            val clamped = targetWeight.coerceIn(0f, 1f)
            val remaining = (1f - clamped).coerceAtLeast(0f)
            val otherIndices = current.indices.filter { it != slotIndex }
            val othersSum = otherIndices.sumOf { current[it].weight.toDouble() }.toFloat()

            val updated = current.mapIndexed { idx, slot ->
                when {
                    idx == slotIndex -> slot.copy(weight = clamped)
                    othersSum > 0.0001f -> slot.copy(weight = (slot.weight / othersSum) * remaining)
                    else -> slot.copy(weight = remaining / otherIndices.size)
                }
            }
            state.copy(blendSlots = normalizeExactSum(updated))
        }
    }

    fun addThirdVoice() {
        _uiState.update { state ->
            if (state.blendSlots.size >= 3) return@update state
            val usedIds = state.blendSlots.map { it.voiceId }.toSet()
            val nextVoice = KOKORO_VOICES.firstOrNull { it.id !in usedIds } ?: KOKORO_VOICES.last()
            val scaled = state.blendSlots.map { it.copy(weight = it.weight * 0.80f) }
            val updated = normalizeExactSum(scaled + VoiceBlendSlot(nextVoice.id, 0.20f))
            state.copy(blendSlots = updated)
        }
    }

    fun removeThirdVoice() {
        _uiState.update { state ->
            if (state.blendSlots.size <= 2) return@update state
            val trimmed = state.blendSlots.take(2)
            state.copy(blendSlots = normalizeExactSum(trimmed))
        }
    }

    fun updateSpeed(newSpeed: Float) {
        val stepped = ((newSpeed.coerceIn(0.5f, 2.0f) * 20f).roundToInt()) / 20f
        _uiState.update { it.copy(speed = stepped) }
    }

    fun resetSpeed() {
        _uiState.update { it.copy(speed = 1.0f) }
    }

    fun generateAndPlay() {
        val state = _uiState.value
        if (state.scriptText.isBlank()) {
            showSnackbar("Enter text before synthesizing")
            return
        }
        when (state.engineState.status) {
            PlaybackStatus.PAUSED -> ttsEngine.resume()
            PlaybackStatus.SYNTHESIZING -> Unit
            PlaybackStatus.IDLE, PlaybackStatus.PLAYING -> {
                ttsEngine.synthesize(
                    text = state.scriptText,
                    voiceWeights = state.activeVoiceWeights,
                    speed = state.speed,
                )
            }
        }
    }

    fun pausePlayback() {
        ttsEngine.pause()
    }

    fun stopPlayback() {
        ttsEngine.stop()
    }

    fun exportWav() {
        val state = _uiState.value
        if (state.scriptText.isBlank()) {
            showSnackbar("Enter text before exporting WAV")
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val tag = if (state.isBlendingEnabled) "mix" else findKokoroVoice(state.singleVoiceId).displayName.lowercase(Locale.US)
        val fileName = "kokoro_${tag}_$stamp.wav"
        val result = ttsEngine.exportWav(fileName)
        result.onSuccess { exported ->
            showSnackbar("Exported ${exported.fileName} (${exported.sampleRateHz / 1000} kHz WAV)")
        }.onFailure { err ->
            showSnackbar(err.message ?: "Failed to export WAV")
        }
    }

    fun startModelDownload() {
        val ready = preferencesRepository.modelFilesReady()
        _uiState.update {
            it.copy(
                modelStatus = if (ready) ModelDownloadStatus.READY else ModelDownloadStatus.NOT_DOWNLOADED,
                modelDownloadProgress = if (ready) 1f else 0f,
            )
        }
        showSnackbar(
            if (ready) "Kokoro assets are ready for offline synthesis"
            else "Copy model.onnx (or model.int8.onnx), voices.bin, tokens.txt and espeak-ng-data/ into files/models/kokoro/",
        )
    }

    fun openSavePresetDialog() {
        if (!_uiState.value.canSaveCurrentMix) {
            showSnackbar("Enable Voice Blending with 2–3 voices in Studio first")
            return
        }
        _uiState.update { it.copy(savePresetDialogVisible = true) }
    }

    fun dismissSavePresetDialog() {
        _uiState.update { it.copy(savePresetDialogVisible = false) }
    }

    fun saveCurrentBlendPreset(name: String) {
        val cleanName = name.trim()
        val state = _uiState.value
        if (cleanName.isEmpty() || !state.canSaveCurrentMix) return

        val preset = VoiceBlendPreset(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            slots = normalizeExactSum(state.blendSlots),
            createdAtEpochMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            preferencesRepository.savePreset(preset)
            _uiState.update { it.copy(savePresetDialogVisible = false) }
            showSnackbar("Saved \"$cleanName\" preset")
        }
    }

    fun loadPreset(preset: VoiceBlendPreset) {
        _uiState.update {
            it.copy(
                isBlendingEnabled = true,
                isBlendingExpanded = true,
                blendSlots = normalizeExactSum(preset.slots),
                activeTab = StudioTab.STUDIO,
            )
        }
        showSnackbar("Loaded \"${preset.name}\" into Studio")
    }

    fun deletePreset(presetId: String) {
        viewModelScope.launch {
            preferencesRepository.deletePreset(presetId)
            showSnackbar("Deleted preset")
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDarkTheme(enabled)
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun showSnackbar(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    private fun normalizeExactSum(slots: List<VoiceBlendSlot>): List<VoiceBlendSlot> {
        if (slots.isEmpty()) return slots
        val sum = slots.sumOf { it.weight.toDouble() }.toFloat()
        if (sum <= 0.0001f) {
            val equal = 1f / slots.size
            return slots.map { it.copy(weight = equal) }
        }
        val normalized = slots.map { it.copy(weight = (it.weight / sum).coerceIn(0f, 1f)) }
        val total = normalized.sumOf { it.weight.toDouble() }.toFloat()
        val correction = 1f - total
        return normalized.mapIndexed { idx, slot ->
            if (idx == 0) slot.copy(weight = (slot.weight + correction).coerceIn(0f, 1f))
            else slot
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val appContext = context.applicationContext
                    val preferences = StudioPreferencesRepository(appContext)
                    val modelManager = ModelManager(appContext)
                    return MainViewModel(
                        preferencesRepository = preferences,
                        engineProvider = { scope ->
                            if (modelManager.isModelReady()) {
                                SherpaKokoroTtsEngine(appContext, scope)
                            } else {
                                MockTtsEngine(scope)
                            }
                        },
                    ) as T
                }
            }
    }
}
