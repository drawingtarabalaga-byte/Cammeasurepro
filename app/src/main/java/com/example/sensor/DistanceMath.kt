package com.example.sensor

import android.location.Location
import com.example.data.DistanceUnit
import com.example.data.GpsPoint
import com.example.data.MeasurementMode
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class RangefinderReading(
    val slantMeters: Double,
    val horizontalMeters: Double,
    val elevationDeltaMeters: Double,
    /** Positive when camera aims upward above the horizon. */
    val elevationUpDegrees: Double,
)

object DistanceMath {
    private const val METERS_TO_FEET = 3.280839895
    private const val EARTH_RADIUS_M = 6_371_000.0

    /**
     * Option A (2–50 m): Trigonometric clinometer rangefinder.
     * [pitchDownDegrees] is positive when tilting the phone downward below the horizon.
     * Supports close-up walls/trees down to 2 m (~38.7° at 1.6 m eye height).
     */
    fun calculateClinometerDistance(
        cameraHeightMeters: Double,
        pitchDownDegrees: Double,
    ): Double? {
        if (cameraHeightMeters <= 0.1) return null
        if (pitchDownDegrees < 0.45 || pitchDownDegrees > 85.0) return null
        val tanAngle = tan(Math.toRadians(pitchDownDegrees))
        if (tanAngle <= 0.0) return null
        val dist = cameraHeightMeters / tanAngle
        return dist.takeIf { it.isFinite() && it in 0.5..300.0 }
    }

    /**
     * Option B (40–90 m): Pinhole optical stadia rangefinder using calibrated FOV & zoom.
     * Returns slant (line-of-sight) distance regardless of whether camera aims level, up, or down.
     */
    fun calculateStadiaDistance(
        referenceHeightMeters: Double,
        bracketSpanPx: Float,
        previewWidthPx: Float,
        previewHeightPx: Float,
        baseVerticalFovDegrees: Double,
        baseHorizontalFovDegrees: Double,
        zoomRatio: Float,
        sensorAspectRatioWidthOverHeight: Double? = null,
    ): Double? {
        if (referenceHeightMeters <= 0.05) return null
        if (bracketSpanPx < 6f || previewHeightPx <= 0f || previewWidthPx <= 0f) return null
        val safeZoom = zoomRatio.coerceAtLeast(1f).toDouble()

        val viewAspect = previewWidthPx.toDouble() / previewHeightPx.toDouble()
        val effectiveBaseVFovRad =
            if (sensorAspectRatioWidthOverHeight != null && sensorAspectRatioWidthOverHeight > 0.0) {
                if (viewAspect > sensorAspectRatioWidthOverHeight) {
                    val scale = viewAspect / sensorAspectRatioWidthOverHeight
                    2.0 * atan2(tan(Math.toRadians(baseVerticalFovDegrees / 2.0)) / scale, 1.0)
                } else {
                    Math.toRadians(baseVerticalFovDegrees)
                }
            } else {
                val hRad = Math.toRadians(baseHorizontalFovDegrees)
                val vRad = Math.toRadians(baseVerticalFovDegrees)
                if (vRad in 0.2..2.2) vRad else (hRad * (1.0 / viewAspect)).coerceIn(0.4, 1.6)
            }

        val zoomedTanHalfVFov = tan(effectiveBaseVFovRad / 2.0) / safeZoom
        if (zoomedTanHalfVFov <= 0.0) return null

        val distance = (referenceHeightMeters * previewHeightPx.toDouble()) /
            (2.0 * bracketSpanPx.toDouble() * zoomedTanHalfVFov)

        return distance.takeIf { it.isFinite() && it in 1.0..1000.0 }
    }

    /**
     * Converts optical slant distance + camera elevation angle into rangefinder telemetry:
     * horizontal ground distance and vertical height difference (positive = above eye level).
     */
    fun calculateRangefinderReading(
        slantMeters: Double,
        elevationUpDegrees: Double,
    ): RangefinderReading {
        val clampedElev = elevationUpDegrees.coerceIn(-75.0, 75.0)
        val rad = Math.toRadians(clampedElev)
        val horizontal = (slantMeters * cos(rad)).coerceAtLeast(0.0)
        val vertical = slantMeters * sin(rad)
        return RangefinderReading(
            slantMeters = slantMeters,
            horizontalMeters = horizontal,
            elevationDeltaMeters = vertical,
            elevationUpDegrees = clampedElev,
        )
    }

