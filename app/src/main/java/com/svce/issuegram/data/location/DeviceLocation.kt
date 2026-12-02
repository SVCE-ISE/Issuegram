package com.svce.issuegram.data.location

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull

fun getLastKnownLocation(context: Context): Location? {
    val permitted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    if (!permitted) return null
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        "fused",
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER
    )
    return providers
        .filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }
        .mapNotNull { runCatching { manager.getLastKnownLocation(it) }.getOrNull() }
        .maxByOrNull { it.time }
}

suspend fun currentDeviceLocation(context: Context): Location = withTimeout(20_000) {
    val permitted = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
        .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
    check(permitted) { "Allow location access, or choose the location on the map." }
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: error("Location service unavailable.")
    check(LocationManagerCompat.isLocationEnabled(manager)) { "Turn on location, or choose the location on the map." }
    val providers = listOf(
        "fused",
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER
    ).filter { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) }

    val provider = providers.firstOrNull()
        ?: error("Location is unavailable. Choose the location on the map.")
    suspendCancellableCoroutine { continuation ->
        val cancellation = CancellationSignal()
        continuation.invokeOnCancellation { cancellation.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(manager, provider, cancellation, ContextCompat.getMainExecutor(context)) { location ->
                if (continuation.isActive) {
                    if (location != null) {
                        continuation.resume(location)
                    } else {
                        val lastKnown = getLastKnownLocation(context)
                        if (lastKnown != null) {
                            continuation.resume(lastKnown)
                        } else {
                            continuation.resumeWithException(IllegalStateException("Couldn't get a recent location. Choose it on the map."))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            if (continuation.isActive) {
                val lastKnown = getLastKnownLocation(context)
                if (lastKnown != null) {
                    continuation.resume(lastKnown)
                } else {
                    continuation.resumeWithException(e)
                }
            }
        }
    }
}

private fun Address.toReadableLine(): String? = getAddressLine(0)?.takeIf { it.isNotBlank() }
    ?: listOfNotNull(thoroughfare, locality, adminArea)
        .joinToString(", ")
        .takeIf { it.isNotBlank() }

/**
 * Resolves coordinates to a human-readable address. Returns null when no
 * address is available (offline, no Geocoder backend, or timeout), so callers
 * can fall back to displaying coordinates.
 */
suspend fun reverseGeocode(context: Context, latitude: Double, longitude: Double): String? = withTimeoutOrNull(5_000) {
    if (!Geocoder.isPresent()) return@withTimeoutOrNull null
    val geocoder = Geocoder(context, Locale.getDefault())
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            suspendCancellableCoroutine<String?> { continuation ->
                geocoder.getFromLocation(
                    latitude,
                    longitude,
                    1,
                    object : Geocoder.GeocodeListener {
                        override fun onGeocode(addresses: MutableList<Address>) {
                            if (continuation.isActive) {
                                continuation.resume(addresses.firstOrNull()?.toReadableLine())
                            }
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) {
                                continuation.resume(null)
                            }
                        }
                    }
                )
            }
        }.getOrNull()
    } else {
        withContext(Dispatchers.IO) {
            runCatching {
                @Suppress("DEPRECATION")
                val results = geocoder.getFromLocation(latitude, longitude, 1)
                results?.firstOrNull()?.toReadableLine()
            }.getOrNull()
        }
    }
}
