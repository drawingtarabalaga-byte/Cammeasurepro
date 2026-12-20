package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.ReferenceObject
import com.example.sensor.DistanceMath
import com.example.ui.components.CameraOpticsInfo
import com.example.ui.components.CameraPreviewHost
import com.example.ui.components.ModePill
import com.example.ui.components.PermissionGateScreen
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.components.openAppSettings
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudScrim
import com.example.ui.theme.ReadoutHeroStyle
import com.example.ui.theme.ReadoutSmallStyle
import com.example.ui.theme.SkyBright
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun CameraOptionBScreen(
    unit: DistanceUnit,
    onSaveMeasurement: (distanceMeters: Double, note: String, detailSummary: String) -> Unit,
    onSwitchToOptionA: () -> Unit,
    onSwitchToGps: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    if (!hasCameraPermission) {
        PermissionGateScreen(
            icon = Icons.Rounded.Straighten,
            title = stringResource(R.string.perm_camera_title),
            description = stringResource(R.string.perm_camera_desc),
            mode = MeasurementMode.OPTION_B,
            isPermanentlyDenied = permissionRequestedOnce && !hasCameraPermission,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = { openAppSettings(context) },
            onBack = onBack,
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars),
        )
        return
    }

    var opticsInfo by remember { mutableStateOf(CameraOpticsInfo()) }
    var torchEnabled by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(2.0f) }

    var selectedReference by remember { mutableStateOf(ReferenceObject.presets.first()) }
    var isCustomReference by remember { mutableStateOf(false) }
    var customHeightMeters by remember { mutableStateOf(2.5) }
    var showCustomHeightDialog by remember { mutableStateOf(false) }

    // Normalized vertical caliper line positions within the full preview area
    var topFraction by remember { mutableFloatStateOf(0.36f) }
    var bottomFraction by remember { mutableFloatStateOf(0.56f) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val activeRefHeight = if (isCustomReference) customHeightMeters else selectedReference.heightMeters
    val activeRefLabel = if (isCustomReference) {
        "Kustom (${DistanceMath.formatNumber(customHeightMeters, 1)} m)"
    } else {
        "${selectedReference.label} (${DistanceMath.formatNumber(selectedReference.heightMeters, 1)} m)"
    }

    val bracketSpanPx = ((bottomFraction - topFraction) * previewSize.height).coerceAtLeast(0f)
    val calculatedDistance = DistanceMath.calculateStadiaDistance(
        referenceHeightMeters = activeRefHeight,
        bracketSpanPx = bracketSpanPx,
        previewWidthPx = previewSize.width.toFloat(),
        previewHeightPx = previewSize.height.toFloat(),
        baseVerticalFovDegrees = opticsInfo.portraitVerticalFovDeg,
        baseHorizontalFovDegrees = opticsInfo.portraitHorizontalFovDeg,
        zoomRatio = zoomRatio,
        sensorAspectRatioWidthOverHeight = opticsInfo.portraitAspectRatioWOverH,
    )

    val rangeFeedback = when {
        calculatedDistance == null -> "Sesuaikan garis atas & bawah" to Color(0xFFFFC16B)
        calculatedDistance < 45.0 -> stringResource(R.string.option_b_switch_to_a) to EmeraldBright
        calculatedDistance <= 105.0 -> stringResource(R.string.option_b_ideal_range) to AmberBright
        else -> stringResource(R.string.option_b_switch_to_gps) to SkyBright
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { previewSize = it }
            .pointerInput(opticsInfo.maxZoomRatio) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        zoomRatio = (zoomRatio * zoom).coerceIn(1f, opticsInfo.maxZoomRatio)
                    }
                }
            },
    ) {
        CameraPreviewHost(
            torchEnabled = torchEnabled,
            zoomRatio = zoomRatio,
            onOpticsReady = { info ->
                opticsInfo = info
                zoomRatio = zoomRatio.coerceIn(1f, info.maxZoomRatio)
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Draggable Stadia Caliper Overlay
        StadiaCaliperOverlay(
            topFraction = topFraction,
            bottomFraction = bottomFraction,
            onTopChange = { topFraction = it.coerceIn(0.18f, bottomFraction - 0.03f) },
            onBottomChange = { bottomFraction = it.coerceIn(topFraction + 0.03f, 0.70f) },
            modifier = Modifier.fillMaxSize(),
        )

        // Top HUD Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = HudGlass,
                    border = BorderStroke(1.dp, HudBorder),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("option_b_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                }

                ModePill(
                    mode = MeasurementMode.OPTION_B,
                    showRange = true,
                    forceDark = true,
                )

                if (opticsInfo.hasTorch) {
                    Surface(
                        shape = CircleShape,
                        color = if (torchEnabled) AmberBright else HudGlass,
                        border = BorderStroke(1.dp, HudBorder),
                    ) {
                        IconButton(
                            onClick = { torchEnabled = !torchEnabled },
                            modifier = Modifier.testTag("option_b_torch_button"),
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = "Lampu senter",
                                tint = if (torchEnabled) Color(0xFF3A1600) else Color.White,
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(48.dp))
                }
            }

            // Reference object preset chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ReferenceObject.presets.forEach { preset ->
                    val selected = !isCustomReference && selectedReference.id == preset.id
                    Surface(
                        onClick = {
                            selectedReference = preset
                            isCustomReference = false
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) AmberBright else HudGlass,
                        border = BorderStroke(1.dp, if (selected) AmberBright else HudBorder),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${preset.label} ${DistanceMath.formatNumber(preset.heightMeters, 1)}m",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color(0xFF2E1100) else Color.White,
                            )
                        }
                    }
                }
                Surface(
                    onClick = { showCustomHeightDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isCustomReference) AmberBright else HudGlass,
                    border = BorderStroke(1.dp, if (isCustomReference) AmberBright else HudBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("option_b_custom_ref_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = if (isCustomReference) Color(0xFF2E1100) else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isCustomReference) {
                                "${DistanceMath.formatNumber(customHeightMeters, 1)}m"
                            } else {
                                "Kustom"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCustomReference) Color(0xFF2E1100) else Color.White,
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HudGlass,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = stringResource(R.string.option_b_instruction),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE6F0EC),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // Bottom HUD Deck: Zoom Slider + Readout + Save
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(HudScrim)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Smart range switch chips
            AnimatedVisibility(
                visible = calculatedDistance != null && (calculatedDistance < 45.0 || calculatedDistance > 105.0),
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val goToGps = (calculatedDistance ?: 0.0) > 105.0
                Surface(
                    onClick = if (goToGps) onSwitchToGps else onSwitchToOptionA,
                    shape = RoundedCornerShape(999.dp),
                    color = if (goToGps) Color(0xFF003B6B) else Color(0xFF00473E),
                    border = BorderStroke(1.dp, if (goToGps) SkyBright else EmeraldBright),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("option_b_switch_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = if (goToGps) SkyBright else EmeraldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (goToGps) {
                                stringResource(R.string.option_b_switch_to_gps)
                            } else {
                                stringResource(R.string.option_b_switch_to_a)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            // Zoom control row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ZoomIn,
                    contentDescription = "Zoom",
                    tint = AmberBright,
                    modifier = Modifier.size(20.dp),
                )
                Slider(
                    value = zoomRatio,
                    onValueChange = { zoomRatio = it },
                    valueRange = 1f..opticsInfo.maxZoomRatio.coerceAtLeast(2f),
                    colors = SliderDefaults.colors(
                        thumbColor = AmberBright,
                        activeTrackColor = AmberBright,
                        inactiveTrackColor = Color(0x55FFFFFF),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("option_b_zoom_slider"),
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0x33FFFFFF),
                ) {
                    Text(
                        text = "${DistanceMath.formatNumber(zoomRatio.toDouble(), 1)}×",
                        style = ReadoutSmallStyle,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    )
                }
            }

            // Readout
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    val (valText, unitText) = if (calculatedDistance != null) {
                        DistanceMath.formatDistanceValueAndUnit(calculatedDistance, unit)
                    } else {
                        "--" to unit.symbol
                    }
                    Text(
                        text = valText,
                        style = ReadoutHeroStyle,
                        color = Color.White,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = unitText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFD2C7BE),
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                Text(
                    text = rangeFeedback.first,
                    style = MaterialTheme.typography.labelMedium,
                    color = rangeFeedback.second,
                )
            }

            Button(
                onClick = { showSaveDialog = true },
                enabled = calculatedDistance != null,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("option_b_save_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberBright,
                    contentColor = Color(0xFF2B1000),
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BookmarkAdd,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.option_b_lock),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showCustomHeightDialog) {
        var text by remember { mutableStateOf(DistanceMath.formatNumber(customHeightMeters, 1)) }
        var isInvalid by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCustomHeightDialog = false },
            title = { Text("Tinggi Objek Referensi") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        isInvalid = false
                    },
                    label = { Text("Tinggi dalam meter (contoh: 4.5)") },
                    isError = isInvalid,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = DistanceMath.parseCoordinate(text)
                        if (parsed != null && parsed in 0.2..150.0) {
                            customHeightMeters = parsed
                            isCustomReference = true
                            showCustomHeightDialog = false
                        } else {
                            isInvalid = true
                        }
                    },
                ) {
                    Text("Gunakan")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomHeightDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showSaveDialog && calculatedDistance != null) {
        val summary = "Ref: $activeRefLabel · Zoom ${DistanceMath.formatNumber(zoomRatio.toDouble(), 1)}×"
        SaveMeasurementDialog(
            mode = MeasurementMode.OPTION_B,
            distanceMeters = calculatedDistance,
            unit = unit,
            detailSummary = summary,
            onDismiss = { showSaveDialog = false },
            onConfirm = { note ->
                onSaveMeasurement(calculatedDistance, note, summary)
                showSaveDialog = false
            },
        )
    }
}

