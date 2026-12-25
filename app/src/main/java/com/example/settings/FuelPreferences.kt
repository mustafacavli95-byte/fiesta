package com.example.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fuelDataStore: DataStore<Preferences> by preferencesDataStore(name = "fuel_prefs")

data class FuelSettings(
    val tankCapacityLiters: Double = 45.0,
    val calibrationFactor: Double = 1.0,
    val fuelPriceTlPerLiter: Double = 0.0
)

class FuelPreferences(private val context: Context) {

    private val tankCapacityKey = doublePreferencesKey("tank_capacity_l")
    private val calibrationFactorKey = doublePreferencesKey("calibration_factor")
    private val fuelPriceKey = doublePreferencesKey("fuel_price_tl_per_l")

    val settings: Flow<FuelSettings> = context.fuelDataStore.data.map { prefs ->
        FuelSettings(
            tankCapacityLiters = (prefs[tankCapacityKey] ?: 45.0).coerceIn(25.0, 80.0),
            calibrationFactor = (prefs[calibrationFactorKey] ?: 1.0).coerceIn(0.5, 2.0),
            fuelPriceTlPerLiter = (prefs[fuelPriceKey] ?: 0.0).coerceIn(0.0, 500.0)
        )
    }

    suspend fun setTankCapacity(liters: Double) {
        context.fuelDataStore.edit { it[tankCapacityKey] = liters.coerceIn(25.0, 80.0) }
    }

    suspend fun setCalibrationFactor(factor: Double) {
        context.fuelDataStore.edit { it[calibrationFactorKey] = factor.coerceIn(0.5, 2.0) }
    }

    suspend fun setFuelPrice(priceTlPerLiter: Double) {
        context.fuelDataStore.edit { it[fuelPriceKey] = priceTlPerLiter.coerceIn(0.0, 500.0) }
    }
}
