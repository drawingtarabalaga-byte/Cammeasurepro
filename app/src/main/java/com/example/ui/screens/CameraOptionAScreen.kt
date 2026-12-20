package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CenterFocusStrong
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.MeasurementMode
import com.example.data.TargetCategory
import com.example.sensor.DistanceMath
import com.example.sensor.OrientationSample
import com.example.sensor.OrientationTracker
import com.example.ui.components.CameraOpticsInfo
import com.example.ui.components.CameraPreviewController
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
    var cameraController by remember { mutableStateOf<CameraPreviewController?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var eyeHeight by remember(defaultEyeHeightMeters) { mutableDoubleStateOf(defaultEyeHeightMeters) }
    var showHeightSheet by remember { mutableStateOf(false) }

    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var targetPoint by remember { mutableStateOf<Offset?>(null) }
    var selectedTarget by remember { mutableStateOf(TargetCategory.WALL) }
    var frozenFrame by remember { mutableStateOf<Bitmap?>(null) }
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

    fun lockTargetAt(tapOffset: Offset?) {
        val current = liveDistance ?: return
        if (tapOffset != null) {
            cameraController?.lockFocusAt(tapOffset.x, tapOffset.y)
            targetPoint = tapOffset
        } else {
            cameraController?.lockFocusCenter()
            targetPoint = if (previewSize.width > 0 && previewSize.height > 0) {
                Offset(previewSize.width / 2f, previewSize.height / 2f)
            } else {
                null
            }
        }
        frozenFrame = cameraController?.captureSnapshot()
        lockedDistance = current
        lockedPitch = orientation.pitchDownDegrees
    }

    fun releaseTarget() {
        frozenFrame = null
        lockedDistance = null
        lockedPitch = null
        targetPoint = null
        cameraController?.cancelFocusLock()
    }

    val rangeFeedback = when {
        displayedDistance == null -> stringResource(R.string.option_a_aim_down) to Color(0xFFFFC16B)
        displayedDistance < 2.0 -> stringResource(R.string.option_a_too_close) to AmberBright
        displayedDistance <= 50.0 -> stringResource(R.string.option_a_ideal_range) to EmeraldBright
        else -> stringResource(R.string.option_a_switch_to_b) to AmberBright
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { previewSize = it }
            .pointerInput(isLocked, liveDistance) {
                detectTapGestures { offset ->
                    if (!isLocked) {
                        if (liveDistance != null) {
                            lockTargetAt(offset)
                        } else {
                            cameraController?.lockFocusAt(offset.x, offset.y)
                            targetPoint = offset
                        }
                    }
                }
            },
    ) {
        CameraPreviewHost(
            torchEnabled = torchEnabled,
            zoomRatio = 1f,
            onOpticsReady = { opticsInfo = it },
            onControllerReady = { cameraController = it },
            modifier = Modifier.fillMaxSize(),
        )

        // Show frozen snapshot when target is locked so the wall/tree stays locked in view
        val snapshot = frozenFrame
        if (isLocked && snapshot != null) {
            Image(
                bitmap = snapshot.asImageBitmap(),
                contentDescription = "Target terkunci",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Optical Horizon & Target Lock Reticle Canvas
        OptionAReticleOverlay(
            rollDegrees = orientation.rollDegrees,
            pitchDownDegrees = orientation.pitchDownDegrees,
            isLevel = orientation.isLevel,
            isLocked = isLocked,
            lockedTargetPoint = targetPoint,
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
                    } else {
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }

            // Secondary telemetry strip: height + pitch/level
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
                    color = if (isLocked) Color(0xD9004F45) else HudGlass,
                    border = BorderStroke(
                        1.dp,
                        if (isLocked || orientation.isLevel) EmeraldBright.copy(alpha = 0.8f) else HudBorder,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val arrow = if (displayedPitch >= 0) "↓" else "↑"
                        Text(
                            text = if (isLocked) {
                                "Terkunci · ${selectedTarget.label}"
                            } else {
                                "Sudut ${DistanceMath.formatNumber(abs(displayedPitch), 1)}° $arrow"
                            },
                            style = ReadoutSmallStyle,
                            color = Color.White,
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    if (isLocked || orientation.isLevel) EmeraldBright else AmberBright,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }

            // Target type chips (wall, tree, pole, etc.)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TargetCategory.entries.forEach { category ->
                    val active = selectedTarget == category
                    Surface(
                        onClick = { selectedTarget = category },
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) EmeraldBright else HudGlass,
                        border = BorderStroke(1.dp, if (active) EmeraldBright else HudBorder),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.CenterFocusStrong,
                                    contentDescription = null,
                                    tint = Color(0xFF00201B),
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                            Text(
                                text = category.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) Color(0xFF00201B) else Color.White,
                            )
                        }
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
                    text = when {
                        !orientation.hasSensor -> "Sensor orientasi tidak tersedia pada perangkat ini."
                        isLocked -> "Target ${selectedTarget.label} terkunci. Simpan hasil atau ukur ulang."
                        else -> stringResource(R.string.option_a_instruction)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFE6F0EC),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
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
            AnimatedVisibility(
                visible = displayedDistance != null && displayedDistance > 45.0,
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLocked) {
                    OutlinedButton(
                        onClick = ::releaseTarget,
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
                        onClick = { lockTargetAt(null) },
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
                            text = "${stringResource(R.string.option_a_lock)} (${selectedTarget.label})",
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
        val summary = "Target: ${selectedTarget.label} · Sudut ${
            DistanceMath.formatNumber(abs(pitch), 1)
        }° · Tinggi ${DistanceMath.formatNumber(eyeHeight, 2)} m"
        SaveMeasurementDialog(
            mode = MeasurementMode.OPTION_A,
            distanceMeters = dist,
            unit = unit,
            detailSummary = summary,
            onDismiss = { showSaveDialog = false },
            onConfirm = { note ->
                val finalNote = note.trim().ifEmpty { "Target ${selectedTarget.label}" }
                onSaveMeasurement(dist, finalNote, summary)
                showSaveDialog = false
                releaseTarget()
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
    lockedTargetPoint: Offset?,
    modifier: Modifier = Modifier,
) {
    val activeColor = when {
        isLocked -> EmeraldBright
        isLevel -> EmeraldBright
        else -> AmberBright
    }

    Canvas(modifier = modifier) {
        val cx = lockedTargetPoint?.x ?: (size.width / 2f)
        val cy = lockedTargetPoint?.y ?: (size.height / 2f)
        val ringRadius = minOf(size.width, size.height) * 0.14f

        if (!isLocked) {
            rotate(degrees = -rollDegrees.toFloat().coerceIn(-35f, 35f), pivot = Offset(size.width / 2f, size.height / 2f)) {
                val hcx = size.width / 2f
                val hcy = size.height / 2f
                drawLine(
                    color = activeColor.copy(alpha = 0.55f),
                    start = Offset(hcx - ringRadius * 2.1f, hcy),
                    end = Offset(hcx - ringRadius * 0.8f, hcy),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = activeColor.copy(alpha = 0.55f),
                    start = Offset(hcx + ringRadius * 0.8f, hcy),
                    end = Offset(hcx + ringRadius * 2.1f, hcy),
                    strokeWidth = 2.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
                    cap = StrokeCap.Round,
                )
            }
        }

        // Outer ring
        drawCircle(
            color = if (isLocked) activeColor else Color.White.copy(alpha = 0.5f),
            radius = ringRadius,
            center = Offset(cx, cy),
            style = Stroke(width = if (isLocked) 3.5f else 2f),
        )

        // Target-lock corner brackets around selected object (wall/tree)
        val bSize = ringRadius * 1.18f
        val arm = 26f
        val bracketStroke = if (isLocked) 5f else 3f
        val corners = listOf(
            Offset(cx - bSize, cy - bSize) to Offset(1f, 1f),
            Offset(cx + bSize, cy - bSize) to Offset(-1f, 1f),
            Offset(cx - bSize, cy + bSize) to Offset(1f, -1f),
            Offset(cx + bSize, cy + bSize) to Offset(-1f, -1f),
        )
        corners.forEach { (origin, dir) ->
            drawLine(
                color = activeColor,
                start = origin,
                end = Offset(origin.x + arm * dir.x, origin.y),
                strokeWidth = bracketStroke,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = activeColor,
                start = origin,
                end = Offset(origin.x, origin.y + arm * dir.y),
                strokeWidth = bracketStroke,
                cap = StrokeCap.Round,
            )
        }

        // Inner precision crosshair
        val innerGap = 12f
        val tickLen = 24f
        drawLine(Color.White, Offset(cx - innerGap - tickLen, cy), Offset(cx - innerGap, cy), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx + innerGap, cy), Offset(cx + innerGap + tickLen, cy), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx, cy - innerGap - tickLen), Offset(cx, cy - innerGap), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx, cy + innerGap), Offset(cx, cy + innerGap + tickLen), 3f, StrokeCap.Round)

        drawCircle(activeColor.copy(alpha = 0.35f), radius = 15f, center = Offset(cx, cy))
        drawCircle(activeColor, radius = 5.5f, center = Offset(cx, cy))

        // Downward tilt indicator dot (supports steep close-up angles down to 2m!)
        val normalizedTilt = (pitchDownDegrees.toFloat() / 60f).coerceIn(0f, 1f)
        if (!isLocked && normalizedTilt > 0.01f) {
            drawCircle(
                color = activeColor,
                radius = 4.5f,
                center = Offset(cx - ringRadius - 28f, cy + normalizedTilt * 90f),
            )
        }
    }
}
