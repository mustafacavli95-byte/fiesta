package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dashboardDataStore: DataStore<Preferences> by preferencesDataStore(name = "dashboard_prefs")

class DashboardRepository(private val context: Context) {

    private val activePageKey = stringPreferencesKey("active_page")
    private val coolantMaxKey = intPreferencesKey("alert_coolant_max")
    private val voltageMinKey = floatPreferencesKey("alert_voltage_min")
    private val rpmMaxKey = intPreferencesKey("alert_rpm_max")
    private val visualAlertsKey = booleanPreferencesKey("alert_visual_enabled")
    private val soundAlertsKey = booleanPreferencesKey("alert_sound_enabled")

    private fun slotKey(page: DashboardPage, isLandscape: Boolean) =
        stringPreferencesKey("slots_${page.key}_${if (isLandscape) "land" else "port"}")

    val config: Flow<DashboardConfig> = context.dashboardDataStore.data.map { prefs ->
        val activePage = DashboardPage.fromKey(prefs[activePageKey])
        val portrait = DashboardPage.entries.associateWith { page ->
            DashboardConfig.decodeSlots(prefs[slotKey(page, false)], page)
        }
        val landscape = DashboardPage.entries.associateWith { page ->
            DashboardConfig.decodeSlots(prefs[slotKey(page, true)], page)
        }
        val alerts = AlertSettings(
            coolantMaxC = (prefs[coolantMaxKey] ?: 100).coerceIn(85, 115),
            voltageMinV = (prefs[voltageMinKey] ?: 11.8f).coerceIn(10.8f, 12.8f),
            rpmMax = (prefs[rpmMaxKey] ?: 4200).coerceIn(2500, 5200),
            visualAlertsEnabled = prefs[visualAlertsKey] ?: true,
            soundAlertsEnabled = prefs[soundAlertsKey] ?: true
        )
        DashboardConfig(
            activePage = activePage,
            portraitSlots = portrait,
            landscapeSlots = landscape,
            alerts = alerts
        )
    }

    suspend fun setActivePage(page: DashboardPage) {
        context.dashboardDataStore.edit { it[activePageKey] = page.key }
    }

    suspend fun saveSlots(page: DashboardPage, isLandscape: Boolean, slots: List<DashboardSlotConfig>) {
        context.dashboardDataStore.edit {
            it[slotKey(page, isLandscape)] = DashboardConfig.encodeSlots(slots)
        }
    }

    suspend fun resetPage(page: DashboardPage, isLandscape: Boolean) {
        context.dashboardDataStore.edit {
            it.remove(slotKey(page, isLandscape))
        }
    }

    suspend fun updateAlerts(alerts: AlertSettings) {
        context.dashboardDataStore.edit {
            it[coolantMaxKey] = alerts.coolantMaxC.coerceIn(85, 115)
            it[voltageMinKey] = alerts.voltageMinV.coerceIn(10.8f, 12.8f)
            it[rpmMaxKey] = alerts.rpmMax.coerceIn(2500, 5200)
            it[visualAlertsKey] = alerts.visualAlertsEnabled
            it[soundAlertsKey] = alerts.soundAlertsEnabled
        }
    }
}
