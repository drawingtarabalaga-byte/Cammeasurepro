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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.sensor.DistanceMath
import com.example.sensor.OrientationSample
import com.example.sensor.OrientationTracker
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
import com.example.ui.theme.ReadoutMediumStyle
import com.example.ui.theme.ReadoutSmallStyle
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraOptionAScreen(
    unit: DistanceUnit,
    defaultEyeHeightMeters: Double,
    onSaveDefaultEyeHeight: (Double) -> Unit,
    onSaveMeasurement: (distanceMeters: Double, note: String, detailSummary: String) -> Unit,
    onSwitchToOptionB: () -> Unit,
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
            icon = Icons.Rounded.CameraAlt,
            title = stringResource(R.string.perm_camera_title),
            description = stringResource(R.string.perm_camera_desc),
            mode = MeasurementMode.OPTION_A,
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

    val orientationTracker = remember(context) { OrientationTracker(context) }
    val orientation by orientationTracker.observeOrientation()
        .collectAsStateWithLifecycle(initialValue = OrientationSample())

    var opticsInfo by remember { mutableStateOf(CameraOpticsInfo()) }
    var torchEnabled by remember { mutableStateOf(false) }
    var eyeHeight by remember(defaultEyeHeightMeters) { mutableDoubleStateOf(defaultEyeHeightMeters) }
    var showHeightSheet by remember { mutableStateOf(false) }

    var lockedDistance by remember { mutableStateOf<Double?>(null) }
    var lockedPitch by remember { mutableStateOf<Double?>(null) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val liveDistance = DistanceMath.calculateClinometerDistance(
        cameraHeightMeters = eyeHeight,
        pitchDownDegrees = orientation.pitchDownDegrees,
    )
    val displayedDistance = lockedDistance ?: liveDistance
    val displayedPitch = lockedPitch ?: orientation.pitchDownDegrees
    val isLocked = lockedDistance != null

    val rangeFeedback = when {
        displayedDistance == null -> stringResource(R.string.option_a_aim_down) to Color(0xFFFFC16B)
        displayedDistance < 10.0 -> stringResource(R.string.option_a_too_close) to AmberBright
        displayedDistance <= 50.0 -> stringResource(R.string.option_a_ideal_range) to EmeraldBright
        else -> stringResource(R.string.option_a_switch_to_b) to AmberBright
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        CameraPreviewHost(
            torchEnabled = torchEnabled,
            zoomRatio = 1f,
            onOpticsReady = { opticsInfo = it },
            modifier = Modifier.fillMaxSize(),
        )

        // Optical Horizon & Clinometer Reticle Canvas
        OptionAReticleOverlay(
            rollDegrees = orientation.rollDegrees,
            pitchDownDegrees = orientation.pitchDownDegrees,
            isLevel = orientation.isLevel,
            isLocked = isLocked,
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
                        modifier = Modifier.testTag("option_a_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                }

                ModePill(
                    mode = MeasurementMode.OPTION_A,
                    showRange = true,
                    forceDark = true,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (opticsInfo.hasTorch) {
                        Surface(
                            shape = CircleShape,
                            color = if (torchEnabled) EmeraldBright else HudGlass,
                            border = BorderStroke(1.dp, HudBorder),
                        ) {
                            IconButton(
                                onClick = { torchEnabled = !torchEnabled },
                                modifier = Modifier.testTag("option_a_torch_button"),
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                    contentDescription = "Lampu senter",
                                    tint = if (torchEnabled) Color(0xFF00201B) else Color.White,
                                )
                            }
                        }
                    }
                }
            }

            // Secondary telemetry strip: Camera height pill + pitch/roll
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { showHeightSheet = true },
                    shape = RoundedCornerShape(999.dp),
                    color = HudGlass,
                    border = BorderStroke(1.dp, HudBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("option_a_height_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Height,
                            contentDescription = null,
                            tint = EmeraldBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Tinggi ${DistanceMath.formatNumber(eyeHeight, 2)} m",
                            style = ReadoutSmallStyle,
                            color = Color.White,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = HudGlass,
                    border = BorderStroke(
                        1.dp,
                        if (orientation.isLevel) EmeraldBright.copy(alpha = 0.7f) else HudBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val arrow = if (displayedPitch >= 0) "↓" else "↑"
                        Text(
                            text = "Sudut ${DistanceMath.formatNumber(abs(displayedPitch), 1)}° $arrow",
                            style = ReadoutSmallStyle,
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (orientation.isLevel) EmeraldBright else AmberBright,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }

            // Instruction hint
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = HudGlass,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = if (!orientation.hasSensor) {
                        "Sensor orientasi tidak tersedia pada perangkat ini."
                    } else {
                        stringResource(R.string.option_a_instruction)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE6F0EC),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        // Bottom HUD Readout & Action Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(HudScrim)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Smart range suggestion chip (1-tap jump to Option B if > 50m)
            AnimatedVisibility(
                visible = displayedDistance != null && displayedDistance > 50.0,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Surface(
                    onClick = onSwitchToOptionB,
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF5A2700),
                    border = BorderStroke(1.dp, AmberBright),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("option_a_switch_b_chip"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            tint = AmberBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.option_a_switch_to_b),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            // Big crisp distance readout
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.Bottom) {
                    val (valText, unitText) = if (displayedDistance != null) {
                        DistanceMath.formatDistanceValueAndUnit(displayedDistance, unit)
                    } else {
                        "--" to unit.symbol
                    }
                    Text(
                        text = valText,
                        style = ReadoutHeroStyle,
                        color = if (isLocked) EmeraldBright else Color.White,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = unitText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color(0xFFB5CBC4),
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }
                Text(
                    text = rangeFeedback.first,
                    style = MaterialTheme.typography.labelMedium,
                    color = rangeFeedback.second,
                )
            }

            // Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLocked) {
                    OutlinedButton(
                        onClick = {
                            lockedDistance = null
                            lockedPitch = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("option_a_unlock_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0x80FFFFFF)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_retry),
                            color = Color.White,
                        )
                    }
                    Button(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(54.dp)
                            .testTag("option_a_save_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBright,
                            contentColor = Color(0xFF00201B),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_save),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            val current = liveDistance ?: return@Button
                            lockedDistance = current
                            lockedPitch = orientation.pitchDownDegrees
                        },
                        enabled = liveDistance != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("option_a_lock_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmeraldBright,
                            contentColor = Color(0xFF00201B),
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.option_a_lock),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showHeightSheet) {
        ModalBottomSheet(
            onDismissRequest = { showHeightSheet = false },
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.option_a_height_label),
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = stringResource(R.string.guide_eye_height_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "${DistanceMath.formatNumber(eyeHeight, 2)} m",
                        style = ReadoutMediumStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Slider(
                    value = eyeHeight.toFloat(),
                    onValueChange = { eyeHeight = it.toDouble() },
                    valueRange = 0.8f..2.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.20, 1.50, 1.60, 1.70).forEach { preset ->
                        Surface(
                            onClick = { eyeHeight = preset },
                            shape = RoundedCornerShape(12.dp),
                            color = if (abs(eyeHeight - preset) < 0.03) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${DistanceMath.formatNumber(preset, 1)} m",
                                    style = ReadoutSmallStyle,
                                    color = if (abs(eyeHeight - preset) < 0.03) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = {
                        onSaveDefaultEyeHeight(eyeHeight)
                        showHeightSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Terapkan & Simpan Default")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showSaveDialog && lockedDistance != null) {
        val dist = lockedDistance ?: return
        val pitch = lockedPitch ?: orientation.pitchDownDegrees
        val summary = "Sudut ${DistanceMath.formatNumber(abs(pitch), 1)}° · Tinggi ${
            DistanceMath.formatNumber(eyeHeight, 2)
        } m"
        SaveMeasurementDialog(
            mode = MeasurementMode.OPTION_A,
            distanceMeters = dist,
            unit = unit,
            detailSummary = summary,
            onDismiss = { showSaveDialog = false },
            onConfirm = { note ->
                onSaveMeasurement(dist, note, summary)
                showSaveDialog = false
                lockedDistance = null
                lockedPitch = null
            },
        )
    }
}

@Composable
private fun OptionAReticleOverlay(
    rollDegrees: Double,
    pitchDownDegrees: Double,
    isLevel: Boolean,
    isLocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val activeColor = when {
        isLocked -> EmeraldBright
        isLevel -> EmeraldBright
        else -> AmberBright
    }

    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val ringRadius = minOf(size.width, size.height) * 0.16f

        // Rotating horizon level guide lines
        rotate(degrees = -rollDegrees.toFloat().coerceIn(-35f, 35f), pivot = Offset(cx, cy)) {
            drawLine(
                color = activeColor.copy(alpha = 0.6f),
                start = Offset(cx - ringRadius * 1.9f, cy),
                end = Offset(cx - ringRadius * 0.55f, cy),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = activeColor.copy(alpha = 0.6f),
                start = Offset(cx + ringRadius * 0.55f, cy),
                end = Offset(cx + ringRadius * 1.9f, cy),
                strokeWidth = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                cap = StrokeCap.Round,
            )
        }

        // Fixed outer optical ring
        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = 2f),
        )

        // Inner reticle crosshair ticks
        val innerGap = 14f
        val tickLen = 30f
        drawLine(
            color = Color.White,
            start = Offset(cx - innerGap - tickLen, cy),
            end = Offset(cx - innerGap, cy),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(cx + innerGap, cy),
            end = Offset(cx + innerGap + tickLen, cy),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(cx, cy - innerGap - tickLen),
            end = Offset(cx, cy - innerGap),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = Color.White,
            start = Offset(cx, cy + innerGap),
            end = Offset(cx, cy + innerGap + tickLen),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )

        // Glowing center target dot
        drawCircle(
            color = activeColor.copy(alpha = 0.3f),
            radius = 16f,
            center = Offset(cx, cy),
        )
        drawCircle(
            color = activeColor,
            radius = 5.5f,
            center = Offset(cx, cy),
        )

        // Small vertical pitch offset ticks
        val tickSpacing = 28f
        for (i in -3..3) {
            if (i == 0) continue
            val y = cy + i * tickSpacing
            val w = if (i % 2 == 0) 20f else 11f
            drawLine(
                color = Color.White.copy(alpha = 0.32f),
                start = Offset(cx - ringRadius - 26f - w, y),
                end = Offset(cx - ringRadius - 26f, y),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = Color.White.copy(alpha = 0.32f),
                start = Offset(cx + ringRadius + 26f, y),
                end = Offset(cx + ringRadius + 26f + w, y),
                strokeWidth = 1.8f,
                cap = StrokeCap.Round,
            )
        }

        // Subtle arc indicating live downward tilt angle
        val normalizedTilt = (pitchDownDegrees.toFloat() / 45f).coerceIn(0f, 1f)
        if (normalizedTilt > 0.01f) {
            drawCircle(
                color = activeColor.copy(alpha = 0.85f),
                radius = 4f,
                center = Offset(
                    cx - ringRadius - 32f,
                    cy + normalizedTilt * tickSpacing * 3f,
                ),
            )
        }
    }
}