    /**
     * Exact geodesic distance between two GPS points in meters.
     */
    fun calculateGpsDistanceMeters(a: GpsPoint, b: GpsPoint): Double {
        val result = FloatArray(2)
        return try {
            Location.distanceBetween(a.latitude, a.longitude, b.latitude, b.longitude, result)
            result[0].toDouble()
        } catch (_: Throwable) {
            haversineMeters(a.latitude, a.longitude, b.latitude, b.longitude)
        }
    }

    /**
     * Calculates total geodesic distance across an ordered path of map waypoints.
     */
    fun calculatePathDistanceMeters(points: List<GpsPoint>): Double {
        if (points.size < 2) return 0.0
        var total = 0.0
        for (i in 0 until points.lastIndex) {
            total += calculateGpsDistanceMeters(points[i], points[i + 1])
        }
        return total
    }

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)
        val sinHalfPhi = sin(dPhi / 2.0)
        val sinHalfLambda = sin(dLambda / 2.0)
        val h = sinHalfPhi * sinHalfPhi + cos(phi1) * cos(phi2) * sinHalfLambda * sinHalfLambda
        val c = 2.0 * atan2(sqrt(h), sqrt((1.0 - h).coerceAtLeast(0.0)))
        return EARTH_RADIUS_M * c
    }

    /**
     * Initial bearing/azimuth from point A to point B in degrees [0, 360).
     */
    fun calculateBearingDegrees(a: GpsPoint, b: GpsPoint): Double {
        val phi1 = Math.toRadians(a.latitude)
        val phi2 = Math.toRadians(b.latitude)
        val dLambda = Math.toRadians(b.longitude - a.longitude)
        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        val theta = Math.toDegrees(atan2(y, x))
        return (theta + 360.0) % 360.0
    }

    fun cardinalDirectionId(degrees: Double): String {
        val normalized = ((degrees % 360.0) + 360.0) % 360.0
        return when {
            normalized >= 337.5 || normalized < 22.5 -> "U"
            normalized < 67.5 -> "TL"
            normalized < 112.5 -> "T"
            normalized < 157.5 -> "TG"
            normalized < 202.5 -> "S"
            normalized < 247.5 -> "BD"
            normalized < 292.5 -> "B"
            else -> "BL"
        }
    }

    fun recommendedModeForDistance(estimatedMeters: Double): MeasurementMode = when {
        estimatedMeters <= 45.0 -> MeasurementMode.OPTION_A
        estimatedMeters <= 90.0 -> MeasurementMode.OPTION_B
        else -> MeasurementMode.GPS
    }

    fun formatDistance(meters: Double, unit: DistanceUnit, includeUnit: Boolean = true): String {
        val (valText, unitText) = formatDistanceValueAndUnit(meters, unit)
        return if (includeUnit) "$valText $unitText" else valText
    }

    fun formatDistanceValueAndUnit(meters: Double, unit: DistanceUnit): Pair<String, String> {
        val locale = java.util.Locale.forLanguageTag("id-ID")
        return when (unit) {
            DistanceUnit.METER -> {
                when {
                    meters >= 100_000.0 ->
                        String.format(locale, "%,.0f", meters / 1000.0) to "km"
                    meters >= 1000.0 ->
                        String.format(locale, "%,.2f", meters / 1000.0) to "km"
                    meters < 100.0 ->
                        String.format(locale, "%.1f", meters) to "m"
                    else ->
                        String.format(locale, "%.0f", meters) to "m"
                }
            }

            DistanceUnit.FEET -> {
                val ft = meters * METERS_TO_FEET
                when {
                    ft >= 5280.0 ->
                        String.format(locale, "%,.2f", ft / 5280.0) to "mi"
                    ft < 100.0 ->
                        String.format(locale, "%.1f", ft) to "ft"
                    else ->
                        String.format(locale, "%,.0f", ft) to "ft"
                }
            }
        }
    }

    fun formatNumber(value: Double, decimals: Int = 1): String =
        String.format(java.util.Locale.forLanguageTag("id-ID"), "%.${decimals}f", value)

    fun formatCoordinate(value: Double): String =
        String.format(java.util.Locale.US, "%.6f", value)

    fun parseCoordinate(raw: String): Double? =
        raw.trim().replace(',', '.').toDoubleOrNull()

    fun isValidLatLon(lat: Double, lon: Double): Boolean =
        lat in -90.0..90.0 && lon in -180.0..180.0

    fun formatSignedDelta(meters: Double): String {
        val sign = if (meters >= 0) "+" else "-"
        return "$sign${formatNumber(abs(meters), 1)} m"
    }
}
