package com.svce.issuegram.ui.map

import com.google.android.gms.maps.model.LatLng
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MapClustererTest {

    private fun samplePin(
        id: String,
        lat: Double,
        lng: Double,
        resolved: Boolean = false
    ) = CivicIssuePin(
        id = id,
        ticketCode = "IG-$id",
        status = if (resolved) "Resolved" else "Open",
        title = "Issue $id",
        locationName = "Area $id",
        position = LatLng(lat, lng),
        isResolved = resolved,
        category = "Road",
        timestamp = "2026-12-01T00:00:00Z"
    )

    @Test
    fun emptyListReturnsEmpty() {
        assertTrue(clusterCivicPins(emptyList(), zoom = 10f).isEmpty())
    }

    @Test
    fun zoomedOutGroupsNearbyIssuesIntoNumberedCluster() {
        val pins = listOf(
            samplePin("1", 13.0827, 80.2707, resolved = false),
            samplePin("2", 13.0845, 80.2720, resolved = true),
            samplePin("3", 13.0860, 80.2690, resolved = false)
        )

        val clustered = clusterCivicPins(pins, zoom = 11f)
        assertEquals(1, clustered.size)
        val cluster = clustered.first() as MapClusterItem.AreaCluster
        assertEquals(3, cluster.count)
        assertFalse(cluster.allResolved)
    }

    @Test
    fun zoomedOutShowsSingleIssueAsAreaCircleWithCountOne() {
        val pins = listOf(samplePin("only", 13.0827, 80.2707, resolved = true))

        val clustered = clusterCivicPins(pins, zoom = 10f)
        assertEquals(1, clustered.size)
        val cluster = clustered.first() as MapClusterItem.AreaCluster
        assertEquals(1, cluster.count)
        assertTrue(cluster.allResolved)
    }

    @Test
    fun zoomedInSplitsDistinctIssuesIntoIndividualPins() {
        val pins = listOf(
            samplePin("1", 13.0827, 80.2707),
            samplePin("2", 13.0900, 80.2800)
        )

        val items = clusterCivicPins(pins, zoom = 15.5f)
        assertEquals(2, items.size)
        assertTrue(items.all { it is MapClusterItem.SinglePin })
    }

    @Test
    fun formatsLargeCountsWithCap() {
        assertEquals("5", formatClusterCount(5))
        assertEquals("99", formatClusterCount(99))
        assertEquals("99+", formatClusterCount(142))
    }
}
