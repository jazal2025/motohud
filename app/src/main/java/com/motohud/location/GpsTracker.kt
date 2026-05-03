package com.motohud.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

data class GpsData(
    val speedKmh: Int = 0,
    val altitudeMeters: Int = 0,
    val slopePercent: Float = 0f,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracy: Float = 0f,
    val fixed: Boolean = false
)

/**
 * Wrapper sobre LocationManager. Emite GpsData como StateFlow.
 * Calcula desnivel suavizado con media móvil.
 */
class GpsTracker(private val context: Context) {

    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    private val _gpsData = MutableStateFlow(GpsData())
    val gpsData: StateFlow<GpsData> = _gpsData

    private var lastLocation: Location? = null
    private val slopeBuffer = mutableListOf<Float>()
    private var isRunning = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val speedKmh = if (location.hasSpeed()) {
                (location.speed * 3.6f).roundToInt().coerceAtLeast(0)
            } else 0

            val altitude = if (location.hasAltitude()) {
                location.altitude.roundToInt()
            } else _gpsData.value.altitudeMeters

            val slope = calculateSlope(location)

            _gpsData.value = GpsData(
                speedKmh = speedKmh,
                altitudeMeters = altitude,
                slopePercent = slope,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracy = if (location.hasAccuracy()) location.accuracy else 0f,
                fixed = true
            )
            lastLocation = location
        }

        override fun onProviderDisabled(provider: String) {
            if (provider == LocationManager.GPS_PROVIDER) {
                _gpsData.value = _gpsData.value.copy(fixed = false)
            }
        }

        override fun onProviderEnabled(provider: String) {}

        @Deprecated("Required by LocationListener interface")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    /** Calcula desnivel (%) con media móvil para suavizar ruido del GPS. */
    private fun calculateSlope(current: Location): Float {
        val last = lastLocation ?: return 0f
        if (!current.hasAltitude() || !last.hasAltitude()) return _gpsData.value.slopePercent

        val distH = last.distanceTo(current)
        if (distH < MIN_DISTANCE_FOR_SLOPE) return _gpsData.value.slopePercent

        val deltaAlt = current.altitude - last.altitude
        val rawSlope = (deltaAlt / distH * 100.0).toFloat()

        // Lecturas absurdas (>45%) son ruido, no carretera
        if (abs(rawSlope) > 45f) return _gpsData.value.slopePercent

        slopeBuffer.add(rawSlope)
        if (slopeBuffer.size > SLOPE_WINDOW) slopeBuffer.removeAt(0)

        return slopeBuffer.average().toFloat()
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (isRunning) return true
        if (!hasLocationPermission()) return false

        return try {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    GPS_INTERVAL_MS,
                    GPS_MIN_DISTANCE_M,
                    listener,
                    Looper.getMainLooper()
                )
                isRunning = true
                true
            } else false
        } catch (e: SecurityException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        }
    }

    fun stop() {
        if (!isRunning) return
        try {
            locationManager.removeUpdates(listener)
        } catch (_: Exception) {}
        lastLocation = null
        slopeBuffer.clear()
        isRunning = false
    }

    companion object {
        private const val GPS_INTERVAL_MS = 1000L
        private const val GPS_MIN_DISTANCE_M = 2f
        private const val MIN_DISTANCE_FOR_SLOPE = 5f
        private const val SLOPE_WINDOW = 5
    }
}
