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

object DistanceMath {
    private const val METERS_TO_FEET = 3.280839895
    private const val EARTH_RADIUS_M = 6_371_000.0

    /**
     * Option A (10–50m): Trigonometric clinometer rangefinder.
     * [pitchDownDegrees] is positive when tilting the phone downward below the horizon.
     * d = cameraHeight / tan(theta)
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
     * Option B (50–100m): Pinhole camera stadia rangefinder using calibrated vertical FOV & zoom.
     * d = (referenceHeight * viewHeightPx) / (2 * bracketSpanPx * tan(verticalFov / 2))
     * accounting for camera sensor aspect ratio inside FILL_CENTER preview.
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
        // For portrait camera preview using FILL_CENTER, decide effective vertical FOV
        val effectiveBaseVFovRad = if (sensorAspectRatioWidthOverHeight != null && sensorAspectRatioWidthOverHeight > 0.0) {
            if (viewAspect > sensorAspectRatioWidthOverHeight) {
                // Preview crops top/bottom of sensor feed
                val scale = viewAspect / sensorAspectRatioWidthOverHeight
                2.0 * atan2(tan(Math.toRadians(baseVerticalFovDegrees / 2.0)) / scale, 1.0)
            } else {
                Math.toRadians(baseVerticalFovDegrees)
            }
        } else {
            val hRad = Math.toRadians(baseHorizontalFovDegrees)
            val vRad = Math.toRadians(baseVerticalFovDegrees)
            // Keep safe vertical FOV bounds
            if (vRad in 0.2..2.2) vRad else (hRad * (1.0 / viewAspect)).coerceIn(0.4, 1.6)
        }

        val zoomedTanHalfVFov = tan(effectiveBaseVFovRad / 2.0) / safeZoom
        if (zoomedTanHalfVFov <= 0.0) return null

        val distance = (referenceHeightMeters * previewHeightPx.toDouble()) /
            (2.0 * bracketSpanPx.toDouble() * zoomedTanHalfVFov)

        return distance.takeIf { it.isFinite() && it in 1.0..1000.0 }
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
        estimatedMeters <= 50.0 -> MeasurementMode.OPTION_A
        estimatedMeters <= 100.0 -> MeasurementMode.OPTION_B
        else -> MeasurementMode.GPS
    }

    fun formatDistance(meters: Double, unit: DistanceUnit, includeUnit: Boolean = true): String {
        val formatted = when (unit) {
            DistanceUnit.METER -> {
                if (meters >= 1000.0) {
                    val km = meters / 1000.0
                    String.format(java.util.Locale.forLanguageTag("id-ID"), "%.2f", km) +
                        if (includeUnit) " km" else ""
                } else {
                    val decimals = if (meters < 100.0) 1 else 0
                    String.format(java.util.Locale.forLanguageTag("id-ID"), "%.${decimals}f", meters) +
                        if (includeUnit) " m" else ""
                }
            }

            DistanceUnit.FEET -> {
                val ft = meters * METERS_TO_FEET
                val decimals = if (ft < 100.0) 1 else 0
                String.format(java.util.Locale.forLanguageTag("id-ID"), "%.${decimals}f", ft) +
                    if (includeUnit) " ft" else ""
            }
        }
        return formatted
    }

    fun formatDistanceValueAndUnit(meters: Double, unit: DistanceUnit): Pair<String, String> {
        val locale = java.util.Locale.forLanguageTag("id-ID")
        return when (unit) {
            DistanceUnit.METER -> {
                if (meters >= 1000.0) {
                    String.format(locale, "%.2f", meters / 1000.0) to "km"
                } else {
                    val decimals = if (meters < 100.0) 1 else 0
                    String.format(locale, "%.${decimals}f", meters) to "m"
                }
            }

            DistanceUnit.FEET -> {
                val ft = meters * METERS_TO_FEET
                val decimals = if (ft < 100.0) 1 else 0
                String.format(locale, "%.${decimals}f", ft) to "ft"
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
