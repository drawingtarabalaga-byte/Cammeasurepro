package com.example.sensor

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.example.data.GpsPoint
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

class LocationTracker(context: Context) {
    private val appContext = context.applicationContext
    private val fusedClient = LocationServices.getFusedLocationProviderClient(appContext)
    private val locationManager =
        appContext.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun isLocationEnabled(): Boolean {
        val gps = try {
            locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        } catch (_: Exception) {
            false
        }
        val network = try {
            locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        } catch (_: Exception) {
            false
        }
        return gps || network
    }

    @SuppressLint("MissingPermission")
    fun observeLocationUpdates(): Flow<GpsPoint> = callbackFlow {
        fun Location.toGpsPoint(): GpsPoint = GpsPoint(
            latitude = latitude,
            longitude = longitude,
            altitude = if (hasAltitude()) altitude else null,
            accuracyMeters = if (hasAccuracy()) accuracy else null,
            timestampMillis = if (time > 0L) time else System.currentTimeMillis(),
        )

        var bestLocation: Location? = null
        fun maybeEmit(location: Location) {
            val prev = bestLocation
            val shouldReplace = prev == null ||
                location.time - prev.time > 2500L ||
                (location.hasAccuracy() && (!prev.hasAccuracy() || location.accuracy <= prev.accuracy + 5f))
            if (shouldReplace) {
                bestLocation = location
                trySend(location.toGpsPoint())
            }
        }

        // Emit last known location immediately for snappy responsiveness
        try {
            fusedClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null) maybeEmit(loc)
            }
        } catch (_: SecurityException) {
            close()
            return@callbackFlow
        }

        val fusedCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let(::maybeEmit)
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1500L)
            .setMinUpdateIntervalMillis(800L)
            .setMinUpdateDistanceMeters(0.5f)
            .build()

        var fusedRegistered = false
        try {
            fusedClient.requestLocationUpdates(request, fusedCallback, Looper.getMainLooper())
            fusedRegistered = true
        } catch (_: Exception) {
            fusedRegistered = false
        }

        val lmListener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                maybeEmit(location)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }

        var lmRegistered = false
        try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    1500L,
                    0.5f,
                    lmListener,
                    Looper.getMainLooper(),
                )
                lmRegistered = true
            } else if (!fusedRegistered && locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    2000L,
                    1f,
                    lmListener,
                    Looper.getMainLooper(),
                )
                lmRegistered = true
            }
        } catch (_: Exception) {
            // Safe fallback
        }

        awaitClose {
            if (fusedRegistered) {
                try {
                    fusedClient.removeLocationUpdates(fusedCallback)
                } catch (_: Exception) {
                }
            }
            if (lmRegistered) {
                try {
                    locationManager.removeUpdates(lmListener)
                } catch (_: Exception) {
                }
            }
        }
    }
}
