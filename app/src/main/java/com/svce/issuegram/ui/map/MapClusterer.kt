package com.svce.issuegram.ui.map

import androidx.compose.runtime.Immutable
import com.google.android.gms.maps.model.LatLng
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sin

internal const val AREA_SUMMARY_ZOOM_THRESHOLD = 11.5f
internal const val EXPAND_PINS_ZOOM_THRESHOLD = 15.0f
private const val TILE_SIZE = 256.0
private const val CLUSTER_RADIUS_PX = 68.0
private const val OVERLAP_RADIUS_PX = 24.0

@Immutable
sealed interface MapClusterItem {
    val stableKey: String

    @Immutable
    data class SinglePin(
        val pin: CivicIssuePin
    ) : MapClusterItem {
        override val stableKey: String = "pin-${pin.id}"
    }

    @Immutable
    data class AreaCluster(
        override val stableKey: String,
        val center: LatLng,
        val count: Int,
        val allResolved: Boolean,
        val pins: List<CivicIssuePin>
    ) : MapClusterItem
}

private data class ProjectedPin(
    val pin: CivicIssuePin,
    val x: Double,
    val y: Double
)

private fun latLngToWorldPx(lat: Double, lng: Double, zoom: Double): Pair<Double, Double> {
    val scale = TILE_SIZE * 2.0.pow(zoom)
    val clampedLat = lat.coerceIn(-85.05112878, 85.05112878)
    val sinLat = sin(clampedLat * PI / 180.0)
    val x = ((lng + 180.0) / 360.0) * scale
    val y = (0.5 - ln((1.0 + sinLat) / (1.0 - sinLat)) / (4.0 * PI)) * scale
    return x to y
}

internal fun formatClusterCount(count: Int): String = if (count > 99) "99+" else count.toString()

/**
 * Groups nearby civic pins into numbered circular area clusters based on camera zoom:
 * - zoom <= 11.5: all area buckets render as numbered circles (including single-issue areas)
 * - 11.5 < zoom < 15.0: 2+ pins within 68px merge into a numbered area circle
 * - zoom >= 15.0: distinct pins expand individually (only near-identical coordinates merge)
 */
internal fun clusterCivicPins(
    pins: List<CivicIssuePin>,
    zoom: Float
): List<MapClusterItem> {
    if (pins.isEmpty()) return emptyList()

    val radiusPx = if (zoom >= EXPAND_PINS_ZOOM_THRESHOLD) OVERLAP_RADIUS_PX else CLUSTER_RADIUS_PX
    val radiusSq = radiusPx * radiusPx
    val forceCircleSummary = zoom <= AREA_SUMMARY_ZOOM_THRESHOLD
    val zoomDouble = zoom.toDouble()

    val projected = pins.map { pin ->
        val (x, y) = latLngToWorldPx(pin.position.latitude, pin.position.longitude, zoomDouble)
        ProjectedPin(pin = pin, x = x, y = y)
    }

    val visited = BooleanArray(projected.size)
    val result = ArrayList<MapClusterItem>(projected.size)

    for (i in projected.indices) {
        if (visited[i]) continue
        visited[i] = true

        val seed = projected[i]
        val group = ArrayList<CivicIssuePin>()
        group.add(seed.pin)
        var sumLat = seed.pin.position.latitude
        var sumLng = seed.pin.position.longitude

        for (j in (i + 1) until projected.size) {
            if (visited[j]) continue
            val dx = projected[j].x - seed.x
            val dy = projected[j].y - seed.y
            if (dx * dx + dy * dy <= radiusSq) {
                visited[j] = true
                group.add(projected[j].pin)
                sumLat += projected[j].pin.position.latitude
                sumLng += projected[j].pin.position.longitude
            }
        }

        if (group.size > 1 || forceCircleSummary) {
            val count = group.size
            val key = "cluster-" + group.map { it.id }.sorted().joinToString("_")
            result.add(
                MapClusterItem.AreaCluster(
                    stableKey = key,
                    center = LatLng(sumLat / count, sumLng / count),
                    count = count,
                    allResolved = group.all { it.isResolved },
                    pins = group
                )
            )
        } else {
            result.add(MapClusterItem.SinglePin(seed.pin))
        }
    }

    return result
}
