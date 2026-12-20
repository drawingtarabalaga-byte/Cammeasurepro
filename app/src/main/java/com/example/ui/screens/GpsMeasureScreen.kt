package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditLocationAlt
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SatelliteAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.DistanceUnit
import com.example.data.GpsPoint
import com.example.data.MeasurementMode
import com.example.sensor.DistanceMath
import com.example.sensor.LocationTracker
import com.example.ui.components.ModePill
import com.example.ui.components.SaveMeasurementDialog
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudScrim
import com.example.ui.theme.ReadoutHeroStyle
import com.example.ui.theme.ReadoutSmallStyle
import com.example.ui.theme.SkyBright
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Overlay
import java.io.File

private val EsriSatelliteTileSource = object : OnlineTileSourceBase(
    "EsriWorldImagery",
    2,
    19,
    256,
    ".jpg",
    arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
    "© Esri, Maxar, Earthstar Geographics",
) {
    override fun getTileURLString(pMapTileIndex: Long): String {
        val z = MapTileIndex.getZoom(pMapTileIndex)
        val x = MapTileIndex.getX(pMapTileIndex)
        val y = MapTileIndex.getY(pMapTileIndex)
        // Esri World Imagery uses {z}/{y}/{x} order
        return "$baseUrl$z/$y/$x"
    }
}

private fun configureOsmdroid(context: Context) {
    val cfg = Configuration.getInstance()
    val baseDir = File(context.cacheDir, "osmdroid")
    val tileDir = File(baseDir, "tiles")
    baseDir.mkdirs()
    tileDir.mkdirs()
    cfg.osmdroidBasePath = baseDir
    cfg.osmdroidTileCache = tileDir
    cfg.userAgentValue = context.packageName.ifEmpty { "JarakPro/1.0" }
}

