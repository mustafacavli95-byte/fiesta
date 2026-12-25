package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.obd.SavedConnectionSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.connectionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fiesta_connection_prefs"
)

class ConnectionPreferences(private val context: Context) {

    private object Keys {
        val DEVICE_ADDRESS = stringPreferencesKey("device_address")
        val DEVICE_NAME = stringPreferencesKey("device_name")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val LAST_PROTOCOL_CODE = stringPreferencesKey("last_protocol_code")
        val LAST_PROTOCOL_NAME = stringPreferencesKey("last_protocol_name")
    }

    val settings: Flow<SavedConnectionSettings> = context.connectionDataStore.data.map { prefs ->
        SavedConnectionSettings(
            deviceAddress = prefs[Keys.DEVICE_ADDRESS],
            deviceName = prefs[Keys.DEVICE_NAME],
            autoConnect = prefs[Keys.AUTO_CONNECT] ?: true,
            lastProtocolCode = prefs[Keys.LAST_PROTOCOL_CODE],
            lastProtocolName = prefs[Keys.LAST_PROTOCOL_NAME]
        )
    }

    suspend fun saveSelectedDevice(address: String, name: String) {
        context.connectionDataStore.edit { prefs ->
            prefs[Keys.DEVICE_ADDRESS] = address
            prefs[Keys.DEVICE_NAME] = name
        }
    }

    suspend fun setAutoConnect(enabled: Boolean) {
        context.connectionDataStore.edit { it[Keys.AUTO_CONNECT] = enabled }
    }

    suspend fun saveProtocol(code: String, description: String) {
        context.connectionDataStore.edit { prefs ->
            prefs[Keys.LAST_PROTOCOL_CODE] = code
            prefs[Keys.LAST_PROTOCOL_NAME] = description
        }
    }
}
