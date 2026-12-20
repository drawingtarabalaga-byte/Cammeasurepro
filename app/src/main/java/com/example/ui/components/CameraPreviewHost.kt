package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.concurrent.TimeUnit
import kotlin.math.atan2

data class CameraOpticsInfo(
    /** Portrait vertical field of view in degrees at 1x zoom. */
    val portraitVerticalFovDeg: Double = 64.0,
    /** Portrait horizontal field of view in degrees at 1x zoom. */
    val portraitHorizontalFovDeg: Double = 50.0,
    /** Sensor aspect ratio (width / height) when rotated to portrait. */
    val portraitAspectRatioWOverH: Double? = 0.75,
    val maxZoomRatio: Float = 5.0f,
    val hasTorch: Boolean = false,
)

class CameraPreviewController internal constructor(
    private val previewView: PreviewView,
    private var cameraProvider: () -> Camera?,
) {
    /** Captures the live preview bitmap so users can lock & freeze a target frame. */
    fun captureSnapshot(): Bitmap? = try {
        previewView.bitmap
    } catch (_: Throwable) {
        null
    }

    /** Triggers hardware AF/AE lock on the target coordinate (pixels inside preview). */
    fun lockFocusAt(xPx: Float, yPx: Float) {
        val cam = cameraProvider() ?: return
        try {
            val point = previewView.meteringPointFactory.createPoint(xPx, yPx)
            val action = FocusMeteringAction.Builder(
                point,
                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
            ).setAutoCancelDuration(6, TimeUnit.SECONDS).build()
            cam.cameraControl.startFocusAndMetering(action)
        } catch (_: Throwable) {
        }
    }

    /** Locks autofocus right at the center reticle crosshair. */
    fun lockFocusCenter() {
        val w = previewView.width.toFloat()
        val h = previewView.height.toFloat()
        if (w > 0f && h > 0f) {
            lockFocusAt(w / 2f, h / 2f)
        }
    }

    fun cancelFocusLock() {
        val cam = cameraProvider() ?: return
        try {
            cam.cameraControl.cancelFocusAndMetering()
        } catch (_: Throwable) {
        }
    }
}

@OptIn(ExperimentalCamera2Interop::class)
private fun extractOpticsInfo(context: Context, camera: Camera): CameraOpticsInfo {
    val maxZoom = camera.cameraInfo.zoomState.value?.maxZoomRatio?.coerceIn(1.0f, 10.0f) ?: 5.0f
    val hasTorch = camera.cameraInfo.hasFlashUnit()

    return try {
        val cameraId = Camera2CameraInfo.from(camera.cameraInfo).cameraId
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val chars = manager.getCameraCharacteristics(cameraId)
        val sensorSize = chars.get(CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE)
        val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)

        if (sensorSize != null && focalLengths != null && focalLengths.isNotEmpty() && focalLengths[0] > 0f) {
            val focal = focalLengths[0].toDouble()
            val longDim = maxOf(sensorSize.width, sensorSize.height).toDouble()
            val shortDim = minOf(sensorSize.width, sensorSize.height).toDouble()
            val vFov = Math.toDegrees(2.0 * atan2(longDim / 2.0, focal)).coerceIn(30.0, 95.0)
            val hFov = Math.toDegrees(2.0 * atan2(shortDim / 2.0, focal)).coerceIn(25.0, 85.0)
            CameraOpticsInfo(
                portraitVerticalFovDeg = vFov,
                portraitHorizontalFovDeg = hFov,
                portraitAspectRatioWOverH = shortDim / longDim,
                maxZoomRatio = maxZoom,
                hasTorch = hasTorch,
            )
        } else {
            CameraOpticsInfo(maxZoomRatio = maxZoom, hasTorch = hasTorch)
        }
    } catch (_: Throwable) {
        CameraOpticsInfo(maxZoomRatio = maxZoom, hasTorch = hasTorch)
    }
}

@Composable
fun CameraPreviewHost(
    torchEnabled: Boolean,
    zoomRatio: Float,
    onOpticsReady: (CameraOpticsInfo) -> Unit,
    onControllerReady: (CameraPreviewController) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var camera by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val controller = remember(previewView) {
        CameraPreviewController(previewView = previewView, cameraProvider = { camera })
    }

    LaunchedEffect(controller) {
        onControllerReady(controller)
    }

    LaunchedEffect(camera, torchEnabled) {
        val cam = camera ?: return@LaunchedEffect
        if (cam.cameraInfo.hasFlashUnit()) {
            try {
                cam.cameraControl.enableTorch(torchEnabled)
            } catch (_: Exception) {
            }
        }
    }

    LaunchedEffect(camera, zoomRatio) {
        val cam = camera ?: return@LaunchedEffect
        val zState = cam.cameraInfo.zoomState.value
        val clamped = if (zState != null) {
            zoomRatio.coerceIn(zState.minZoomRatio, zState.maxZoomRatio)
        } else {
            zoomRatio.coerceAtLeast(1f)
        }
        try {
            cam.cameraControl.setZoomRatio(clamped)
        } catch (_: Exception) {
        }
    }

    DisposableEffect(lifecycleOwner, previewView) {
        val future = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        future.addListener(
            {
                try {
                    val provider = future.get()
                    boundProvider = provider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val selector = when {
                        provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }
                    if (selector == null) {
                        cameraError = "Perangkat tidak memiliki kamera yang tersedia."
                        return@addListener
                    }
                    provider.unbindAll()
                    val boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                    camera = boundCamera
                    cameraError = null
                    onOpticsReady(extractOpticsInfo(context, boundCamera))
                } catch (_: Exception) {
                    cameraError = "Kamera tidak dapat diaktifkan saat ini."
                }
            },
            executor,
        )

        onDispose {
            try {
                camera?.cameraControl?.enableTorch(false)
            } catch (_: Exception) {
            }
            try {
                boundProvider?.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    Box(modifier = modifier.background(Color(0xFF0A1210))) {
        if (cameraError == null) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Rounded.VideocamOff,
                    contentDescription = null,
                    tint = Color(0xFF8AA19A),
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = cameraError.orEmpty(),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFDDE7E4),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
    }
}