@Composable
private fun StadiaCaliperOverlay(
    topFraction: Float,
    bottomFraction: Float,
    onTopChange: (Float) -> Unit,
    onBottomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val heightPx = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
        val topY = topFraction * heightPx
        val bottomY = bottomFraction * heightPx

        // Crisp vertical & horizontal caliper lines
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val lineStart = size.width * 0.10f
            val lineEnd = size.width * 0.90f

            // Subtle tinted band between top & bottom brackets
            drawRect(
                color = AmberBright.copy(alpha = 0.09f),
                topLeft = Offset(lineStart, topY),
                size = androidx.compose.ui.geometry.Size(lineEnd - lineStart, (bottomY - topY).coerceAtLeast(0f)),
            )

            // Vertical center guide line
            drawLine(
                color = AmberBright.copy(alpha = 0.65f),
                start = Offset(cx, topY),
                end = Offset(cx, bottomY),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )

            // Top bracket horizontal line + corner ticks
            drawLine(
                color = AmberBright,
                start = Offset(lineStart, topY),
                end = Offset(lineEnd, topY),
                strokeWidth = 4f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = AmberBright,
                start = Offset(lineStart, topY),
                end = Offset(lineStart, topY + 20f),
                strokeWidth = 4f,
            )
            drawLine(
                color = AmberBright,
                start = Offset(lineEnd, topY),
                end = Offset(lineEnd, topY + 20f),
                strokeWidth = 4f,
            )

            // Bottom bracket horizontal line + corner ticks
            drawLine(
                color = AmberBright,
                start = Offset(lineStart, bottomY),
                end = Offset(lineEnd, bottomY),
                strokeWidth = 4f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = AmberBright,
                start = Offset(lineStart, bottomY),
                end = Offset(lineStart, bottomY - 20f),
                strokeWidth = 4f,
            )
            drawLine(
                color = AmberBright,
                start = Offset(lineEnd, bottomY),
                end = Offset(lineEnd, bottomY - 20f),
                strokeWidth = 4f,
            )
        }

        // Draggable Top Handle (>=48dp touch target)
        CaliperHandleChip(
            label = stringResource(R.string.option_b_top_handle),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 14.dp)
                .offset { IntOffset(0, (topY - with(density) { 24.dp.toPx() }).roundToInt()) }
                .pointerInput(heightPx) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onTopChange(topFraction + dragAmount / heightPx)
                    }
                },
        )

        // Draggable Bottom Handle (>=48dp touch target)
        CaliperHandleChip(
            label = stringResource(R.string.option_b_bottom_handle),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 14.dp)
                .offset { IntOffset(0, (bottomY - with(density) { 24.dp.toPx() }).roundToInt()) }
                .pointerInput(heightPx) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        onBottomChange(bottomFraction + dragAmount / heightPx)
                    }
                },
        )
    }
}

@Composable
private fun CaliperHandleChip(
    label: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = AmberBright,
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DragHandle,
                    contentDescription = label,
                    tint = Color(0xFF2B1000),
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2B1000),
                )
            }
        }
    }
}