private class MeasurementPathOverlay(
    private var waypoints: List<GpsPoint>,
    private var crosshairCenter: GpsPoint?,
    private var liveUserPoint: GpsPoint?,
) : Overlay() {
    private val lineShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(140, 0, 0, 0)
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(114, 193, 255)
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val previewDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(220, 255, 255, 255)
        strokeWidth = 4.5f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        pathEffect = DashPathEffect(floatArrayOf(18f, 12f), 0f)
    }
    private val markerOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
    }
    private val markerA = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(0, 168, 138)
        style = Paint.Style.FILL
    }
    private val markerMid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(21, 101, 168)
        style = Paint.Style.FILL
    }
    private val markerEnd = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(255, 138, 61)
        style = Paint.Style.FILL
    }
    private val userHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.argb(75, 56, 189, 248)
        style = Paint.Style.FILL
    }
    private val userDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.rgb(14, 165, 233)
        style = Paint.Style.FILL
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 28f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun update(
        points: List<GpsPoint>,
        crosshair: GpsPoint?,
        userPoint: GpsPoint?,
    ) {
        waypoints = points
        crosshairCenter = crosshair
        liveUserPoint = userPoint
    }

    override fun draw(canvas: AndroidCanvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = mapView.projection
        val pt = android.graphics.Point()
        val prevPt = android.graphics.Point()

        // Draw live user blue dot if available
        liveUserPoint?.let { up ->
            proj.toPixels(GeoPoint(up.latitude, up.longitude), pt)
            canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 26f, userHaloPaint)
            canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 13f, markerOutlinePaint)
            canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 9.5f, userDotPaint)
        }

        // Draw solid connected path segments
        for (i in 0 until waypoints.lastIndex) {
            val a = waypoints[i]
            val b = waypoints[i + 1]
            proj.toPixels(GeoPoint(a.latitude, a.longitude), prevPt)
            proj.toPixels(GeoPoint(b.latitude, b.longitude), pt)
            canvas.drawLine(prevPt.x.toFloat(), prevPt.y.toFloat(), pt.x.toFloat(), pt.y.toFloat(), lineShadowPaint)
            canvas.drawLine(prevPt.x.toFloat(), prevPt.y.toFloat(), pt.x.toFloat(), pt.y.toFloat(), linePaint)
        }

        // Draw dashed live preview line from last waypoint to map center crosshair (Google Maps style!)
        val last = waypoints.lastOrNull()
        val target = crosshairCenter
        if (last != null && target != null) {
            proj.toPixels(GeoPoint(last.latitude, last.longitude), prevPt)
            proj.toPixels(GeoPoint(target.latitude, target.longitude), pt)
            canvas.drawLine(prevPt.x.toFloat(), prevPt.y.toFloat(), pt.x.toFloat(), pt.y.toFloat(), previewDashPaint)
        }

        // Draw waypoint circles & letter badges
        waypoints.forEachIndexed { idx, wp ->
            proj.toPixels(GeoPoint(wp.latitude, wp.longitude), pt)
            val fillPaint = when {
                idx == 0 -> markerA
                idx == waypoints.lastIndex -> markerEnd
                else -> markerMid
            }
            canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 24f, markerOutlinePaint)
            canvas.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 19f, fillPaint)
            val label = if (idx < 26) ('A' + idx).toString() else (idx + 1).toString()
            val textY = pt.y.toFloat() - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText(label, pt.x.toFloat(), textY, labelPaint)
        }
    }
}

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
    val lifecycleOwner = LocalLifecycleOwner.current

    remember(context) {
        configureOsmdroid(context)
        true
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        hasLocationPermission =
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    }

    val locationTracker = remember(context) { LocationTracker(context) }
    val currentFixFlow = remember(hasLocationPermission) {
        if (hasLocationPermission) locationTracker.observeLocationUpdates() else null
    }
    val currentFix = currentFixFlow?.collectAsStateWithLifecycle(initialValue = null)?.value

    var isSatelliteMode by remember { mutableStateOf(true) }
    var waypoints by remember { mutableStateOf<List<GpsPoint>>(emptyList()) }
    var mapCenter by remember { mutableStateOf(GpsPoint(latitude = -6.200000, longitude = 106.816666)) }
    var hasCenteredOnUser by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var mapViewRef by remember { mutableStateOf<MapView?>(null) }

    val pathOverlay = remember {
        MeasurementPathOverlay(waypoints = emptyList(), crosshairCenter = mapCenter, liveUserPoint = null)
    }

    // Center smoothly on the user's real GPS position on first fix
    LaunchedEffect(currentFix, mapViewRef) {
        val fix = currentFix ?: return@LaunchedEffect
        val mv = mapViewRef ?: return@LaunchedEffect
        if (!hasCenteredOnUser) {
            hasCenteredOnUser = true
            mv.controller.setZoom(17.5)
            mv.controller.animateTo(GeoPoint(fix.latitude, fix.longitude))
        }
    }

    // Keep overlay synchronized
    LaunchedEffect(waypoints, mapCenter, currentFix, mapViewRef) {
        pathOverlay.update(waypoints, mapCenter, currentFix)
        mapViewRef?.invalidate()
    }

    // Switch between Esri Satellite Imagery and OSM Street Map
    LaunchedEffect(isSatelliteMode, mapViewRef) {
        val mv = mapViewRef ?: return@LaunchedEffect
        mv.setTileSource(if (isSatelliteMode) EsriSatelliteTileSource else TileSourceFactory.MAPNIK)
        mv.invalidate()
    }

    // Confirmed path distance (A -> B -> C...)
    val confirmedDistanceMeters = DistanceMath.calculatePathDistanceMeters(waypoints)
    // Live segment preview distance from last placed point to crosshair center
    val previewSegmentMeters = waypoints.lastOrNull()?.let { last ->
        DistanceMath.calculateGpsDistanceMeters(last, mapCenter)
    } ?: 0.0
    val displayTotalMeters = if (waypoints.size >= 2) {
        confirmedDistanceMeters
    } else if (waypoints.size == 1) {
        previewSegmentMeters
    } else {
        0.0
    }
    val liveWithPreviewMeters = if (waypoints.isNotEmpty()) {
        confirmedDistanceMeters + previewSegmentMeters
    } else {
        0.0
    }

    fun addWaypoint(point: GpsPoint) {
        waypoints = waypoints + point
    }

    fun centerOnMyLocation() {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            return
        }
        val fix = currentFix ?: return
        mapViewRef?.controller?.let { ctrl ->
            if ((mapViewRef?.zoomLevelDouble ?: 10.0) < 16.0) {
                ctrl.setZoom(17.5)
            }
            ctrl.animateTo(GeoPoint(fix.latitude, fix.longitude))
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A1419))) {
        // Full-screen interactive osmdroid Satellite Map
        AndroidView(
            factory = { ctx ->
                MapView(ctx).apply {
                    setTileSource(EsriSatelliteTileSource)
                    setMultiTouchControls(true)
                    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
                    minZoomLevel = 2.0
                    maxZoomLevel = 19.5
                    controller.setZoom(11.5)
                    controller.setCenter(GeoPoint(mapCenter.latitude, mapCenter.longitude))

                    // Tap directly on the satellite map to drop a waypoint (like Google Maps!)
                    val eventsOverlay = MapEventsOverlay(
                        object : MapEventsReceiver {
                            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                                if (p != null) {
                                    addWaypoint(GpsPoint(latitude = p.latitude, longitude = p.longitude))
                                    controller.animateTo(p)
                                }
                                return true
                            }

                            override fun longPressHelper(p: GeoPoint?): Boolean = false
                        },
                    )
                    overlays.add(eventsOverlay)
                    overlays.add(pathOverlay)

                    addMapListener(
                        object : MapListener {
                            override fun onScroll(event: ScrollEvent?): Boolean {
                                val center = this@apply.mapCenter
                                mapCenter = GpsPoint(
                                    latitude = center.latitude,
                                    longitude = center.longitude,
                                )
                                return false
                            }

                            override fun onZoom(event: ZoomEvent?): Boolean {
                                val center = this@apply.mapCenter
                                mapCenter = GpsPoint(
                                    latitude = center.latitude,
                                    longitude = center.longitude,
                                )
                                return false
                            }
                        },
                    )
                    mapViewRef = this
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Manage MapView lifecycle safely
        DisposableEffect(lifecycleOwner, mapViewRef) {
            val mv = mapViewRef
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> mv?.onResume()
                    Lifecycle.Event.ON_PAUSE -> mv?.onPause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                mv?.onDetach()
            }
        }

        // Fixed Center Target Crosshair (pan satellite map beneath to aim accurately!)
        MapCenterCrosshair(
            modifier = Modifier
                .align(Alignment.Center)
                .size(44.dp),
        )

        // Top HUD Header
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
                        modifier = Modifier.testTag("gps_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = Color.White,
                        )
                    }
                }

                ModePill(
                    mode = MeasurementMode.GPS,
                    showRange = true,
                    forceDark = true,
                )

                // Toggle Satelit / Peta Jalan
                Surface(
                    onClick = { isSatelliteMode = !isSatelliteMode },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSatelliteMode) Color(0xD9004982) else HudGlass,
                    border = BorderStroke(1.dp, if (isSatelliteMode) SkyBright else HudBorder),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("map_layer_toggle_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = if (isSatelliteMode) Icons.Rounded.SatelliteAlt else Icons.Rounded.Layers,
                            contentDescription = "Ganti tampilan peta",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isSatelliteMode) "Satelit" else "Peta",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                        )
                    }
                }
            }

            // Live crosshair coordinates strip
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = HudGlass,
                border = BorderStroke(1.dp, HudBorder),
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) {
                Text(
                    text = "${DistanceMath.formatCoordinate(mapCenter.latitude)}, ${
                        DistanceMath.formatCoordinate(mapCenter.longitude)
                    }",
                    style = ReadoutSmallStyle,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
        }

        // Right-side floating map controls (Zoom +, Zoom -, My Location, Manual Coordinate)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MapFabCircle(
                icon = Icons.Rounded.Add,
                contentDescription = "Perbesar peta",
                onClick = { mapViewRef?.controller?.zoomIn() },
                testTag = "map_zoom_in_button",
            )
            MapFabCircle(
                icon = Icons.Rounded.Remove,
                contentDescription = "Perkecil peta",
                onClick = { mapViewRef?.controller?.zoomOut() },
                testTag = "map_zoom_out_button",
            )
            MapFabCircle(
                icon = Icons.Rounded.MyLocation,
                contentDescription = "Pusatkan ke lokasi saya",
                tint = SkyBright,
                onClick = ::centerOnMyLocation,
                testTag = "map_my_location_button",
            )
            MapFabCircle(
                icon = Icons.Rounded.EditLocationAlt,
                contentDescription = "Input koordinat manual",
                onClick = { showManualDialog = true },
                testTag = "gps_manual_coord_button",
            )
        }

        // Bottom Google Maps-style Measurement Deck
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
            // Distance Summary Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text(
                        text = when {
                            waypoints.isEmpty() -> "Ketuk peta atau geser crosshair lalu Tambah Titik"
                            waypoints.size == 1 -> "Titik A ditandai · geser peta untuk mengukur"
                            else -> "Total ${waypoints.size} titik (${waypoints.lastIndex} segmen)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFB5D2E8),
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        val (valText, unitText) = if (waypoints.isNotEmpty()) {
                            DistanceMath.formatDistanceValueAndUnit(
                                if (waypoints.size >= 2) liveWithPreviewMeters else displayTotalMeters,
                                unit,
                            )
                        } else {
                            "--" to unit.symbol
                        }
                        Text(
                            text = valText,
                            style = ReadoutHeroStyle,
                            color = if (waypoints.size >= 2) SkyBright else Color.White,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = unitText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color(0xFF9AC2E0),
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    if (waypoints.size >= 2) {
                        Text(
                            text = "Jarak terkunci: ${DistanceMath.formatDistance(confirmedDistanceMeters, unit)}",
                            style = ReadoutSmallStyle,
                            color = Color(0xFFE3F0F8),
                        )
                    }
                }

                // Undo & Clear compact buttons when waypoints exist
                AnimatedVisibility(visible = waypoints.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0x28FFFFFF),
                        ) {
                            IconButton(
                                onClick = { waypoints = waypoints.dropLast(1) },
                                modifier = Modifier.testTag("map_undo_point_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = "Urungkan titik terakhir",
                                    tint = Color.White,
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color(0x28FFFFFF),
                        ) {
                            IconButton(
                                onClick = { waypoints = emptyList() },
                                modifier = Modifier.testTag("gps_reset_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = "Hapus semua titik",
                                    tint = Color(0xFFFFB4AB),
                                )
                            }
                        }
                    }
                }
            }

            // Primary Action Row: Add Point + Save
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = { addWaypoint(mapCenter) },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(52.dp)
                        .testTag("map_add_point_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SkyBright,
                        contentColor = Color(0xFF00223F),
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddLocationAlt,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (waypoints.isEmpty()) "Tandai Titik A" else "Tambah Titik",
                        fontWeight = FontWeight.Bold,
                    )
                }

                if (waypoints.size >= 2) {
                    OutlinedButton(
                        onClick = { showSaveDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("gps_save_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, SkyBright),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BookmarkAdd,
                            contentDescription = null,
                            tint = SkyBright,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_save),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Friendly attribution line for satellite tiles
            Text(
                text = if (isSatelliteMode) {
                    "Citra satelit: Esri, Maxar, Earthstar Geographics"
                } else {
                    "Peta jalan: © OpenStreetMap contributors"
                },
                style = MaterialTheme.typography.labelSmall,
                color = Color(0x99FFFFFF),
            )
        }
    }

    if (showManualDialog) {
        ManualCoordinateDialog(
            pointName = "Titik ke-${waypoints.size + 1}",
            initialLat = mapCenter.latitude,
            initialLon = mapCenter.longitude,
            onDismiss = { showManualDialog = false },
            onConfirm = { newPoint ->
                addWaypoint(newPoint)
                mapViewRef?.controller?.animateTo(GeoPoint(newPoint.latitude, newPoint.longitude))
                showManualDialog = false
            },
        )
    }

    if (showSaveDialog && waypoints.size >= 2) {
        val first = waypoints.first()
        val last = waypoints.last()
        val total = confirmedDistanceMeters
        val az = DistanceMath.calculateBearingDegrees(first, last)
        val summary = "Peta Satelit · ${waypoints.size} titik · Arah ${az.toInt()}° ${
            DistanceMath.cardinalDirectionId(az)
        }"
        SaveMeasurementDialog(
            mode = MeasurementMode.GPS,
            distanceMeters = total,
            unit = unit,
            detailSummary = summary,
            onDismiss = { showSaveDialog = false },
            onConfirm = { note ->
                onSaveMeasurement(
                    total,
                    note,
                    summary,
                    first,
                    last,
                    az,
                    null,
                    currentFix?.accuracyMeters,
                )
                showSaveDialog = false
            },
        )
    }
}

