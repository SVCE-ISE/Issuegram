package com.svce.issuegram

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import com.svce.issuegram.ui.navigation.CameraKey
import com.svce.issuegram.ui.navigation.FeedKey
import com.svce.issuegram.ui.navigation.IssueDetailKey
import com.svce.issuegram.ui.navigation.MapKey
import com.svce.issuegram.ui.navigation.NavigationState
import com.svce.issuegram.ui.navigation.Navigator
import com.svce.issuegram.ui.navigation.NotificationsKey
import com.svce.issuegram.ui.navigation.ProfileKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationStateUnitTest {

    private fun createNavigator(): Pair<NavigationState, Navigator> {
        val topLevel = mutableStateOf<NavKey>(FeedKey)
        val backStacks = linkedMapOf<NavKey, NavBackStack<NavKey>>(
            FeedKey to NavBackStack(FeedKey),
            MapKey to NavBackStack(MapKey),
            CameraKey to NavBackStack(CameraKey)
        )
        val state = NavigationState(
            startRoute = FeedKey,
            topLevelRoute = topLevel,
            backStacks = backStacks
        )
        return state to Navigator(state)
    }

    @Test
    fun `re-tapping active tab pops sub-screens back to root`() {
        val (state, navigator) = createNavigator()

        navigator.navigate(NotificationsKey)
        assertEquals(NotificationsKey, state.currentKey)
        assertFalse(state.isOnTopLevelRoot)

        val wasAlreadyAtRoot = navigator.selectTab(FeedKey)
        assertFalse(wasAlreadyAtRoot)
        assertEquals(FeedKey, state.currentKey)
        assertTrue(state.isOnTopLevelRoot)

        // Second tap while already at root returns true (scroll-to-top trigger)
        assertTrue(navigator.selectTab(FeedKey))
    }

    @Test
    fun `navigateToRoot clears stale detail screen on map stack`() {
        val (state, navigator) = createNavigator()

        navigator.navigate(MapKey)
        navigator.navigate(IssueDetailKey("IG-101", tabScope = "MapKey"))
        assertEquals(IssueDetailKey("IG-101", tabScope = "MapKey"), state.currentKey)

        // Simulates tapping mini-map or Pick on Map from Camera
        navigator.navigateToRoot(MapKey)
        assertEquals(MapKey, state.topLevelRoute)
        assertEquals(MapKey, state.currentKey)
        assertEquals(1, state.backStacks[MapKey]?.size)
    }

    @Test
    fun `same ticket opened from feed and map uses distinct scoped keys`() {
        val (state, navigator) = createNavigator()

        val feedDetail = IssueDetailKey("IG-42", tabScope = "FeedKey")
        val mapDetail = IssueDetailKey("IG-42", tabScope = "MapKey")
        assertNotEquals(feedDetail, mapDetail)

        navigator.navigate(feedDetail)
        navigator.navigateToRoot(MapKey)
        navigator.navigate(mapDetail)

        assertEquals(feedDetail, state.backStacks[FeedKey]?.lastOrNull())
        assertEquals(mapDetail, state.backStacks[MapKey]?.lastOrNull())
    }

    @Test
    fun `pushing duplicate secondary route deduplicates stack`() {
        val (state, navigator) = createNavigator()

        navigator.navigate(ProfileKey)
        navigator.navigate(IssueDetailKey("IG-1", tabScope = "FeedKey"))
        navigator.navigate(ProfileKey)

        val stack = state.backStacks[FeedKey]!!
        assertEquals(listOf(FeedKey, IssueDetailKey("IG-1", tabScope = "FeedKey"), ProfileKey), stack.toList())
        assertEquals(1, stack.count { it == ProfileKey })
    }

    @Test
    fun `goBack pops sub-screens then returns to start tab then signals exit`() {
        val (state, navigator) = createNavigator()

        navigator.navigate(MapKey)
        navigator.navigate(IssueDetailKey("IG-55", tabScope = "MapKey"))

        assertTrue(navigator.goBack())
        assertEquals(MapKey, state.currentKey)

        assertTrue(navigator.goBack())
        assertEquals(FeedKey, state.topLevelRoute)
        assertEquals(FeedKey, state.currentKey)

        // Already at Feed root: let system handle exit
        assertFalse(navigator.goBack())
    }

    @Test
    fun `deep link resets feed stack and pushes target issue`() {
        val (state, navigator) = createNavigator()

        navigator.navigate(ProfileKey)
        navigator.navigate(MapKey)

        navigator.navigateToRoot(FeedKey)
        val deepLinkKey = IssueDetailKey("IG-999", tabScope = "FeedKey")
        navigator.navigate(deepLinkKey)

        assertEquals(FeedKey, state.topLevelRoute)
        assertEquals(listOf(FeedKey, deepLinkKey), state.backStacks[FeedKey]?.toList())
    }
}
