package com.example.model

import java.util.Locale

data class KokoroVoice(
    val id: String,
    val displayName: String,
    val accent: String,
    val gender: String,
    val styleTag: String,
)

data class VoiceBlendSlot(
    val voiceId: String,
    val weight: Float,
)

data class VoiceBlendPreset(
    val id: String,
    val name: String,
    val slots: List<VoiceBlendSlot>,
    val createdAtEpochMs: Long,
)

enum class ModelDownloadStatus {
    NOT_DOWNLOADED,
    DOWNLOADING,
    READY,
}

enum class StudioTab {
    STUDIO,
    VOICES,
    SETTINGS,
}

val KOKORO_VOICES: List<KokoroVoice> = listOf(
    KokoroVoice(
        id = "af_heart",
        displayName = "Heart",
        accent = "American",
        gender = "Female",
        styleTag = "Warm & Expressive",
    ),
    KokoroVoice(
        id = "af_bella",
        displayName = "Bella",
        accent = "American",
        gender = "Female",
        styleTag = "Bright & Clear",
    ),
    KokoroVoice(
        id = "af_sarah",
        displayName = "Sarah",
        accent = "American",
        gender = "Female",
        styleTag = "Calm Narrator",
    ),
    KokoroVoice(
        id = "af_sky",
        displayName = "Sky",
        accent = "American",
        gender = "Female",
        styleTag = "Airy & Crisp",
    ),
    KokoroVoice(
        id = "am_adam",
        displayName = "Adam",
        accent = "American",
        gender = "Male",
        styleTag = "Deep & Steady",
    ),
    KokoroVoice(
        id = "am_michael",
        displayName = "Michael",
        accent = "American",
        gender = "Male",
        styleTag = "Studio Anchor",
    ),
    KokoroVoice(
        id = "bf_emma",
        displayName = "Emma",
        accent = "British",
        gender = "Female",
        styleTag = "Refined & Poised",
    ),
    KokoroVoice(
        id = "bf_isabella",
        displayName = "Isabella",
        accent = "British",
        gender = "Female",
        styleTag = "Soft Editorial",
    ),
    KokoroVoice(
        id = "bm_george",
        displayName = "George",
        accent = "British",
        gender = "Male",
        styleTag = "Classic Documentary",
    ),
)

fun findKokoroVoice(voiceId: String): KokoroVoice =
    KOKORO_VOICES.firstOrNull { it.id == voiceId } ?: KOKORO_VOICES.first()

fun formatWeightMultiplier(weight: Float): String {
    val rounded = kotlin.math.round(weight * 100f) / 100f
    val twoDecimal = String.format(Locale.US, "%.2f", rounded)
    val clean = if (twoDecimal.endsWith("0") && !twoDecimal.endsWith(".00")) {
        twoDecimal.dropLast(1)
    } else if (twoDecimal.endsWith(".00")) {
        twoDecimal.dropLast(1)
    } else {
        twoDecimal
    }
    return "${clean}×"
}

fun formatBlendFormula(slots: List<VoiceBlendSlot>): String {
    if (slots.isEmpty()) return "No voice selected"
    val parts = slots.joinToString(" + ") { slot ->
        val name = findKokoroVoice(slot.voiceId).displayName
        "${formatWeightMultiplier(slot.weight)} $name"
    }
    return "Mix: $parts"
}

fun formatDurationMs(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L) / 1000L).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d", minutes, seconds)
}


/** Speaker IDs in the standard Kokoro English voice pack shipped with sherpa-onnx. */
fun kokoroSpeakerId(voiceId: String): Int? = mapOf(
    "af_heart" to 0,
    "af_bella" to 1,
    "af_sarah" to 5,
    "af_sky" to 7,
    "am_michael" to 15,
    "am_adam" to 23,
    "bf_emma" to 24,
    "bf_isabella" to 25,
    "bm_george" to 26,
)[voiceId]
