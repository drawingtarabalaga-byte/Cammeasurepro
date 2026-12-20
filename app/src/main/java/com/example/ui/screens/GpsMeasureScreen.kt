package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CompassCalibration
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.GpsPoint
import com.example.data.MeasurementMode
import com.example.sensor.DistanceMath
import com.example.sensor.LocationTracker
import com.example.sensor.OrientationSample
import com.example.sensor.OrientationTracker
import com.example.ui.components.ModePill
import com.example.ui.components.PermissionGateScreen
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.components.modeAccentColors
import com.example.ui.components.openAppSettings
import com.example.ui.components.openLocationSettings
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.ReadoutHeroStyle
import com.example.ui.theme.ReadoutMediumStyle
import com.example.ui.theme.ReadoutSmallStyle
import com.example.ui.theme.SkyBright
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun GpsMeasureScreen(
    unit: DistanceUnit,
    onSaveMeasurement: (
        distanceMeters: Double,
        note: String,
        detailSummary: String,
        pointA: GpsPoint,
        pointB: GpsPoint,
        bearingDeg: Double,
        elevationDelta: Double?,
        accuracy: Float?,
    ) -> Unit,
    onSwitchToCameraB: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        permissionRequestedOnce = true
    }

    if (!hasLocationPermission) {
        PermissionGateScreen(
            icon = Icons.Rounded.GpsFixed,
            title = stringResource(R.string.perm_location_title),
            description = stringResource(R.string.perm_location_desc),
            mode = MeasurementMode.GPS,
            isPermanentlyDenied = permissionRequestedOnce && !hasLocationPermission,
            onRequestPermission = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onOpenSettings = { openAppSettings(context) },
            onBack = onBack,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        )
        return
    }

    val locationTracker = remember(context) { LocationTracker(context) }
    val gpsEnabled = remember { locationTracker.isLocationEnabled() }
    val currentFix by locationTracker.observeLocationUpdates()
        .collectAsStateWithLifecycle(initialValue = null)

    val orientationTracker = remember(context) { OrientationTracker(context) }
    val orientation by orientationTracker.observeOrientation()
        .collectAsStateWithLifecycle(initialValue = OrientationSample())

    var pointA by remember { mutableStateOf<GpsPoint?>(null) }
    var pointB by remember { mutableStateOf<GpsPoint?>(null) }
    var showManualDialogFor by remember { mutableStateOf<String?>(null) } // "A" or "B"
    var showSaveDialog by remember { mutableStateOf(false) }

    val activeTarget = pointB ?: currentFix
    val measuredDistance = if (pointA != null && activeTarget != null) {
        DistanceMath.calculateGpsDistanceMeters(pointA!!, activeTarget)
    } else {
        null
    }
    val bearing = if (pointA != null && activeTarget != null) {
        DistanceMath.calculateBearingDegrees(pointA!!, activeTarget)
    } else {
        null
    }
    val elevationDelta = if (pointA?.altitude != null && activeTarget?.altitude != null) {
        activeTarget.altitude!! - pointA!!.altitude!!
    } else {
        null
    }
    val gpsColors = modeAccentColors(MeasurementMode.GPS)

    val accuracyMeters = currentFix?.accuracyMeters
    val signalQuality = when {
        accuracyMeters == null -> "Mencari sinyal…" to MaterialTheme.colorScheme.onSurfaceVariant
        accuracyMeters <= 8f -> "Akurat ±${DistanceMath.formatNumber(accuracyMeters.toDouble(), 1)} m" to Color(0xFF12805C)
        accuracyMeters <= 20f -> "Sedang ±${DistanceMath.formatNumber(accuracyMeters.toDouble(), 0)} m" to Color(0xFFC26A00)
        else -> "Lemah ±${DistanceMath.formatNumber(accuracyMeters.toDouble(), 0)} m" to MaterialTheme.colorScheme.error
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("gps_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                )
            }
            ModePill(mode = MeasurementMode.GPS, showRange = true)
            IconButton(
                onClick = {
                    pointA = null
                    pointB = null
                },
                modifier = Modifier.testTag("gps_reset_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = stringResource(R.string.gps_reset),
                )
            }
        }

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 620.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Disabled GPS banner
                if (!gpsEnabled && currentFix == null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GpsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.gps_disabled_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = stringResource(R.string.gps_disabled_desc),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                }
                                TextButton(onClick = { openLocationSettings(context) }) {
                                    Text("Aktifkan")
                                }
                            }
                        }
                    }
                }

                // Live Signal Status Strip
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (currentFix == null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = gpsColors.accent,
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(signalQuality.second),
                                    )
                                }
                                Text(
                                    text = signalQuality.first,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = signalQuality.second,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${DistanceMath.cardinalDirectionId(orientation.azimuthDegrees)} ${
                                        orientation.azimuthDegrees.toInt().toString().padStart(3, '0')
                                    }°",
                                    style = ReadoutSmallStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                // Hero Distance Readout & Radar Vector Canvas
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = Color(0xFF0E1B24),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = when {
                                    pointA == null -> "Tandai Titik A untuk mulai mengukur"
                                    pointB == null -> stringResource(R.string.gps_live_distance)
                                    else -> stringResource(R.string.gps_final_distance)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF9AC2E0),
                            )

                            Row(verticalAlignment = Alignment.Bottom) {
                                val (valText, unitText) = if (measuredDistance != null) {
                                    DistanceMath.formatDistanceValueAndUnit(measuredDistance, unit)
                                } else {
                                    "--" to unit.symbol
                                }
                                Text(
                                    text = valText,
                                    style = ReadoutHeroStyle,
                                    color = if (pointB != null) SkyBright else Color.White,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = unitText,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color(0xFF9AC2E0),
                                    modifier = Modifier.padding(bottom = 5.dp),
                                )
                            }

                            // Radar Compass Vector Canvas
                            GpsRadarCanvas(
                                pointA = pointA,
                                pointB = pointB,
                                liveFix = currentFix,
                                headingDegrees = orientation.azimuthDegrees,
                                distanceMeters = measuredDistance,
                                bearingDegrees = bearing,
                                modifier = Modifier
                                    .fillMaxWidth(0.84f)
                                    .aspectRatio(1f),
                            )

                            // Compact telemetry badges under radar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                RadarStatChip(
                                    icon = Icons.Rounded.CompassCalibration,
                                    label = "Arah",
                                    value = if (bearing != null) {
                                        "${bearing.toInt()}° ${DistanceMath.cardinalDirectionId(bearing)}"
                                    } else {
                                        "--"
                                    },
                                )
                                RadarStatChip(
                                    icon = Icons.Rounded.Terrain,
                                    label = "Beda Tinggi",
                                    value = if (elevationDelta != null) {
                                        DistanceMath.formatSignedDelta(elevationDelta)
                                    } else {
                                        "--"
                                    },
                                )
                            }
                        }
                    }
                }

                // Helpful recommendation if distance is under 100m
                if (measuredDistance != null && measuredDistance in 10.0..99.9 && pointB != null) {
                    item {
                        Surface(
                            onClick = onSwitchToCameraB,
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("gps_switch_camera_chip"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.gps_switch_camera),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }

                // Point A Card
                item {
                    GpsPointCard(
                        title = stringResource(R.string.gps_point_a),
                        point = pointA,
                        accentColor = Color(0xFF006B5E),
                        actionLabel = if (pointA == null) stringResource(R.string.gps_mark_a) else "Perbarui A",
                        canMarkFromGps = currentFix != null,
                        onMarkGps = { currentFix?.let { pointA = it } },
                        onManualInput = { showManualDialogFor = "A" },
                        markTestTag = "gps_mark_a_button",
                        manualTestTag = "gps_manual_a_button",
                    )
                }

                // Point B Card
                item {
                    GpsPointCard(
                        title = stringResource(R.string.gps_point_b),
                        point = pointB,
                        accentColor = Color(0xFFC85500),
                        actionLabel = if (pointB == null) stringResource(R.string.gps_mark_b) else "Perbarui B",
                        canMarkFromGps = currentFix != null,
                        onMarkGps = { currentFix?.let { pointB = it } },
                        onManualInput = { showManualDialogFor = "B" },
                        markTestTag = "gps_mark_b_button",
                        manualTestTag = "gps_manual_b_button",
                    )
                }

                // Save Button
                item {
                    androidx.compose.animation.AnimatedVisibility(visible = pointA != null && pointB != null) {
                        Button(
                            onClick = { showSaveDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("gps_save_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = gpsColors.accent),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.gps_save_result),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    if (showManualDialogFor != null) {
        val targetLabel = showManualDialogFor!!
        val existing = if (targetLabel == "A") pointA else pointB
        ManualCoordinateDialog(
            pointName = if (targetLabel == "A") stringResource(R.string.gps_point_a) else stringResource(R.string.gps_point_b),
            initialLat = existing?.latitude ?: currentFix?.latitude,
            initialLon = existing?.longitude ?: currentFix?.longitude,
            onDismiss = { showManualDialogFor = null },
            onConfirm = { newPoint ->
                if (targetLabel == "A") pointA = newPoint else pointB = newPoint
                showManualDialogFor = null
            },
        )
    }

    if (showSaveDialog && pointA != null && pointB != null && measuredDistance != null) {
        val pA = pointA!!
        val pB = pointB!!
        val az = bearing ?: DistanceMath.calculateBearingDegrees(pA, pB)
        val acc = listOfNotNull(pA.accuracyMeters, pB.accuracyMeters).maxOrNull()
        val summary = buildString {
            append("Arah ${az.toInt()}° ${DistanceMath.cardinalDirectionId(az)}")
            if (acc != null) append(" · Akurasi ±${DistanceMath.formatNumber(acc.toDouble(), 0)} m")
            if (elevationDelta != null) append(" · Δh ${DistanceMath.formatSignedDelta(elevationDelta)}")
        }
        SaveMeasurementDialog(
            mode = MeasurementMode.GPS,
            distanceMeters = measuredDistance,
            unit = unit,
            detailSummary = summary,
            onDismiss = { showSaveDialog = false },
            onConfirm = { note ->
                onSaveMeasurement(
                    measuredDistance,
                    note,
                    summary,
                    pA,
                    pB,
                    az,
                    elevationDelta,
                    acc,
                )
                showSaveDialog = false
            },
        )
    }
}

@Composable
private fun RadarStatChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = SkyBright,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9AC2E0),
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = ReadoutMediumStyle,
            color = Color.White,
        )
    }
}

@Composable
private fun GpsPointCard(
    title: String,
    point: GpsPoint?,
    accentColor: Color,
    actionLabel: String,
    canMarkFromGps: Boolean,
    onMarkGps: () -> Unit,
    onManualInput: () -> Unit,
    markTestTag: String,
    manualTestTag: String,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (point != null) {
                            Text(
                                text = "${DistanceMath.formatCoordinate(point.latitude)}, ${
                                    DistanceMath.formatCoordinate(point.longitude)
                                }",
                                style = ReadoutSmallStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = "Belum ditandai",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (point?.accuracyMeters != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = "±${DistanceMath.formatNumber(point.accuracyMeters.toDouble(), 0)}m",
                            style = ReadoutSmallStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onMarkGps,
                    enabled = canMarkFromGps,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag(markTestTag),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onManualInput,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(manualTestTag),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditLocationAlt,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(text = "Manual", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun GpsRadarCanvas(
    pointA: GpsPoint?,
    pointB: GpsPoint?,
    liveFix: GpsPoint?,
    headingDegrees: Double,
    distanceMeters: Double?,
    bearingDegrees: Double?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = (minOf(size.width, size.height) / 2f) - 16f

            // Subtle radar radial wash
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A3A4F), Color(0xFF0A161F)),
                    center = Offset(cx, cy),
                    radius = maxR,
                ),
                radius = maxR,
                center = Offset(cx, cy),
            )

            // Concentric range rings
            listOf(0.33f, 0.66f, 1f).forEach { factor ->
                drawCircle(
                    color = Color(0x3372C1FF),
                    radius = maxR * factor,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5f),
                )
            }

            // Crosshair axes
            drawLine(
                color = Color(0x2872C1FF),
                start = Offset(cx - maxR, cy),
                end = Offset(cx + maxR, cy),
                strokeWidth = 1.2f,
            )
            drawLine(
                color = Color(0x2872C1FF),
                start = Offset(cx, cy - maxR),
                end = Offset(cx, cy + maxR),
                strokeWidth = 1.2f,
            )

            // Rotating North marker tick
            rotate(degrees = -headingDegrees.toFloat(), pivot = Offset(cx, cy)) {
                drawCircle(
                    color = Color(0xFFFF6B57),
                    radius = 6f,
                    center = Offset(cx, cy - maxR + 10f),
                )
                drawLine(
                    color = Color(0xFFFF6B57).copy(alpha = 0.6f),
                    start = Offset(cx, cy - maxR),
                    end = Offset(cx, cy - maxR + 20f),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }

            // Vector from Point A (center) to Point B/Live Fix (relative bearing)
            val target = pointB ?: liveFix
            if (pointA != null && target != null && bearingDegrees != null && distanceMeters != null) {
                val relativeBearingRad = Math.toRadians(bearingDegrees - headingDegrees)
                val normalizedRadius = (distanceMeters / maxOf(distanceMeters * 1.35, 100.0))
                    .toFloat()
                    .coerceIn(0.18f, 0.80f)
                val targetX = cx + (sin(relativeBearingRad) * maxR * normalizedRadius).toFloat()
                val targetY = cy - (cos(relativeBearingRad) * maxR * normalizedRadius).toFloat()

                // Dashed connecting vector line
                drawLine(
                    color = SkyBright,
                    start = Offset(cx, cy),
                    end = Offset(targetX, targetY),
                    strokeWidth = 4f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    cap = StrokeCap.Round,
                )

                // Point A pin at center
                drawCircle(color = EmeraldBright.copy(alpha = 0.25f), radius = 16f, center = Offset(cx, cy))
                drawCircle(color = EmeraldBright, radius = 8f, center = Offset(cx, cy))

                // Point B / Live pin
                val bColor = if (pointB != null) AmberBright else SkyBright
                drawCircle(color = bColor.copy(alpha = 0.28f), radius = 18f, center = Offset(targetX, targetY))
                drawCircle(color = bColor, radius = 8.5f, center = Offset(targetX, targetY))
            } else if (liveFix != null) {
                // Pulsing live position dot at center
                drawCircle(color = SkyBright.copy(alpha = 0.22f), radius = 22f, center = Offset(cx, cy))
                drawCircle(color = SkyBright, radius = 8f, center = Offset(cx, cy))
            }
        }

        if (pointA == null) {
            Text(
                text = "U",
                style = ReadoutSmallStyle,
                color = Color(0xFFFF8875),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 18.dp),
            )
        }
    }
}