@Composable
private fun MapCenterCrosshair(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = minOf(size.width, size.height) * 0.34f
        drawCircle(
            color = Color(0x99000000),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 5f),
        )
        drawCircle(
            color = Color.White,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 2.5f),
        )
        drawLine(Color.White, Offset(cx - r * 1.45f, cy), Offset(cx - r * 0.6f, cy), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx + r * 0.6f, cy), Offset(cx + r * 1.45f, cy), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx, cy - r * 1.45f), Offset(cx, cy - r * 0.6f), 3f, StrokeCap.Round)
        drawLine(Color.White, Offset(cx, cy + r * 0.6f), Offset(cx, cy + r * 1.45f), 3f, StrokeCap.Round)
        drawCircle(color = SkyBright, radius = 4.5f, center = Offset(cx, cy))
    }
}

@Composable
private fun MapFabCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    tint: Color = Color.White,
) {
    Surface(
        shape = CircleShape,
        color = HudGlass,
        border = BorderStroke(1.dp, HudBorder),
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp),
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
                    text = "Masukkan lintang & bujur dalam format desimal untuk langsung melompat dan menambah titik.",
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
                        onConfirm(GpsPoint(latitude = lat, longitude = lon))
                    }
                },
                modifier = Modifier.testTag("manual_coord_confirm_button"),
            ) {
                Text("Tambah Titik")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
