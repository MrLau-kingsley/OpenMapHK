package com.wifi.openmap.core

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** 用系統 LocationManager 取位置，不依賴 Google Play Services。 */
class LocationHelper(private val context: Context) {

    private val manager: LocationManager? =
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun lastKnown(): GeoPoint? {
        if (!hasPermission()) return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
        var best: GeoPoint? = null
        for (provider in providers) {
            val location = runCatching { manager?.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null) best = GeoPoint(location.latitude, location.longitude)
        }
        return best
    }

    @SuppressLint("MissingPermission")
    suspend fun current(): GeoPoint? {
        if (!hasPermission()) return null
        val provider = when {
            manager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true -> LocationManager.GPS_PROVIDER
            manager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true -> LocationManager.NETWORK_PROVIDER
            else -> return lastKnown()
        }
        return suspendCancellableCoroutine { cont ->
            runCatching {
                manager?.getCurrentLocation(
                    provider,
                    null,
                    androidx.core.content.ContextCompat.getMainExecutor(context),
                ) { location ->
                    if (cont.isActive) {
                        cont.resume(location?.let { GeoPoint(it.latitude, it.longitude) } ?: lastKnown())
                    }
                } ?: cont.resume(lastKnown())
            }.onFailure { if (cont.isActive) cont.resume(lastKnown()) }
        }
    }
}