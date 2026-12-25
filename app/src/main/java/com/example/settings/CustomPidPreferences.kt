package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.obd.CustomPidDefinition
import com.example.obd.CustomPidValidator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.customPidDataStore: DataStore<Preferences> by preferencesDataStore(name = "custom_pids_prefs")

data class CustomPidConfig(
    val experimentalEnabled: Boolean = false,
    val definitions: List<CustomPidDefinition> = emptyList()
)

class CustomPidPreferences(private val context: Context) {

    private val experimentalEnabledKey = booleanPreferencesKey("experimental_mode_enabled")
    private val definitionsJsonKey = stringPreferencesKey("custom_pids_json")

    val config: Flow<CustomPidConfig> = context.customPidDataStore.data.map { prefs ->
        CustomPidConfig(
            experimentalEnabled = prefs[experimentalEnabledKey] ?: false,
            definitions = decodeDefinitions(prefs[definitionsJsonKey])
        )
    }

    suspend fun setExperimentalEnabled(enabled: Boolean) {
        context.customPidDataStore.edit { it[experimentalEnabledKey] = enabled }
    }

    suspend fun saveDefinition(def: CustomPidDefinition) {
        context.customPidDataStore.edit { prefs ->
            val list = decodeDefinitions(prefs[definitionsJsonKey]).toMutableList()
            val idx = list.indexOfFirst { it.id == def.id }
            if (idx >= 0) {
                list[idx] = def
            } else {
                list.add(def)
            }
            prefs[definitionsJsonKey] = encodeDefinitions(list)
        }
    }

    suspend fun deleteDefinition(id: String) {
        context.customPidDataStore.edit { prefs ->
            val next = decodeDefinitions(prefs[definitionsJsonKey]).filterNot { it.id == id }
            prefs[definitionsJsonKey] = encodeDefinitions(next)
        }
    }

    suspend fun toggleDefinition(id: String, enabled: Boolean) {
        context.customPidDataStore.edit { prefs ->
            val next = decodeDefinitions(prefs[definitionsJsonKey]).map {
                if (it.id == id) it.copy(isEnabled = enabled) else it
            }
            prefs[definitionsJsonKey] = encodeDefinitions(next)
        }
    }

    suspend fun loadStandardExamples() {
        context.customPidDataStore.edit { prefs ->
            val current = decodeDefinitions(prefs[definitionsJsonKey]).toMutableList()
            val existingIds = current.map { it.id }.toSet()
            CustomPidValidator.standardExperimentalExamples().forEach { sample ->
                if (sample.id !in existingIds) {
                    current.add(sample)
                }
            }
            prefs[definitionsJsonKey] = encodeDefinitions(current)
        }
    }

    private fun encodeDefinitions(items: List<CustomPidDefinition>): String {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("name", d.name)
                    put("command", d.command)
                    put("unit", d.unit)
                    put("formula", d.formula)
                    put("isEnabled", d.isEnabled)
                    put("isExperimental", d.isExperimental)
                    put("note", d.note ?: JSONObject.NULL)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeDefinitions(raw: String?): List<CustomPidDefinition> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val cmd = obj.optString("command", "")
                    if (CustomPidValidator.validateReadOnlyCommand(cmd) is com.example.obd.CommandValidationResult.Valid) {
                        add(
                            CustomPidDefinition(
                                id = obj.optString("id", "pid_$i"),
                                name = obj.optString("name", "Özel Ölçüm Kodu"),
                                command = cmd.trim().replace(" ", "").uppercase(),
                                unit = obj.optString("unit", ""),
                                formula = obj.optString("formula", "A"),
                                isEnabled = obj.optBoolean("isEnabled", true),
                                isExperimental = obj.optBoolean("isExperimental", true),
                                note = if (obj.isNull("note")) null else obj.optString("note")
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