@Composable
private fun ManualCoordinateDialog(
    pointName: String,
    initialLat: Double?,
    initialLon: Double?,
    onDismiss: () -> Unit,
    onConfirm: (GpsPoint) -> Unit,
) {
    var latText by remember {
        mutableStateOf(initialLat?.let { DistanceMath.formatCoordinate(it) }.orEmpty())
    }
    var lonText by remember {
        mutableStateOf(initialLon?.let { DistanceMath.formatCoordinate(it) }.orEmpty())
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Koordinat $pointName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan lintang (latitude) dan bujur (longitude) dalam format desimal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = latText,
                    onValueChange = {
                        latText = it
                        errorMessage = null
                    },
                    label = { Text("Latitude (contoh: -6.200000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_lat_input"),
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = {
                        lonText = it
                        errorMessage = null
                    },
                    label = { Text("Longitude (contoh: 106.816666)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_lon_input"),
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = DistanceMath.parseCoordinate(latText)
                    val lon = DistanceMath.parseCoordinate(lonText)
                    if (lat == null || lon == null || !DistanceMath.isValidLatLon(lat, lon)) {
                        errorMessage = "Koordinat tidak valid (Lat -90..90, Lon -180..180)."
                    } else {
                        onConfirm(GpsPoint(latitude = lat, longitude = lon, accuracyMeters = null))
                    }
                },
                modifier = Modifier.testTag("manual_coord_confirm_button"),
            ) {
                Text("Terapkan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
