package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.MeasurementRecord
import com.example.data.MeasurementRepository
import com.example.data.UserPreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab {
    MEASURE,
    HISTORY,
    GUIDE,
}

sealed interface AppScreen {
    data object MainTabs : AppScreen
    data object CameraOptionA : AppScreen
    data object CameraOptionB : AppScreen
    data object GpsMeasure : AppScreen
}

data class HistoryStats(
    val count: Int = 0,
    val maxDistanceMeters: Double = 0.0,
    val totalDistanceMeters: Double = 0.0,
)

class MeasurementViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MeasurementRepository(application)

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.MainTabs)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _selectedTab = MutableStateFlow(MainTab.MEASURE)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _historyFilter = MutableStateFlow<MeasurementMode?>(null)
    val historyFilter: StateFlow<MeasurementMode?> = _historyFilter.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val events: SharedFlow<String> = _events.asSharedFlow()

    val preferences: StateFlow<UserPreferences> = repository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserPreferences(),
    )

    val allMeasurements: StateFlow<List<MeasurementRecord>> = repository.measurements.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val filteredMeasurements: StateFlow<List<MeasurementRecord>> = combine(
        repository.measurements,
        _historyFilter,
    ) { items, filter ->
        if (filter == null) items else items.filter { it.modeCode == filter.code }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val historyStats: StateFlow<HistoryStats> = repository.measurements.combine(
        _historyFilter,
    ) { items, filter ->
        val scoped = if (filter == null) items else items.filter { it.modeCode == filter.code }
        HistoryStats(
            count = scoped.size,
            maxDistanceMeters = scoped.maxOfOrNull { it.distanceMeters } ?: 0.0,
            totalDistanceMeters = scoped.sumOf { it.distanceMeters },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HistoryStats(),
    )

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        _currentScreen.value = AppScreen.MainTabs
    }

    fun openMode(mode: MeasurementMode) {
        _currentScreen.value = when (mode) {
            MeasurementMode.OPTION_A -> AppScreen.CameraOptionA
            MeasurementMode.OPTION_B -> AppScreen.CameraOptionB
            MeasurementMode.GPS -> AppScreen.GpsMeasure
        }
    }

    fun navigateBackToMain() {
        _currentScreen.value = AppScreen.MainTabs
    }

    fun setHistoryFilter(mode: MeasurementMode?) {
        _historyFilter.value = mode
    }

    fun toggleUnit() {
        val next = if (preferences.value.unit == DistanceUnit.METER) {
            DistanceUnit.FEET
        } else {
            DistanceUnit.METER
        }
        viewModelScope.launch { repository.setUnit(next) }
    }

    fun setUnit(unit: DistanceUnit) {
        viewModelScope.launch { repository.setUnit(unit) }
    }

    fun setDefaultEyeHeight(heightMeters: Double) {
        viewModelScope.launch { repository.setDefaultEyeHeight(heightMeters) }
    }

    fun saveMeasurement(
        mode: MeasurementMode,
        distanceMeters: Double,
        note: String,
        detailSummary: String,
        latitudeA: Double? = null,
        longitudeA: Double? = null,
        latitudeB: Double? = null,
        longitudeB: Double? = null,
        bearingDeg: Double? = null,
        elevationDeltaMeters: Double? = null,
        accuracyMeters: Float? = null,
        openHistoryAfter: Boolean = false,
    ) {
        val cleanNote = note.trim().ifEmpty {
            when (mode) {
                MeasurementMode.OPTION_A -> "Pengukuran Kamera Sudut"
                MeasurementMode.OPTION_B -> "Pengukuran Kamera Stadia"
                MeasurementMode.GPS -> "Pengukuran GPS Titik A-B"
            }
        }
        val record = MeasurementRecord(
            modeCode = mode.code,
            distanceMeters = distanceMeters,
            note = cleanNote,
            detailSummary = detailSummary,
            latitudeA = latitudeA,
            longitudeA = longitudeA,
            latitudeB = latitudeB,
            longitudeB = longitudeB,
            bearingDeg = bearingDeg,
            elevationDeltaMeters = elevationDeltaMeters,
            accuracyMeters = accuracyMeters,
        )
        viewModelScope.launch {
            repository.saveMeasurement(record)
            _events.tryEmit("Pengukuran berhasil disimpan")
            if (openHistoryAfter) {
                _selectedTab.value = MainTab.HISTORY
                _currentScreen.value = AppScreen.MainTabs
            }
        }
    }

    fun deleteMeasurement(id: Long) {
        viewModelScope.launch {
            repository.deleteMeasurement(id)
            _events.tryEmit("Pengukuran dihapus")
        }
    }
}
