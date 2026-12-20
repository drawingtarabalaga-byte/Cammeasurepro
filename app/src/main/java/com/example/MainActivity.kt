package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.MeasurementMode
import com.example.ui.screens.CameraOptionAScreen
import com.example.ui.screens.CameraOptionBScreen
import com.example.ui.screens.GpsMeasureScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.JarakProTheme
import com.example.ui.viewmodel.AppScreen
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MeasurementViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            JarakProTheme {
                JarakProApp()
            }
        }
    }
}

@Composable
private fun JarakProApp(
    viewModel: MeasurementViewModel = viewModel(),
) {
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val allMeasurements by viewModel.allMeasurements.collectAsStateWithLifecycle()
    val filteredMeasurements by viewModel.filteredMeasurements.collectAsStateWithLifecycle()
    val historyStats by viewModel.historyStats.collectAsStateWithLifecycle()
    val historyFilter by viewModel.historyFilter.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Crossfade(
        targetState = currentScreen,
        label = "screen_transition",
    ) { screen ->
        when (screen) {
            AppScreen.MainTabs -> {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == MainTab.MEASURE,
                                onClick = { viewModel.selectTab(MainTab.MEASURE) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == MainTab.MEASURE) {
                                            Icons.Rounded.Radar
                                        } else {
                                            Icons.Outlined.Radar
                                        },
                                        contentDescription = stringResource(R.string.nav_measure),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_measure)) },
                                modifier = Modifier.testTag("nav_measure_tab"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.HISTORY,
                                onClick = { viewModel.selectTab(MainTab.HISTORY) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == MainTab.HISTORY) {
                                            Icons.Rounded.History
                                        } else {
                                            Icons.Outlined.History
                                        },
                                        contentDescription = stringResource(R.string.nav_history),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_history)) },
                                modifier = Modifier.testTag("nav_history_tab"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == MainTab.GUIDE,
                                onClick = { viewModel.selectTab(MainTab.GUIDE) },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == MainTab.GUIDE) {
                                            Icons.Rounded.MenuBook
                                        } else {
                                            Icons.Outlined.MenuBook
                                        },
                                        contentDescription = stringResource(R.string.nav_guide),
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_guide)) },
                                modifier = Modifier.testTag("nav_guide_tab"),
                            )
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        when (selectedTab) {
                            MainTab.MEASURE -> HomeScreen(
                                unit = preferences.unit,
                                lastMeasurement = allMeasurements.firstOrNull(),
                                onToggleUnit = viewModel::toggleUnit,
                                onSelectMode = viewModel::openMode,
                                onOpenHistory = { viewModel.selectTab(MainTab.HISTORY) },
                            )

                            MainTab.HISTORY -> HistoryScreen(
                                measurements = filteredMeasurements,
                                stats = historyStats,
                                activeFilter = historyFilter,
                                unit = preferences.unit,
                                onFilterChange = viewModel::setHistoryFilter,
                                onDeleteMeasurement = viewModel::deleteMeasurement,
                                onStartMeasuring = { viewModel.selectTab(MainTab.MEASURE) },
                            )

                            MainTab.GUIDE -> GuideScreen(
                                preferences = preferences,
                                onUnitSelected = viewModel::setUnit,
                                onEyeHeightChanged = viewModel::setDefaultEyeHeight,
                            )
                        }
                    }
                }
            }

            AppScreen.CameraOptionA -> {
                CameraOptionAScreen(
                    unit = preferences.unit,
                    defaultEyeHeightMeters = preferences.defaultEyeHeightMeters,
                    onSaveDefaultEyeHeight = viewModel::setDefaultEyeHeight,
                    onSaveMeasurement = { dist, note, detail ->
                        viewModel.saveMeasurement(
                            mode = MeasurementMode.OPTION_A,
                            distanceMeters = dist,
                            note = note,
                            detailSummary = detail,
                            openHistoryAfter = true,
                        )
                    },
                    onSwitchToOptionB = { viewModel.openMode(MeasurementMode.OPTION_B) },
                    onBack = viewModel::navigateBackToMain,
                )
            }

            AppScreen.CameraOptionB -> {
                CameraOptionBScreen(
                    unit = preferences.unit,
                    onSaveMeasurement = { dist, note, detail ->
                        viewModel.saveMeasurement(
                            mode = MeasurementMode.OPTION_B,
                            distanceMeters = dist,
                            note = note,
                            detailSummary = detail,
                            openHistoryAfter = true,
                        )
                    },
                    onSwitchToOptionA = { viewModel.openMode(MeasurementMode.OPTION_A) },
                    onSwitchToGps = { viewModel.openMode(MeasurementMode.GPS) },
                    onBack = viewModel::navigateBackToMain,
                )
            }

            AppScreen.GpsMeasure -> {
                GpsMeasureScreen(
                    unit = preferences.unit,
                    onSaveMeasurement = { dist, note, detail, pA, pB, bearing, elevDelta, acc ->
                        viewModel.saveMeasurement(
                            mode = MeasurementMode.GPS,
                            distanceMeters = dist,
                            note = note,
                            detailSummary = detail,
                            latitudeA = pA.latitude,
                            longitudeA = pA.longitude,
                            latitudeB = pB.latitude,
                            longitudeB = pB.longitude,
                            bearingDeg = bearing,
                            elevationDeltaMeters = elevDelta,
                            accuracyMeters = acc,
                            openHistoryAfter = true,
                        )
                    },
                    onSwitchToCameraB = { viewModel.openMode(MeasurementMode.OPTION_B) },
                    onBack = viewModel::navigateBackToMain,
                )
            }
        }
    }
}
