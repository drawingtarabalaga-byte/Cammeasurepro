package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarakpro_prefs",
)

data class UserPreferences(
    val unit: DistanceUnit = DistanceUnit.METER,
    val defaultEyeHeightMeters: Double = 1.60,
)

class MeasurementRepository(
    context: Context,
    private val dao: MeasurementDao = AppDatabase.getInstance(context).measurementDao(),
) {
    private val dataStore = context.applicationContext.appPrefsDataStore

    val measurements: Flow<List<MeasurementRecord>> = dao.observeAll()

    val preferences: Flow<UserPreferences> = dataStore.data.map { prefs ->
        UserPreferences(
            unit = DistanceUnit.fromName(prefs[KEY_UNIT]),
            defaultEyeHeightMeters = (prefs[KEY_EYE_HEIGHT] ?: 1.60).coerceIn(0.6, 2.5),
        )
    }

    suspend fun saveMeasurement(record: MeasurementRecord): Long = dao.insert(record)

    suspend fun deleteMeasurement(id: Long) = dao.deleteById(id)

    suspend fun clearAllMeasurements() = dao.deleteAll()

    suspend fun setUnit(unit: DistanceUnit) {
        dataStore.edit { prefs -> prefs[KEY_UNIT] = unit.name }
    }

    suspend fun setDefaultEyeHeight(heightMeters: Double) {
        val clamped = heightMeters.coerceIn(0.6, 2.5)
        dataStore.edit { prefs -> prefs[KEY_EYE_HEIGHT] = clamped }
    }

    companion object {
        private val KEY_UNIT = stringPreferencesKey("distance_unit")
        private val KEY_EYE_HEIGHT = doublePreferencesKey("default_eye_height_m")
    }
}
