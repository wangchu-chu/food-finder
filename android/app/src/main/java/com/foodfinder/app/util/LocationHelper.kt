package com.foodfinder.app.util

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object LocationHelper {

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): Pair<Double, Double>? {
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

        return suspendCancellableCoroutine { cont ->
            var resumed = false
            val listener = object : LocationListener {
                override fun onLocationChanged(loc: Location) {
                    if (!resumed) {
                        resumed = true
                        cont.resume(Pair(loc.latitude, loc.longitude))
                    }
                }
                override fun onStatusChanged(p: String?, s: Int, b: Bundle?) {}
                override fun onProviderEnabled(p: String) {}
                override fun onProviderDisabled(p: String) {}
            }

            // request fresh location from GPS and network
            try {
                if (manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                    manager.requestSingleUpdate(LocationManager.GPS_PROVIDER, listener, Looper.getMainLooper())
                }
                if (manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                    manager.requestSingleUpdate(LocationManager.NETWORK_PROVIDER, listener, Looper.getMainLooper())
                }
            } catch (e: SecurityException) {
                if (!resumed) { resumed = true; cont.resume(null) }
                return@suspendCancellableCoroutine
            }

            // fallback: if no update in 8 seconds, use last known location
            android.os.Handler(Looper.getMainLooper()).postDelayed({
                if (!resumed) {
                    resumed = true
                    val gpsLoc = try { manager.getLastKnownLocation(LocationManager.GPS_PROVIDER) } catch (_: Exception) { null }
                    val netLoc = try { manager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) } catch (_: Exception) { null }
                    val best = bestLocation(gpsLoc, netLoc)
                    cont.resume(if (best != null) Pair(best.latitude, best.longitude) else null)
                }
            }, 8000)
        }
    }

    private fun bestLocation(a: Location?, b: Location?): Location? {
        if (a == null) return b
        if (b == null) return a
        // prefer newer and more accurate
        return if (a.time > b.time && a.accuracy < b.accuracy) a else b
    }

    suspend fun geocode(address: String): Pair<Double, Double>? = null
}
