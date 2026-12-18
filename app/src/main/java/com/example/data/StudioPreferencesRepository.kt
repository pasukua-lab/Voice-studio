package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.VoiceBlendPreset
import com.example.model.VoiceBlendSlot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import com.example.tts.ModelManager
import org.json.JSONArray
import org.json.JSONObject

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "voice_studio_preferences"
)

class StudioPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SAVED_PRESETS_JSON = stringPreferencesKey("saved_presets_json")
    }

    val isDarkTheme: Flow<Boolean> = context.studioDataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    // The UI status is derived from actual app-private model assets, never a persisted toggle.
    val isModelDownloaded: Flow<Boolean> = flow {
        emit(ModelManager(context).isModelReady())
    }

    fun modelFilesReady(): Boolean = ModelManager(context).isModelReady()

    fun missingModelAssets(): List<String> = ModelManager(context).missingAssets()

    val savedPresets: Flow<List<VoiceBlendPreset>> = context.studioDataStore.data.map { prefs ->
        decodePresets(prefs[Keys.SAVED_PRESETS_JSON].orEmpty())
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.studioDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }

    suspend fun savePreset(preset: VoiceBlendPreset) {
        context.studioDataStore.edit { prefs ->
            val current = decodePresets(prefs[Keys.SAVED_PRESETS_JSON].orEmpty()).toMutableList()
            current.add(0, preset)
            prefs[Keys.SAVED_PRESETS_JSON] = encodePresets(current)
        }
    }

    suspend fun deletePreset(presetId: String) {
        context.studioDataStore.edit { prefs ->
            val current = decodePresets(prefs[Keys.SAVED_PRESETS_JSON].orEmpty())
                .filterNot { it.id == presetId }
            prefs[Keys.SAVED_PRESETS_JSON] = encodePresets(current)
        }
    }

    private fun encodePresets(presets: List<VoiceBlendPreset>): String {
        val array = JSONArray()
        presets.forEach { preset ->
            val obj = JSONObject().apply {
                put("id", preset.id)
                put("name", preset.name)
                put("createdAtEpochMs", preset.createdAtEpochMs)
                val slotsArray = JSONArray()
                preset.slots.forEach { slot ->
                    slotsArray.put(
                        JSONObject().apply {
                            put("voiceId", slot.voiceId)
                            put("weight", slot.weight.toDouble())
                        }
                    )
                }
                put("slots", slotsArray)
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodePresets(rawJson: String): List<VoiceBlendPreset> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rawJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val slotsArray = obj.getJSONArray("slots")
                    val slots = buildList {
                        for (j in 0 until slotsArray.length()) {
                            val slotObj = slotsArray.getJSONObject(j)
                            add(
                                VoiceBlendSlot(
                                    voiceId = slotObj.getString("voiceId"),
                                    weight = slotObj.getDouble("weight").toFloat(),
                                )
                            )
                        }
                    }
                    if (slots.isNotEmpty()) {
                        add(
                            VoiceBlendPreset(
                                id = obj.getString("id"),
                                name = obj.getString("name"),
                                slots = slots,
                                createdAtEpochMs = obj.optLong("createdAtEpochMs", 0L),
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
