package com.svce.issuegram.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer
import androidx.savedstate.compose.serialization.serializers.MutableStateSerializer

/**
 * Navigation 3 multi-back-stack state holder preserving each top-level tab's navigation
 * history and saveable state across tab switches, configuration changes, and process death.
 */
@Composable
fun rememberNavigationState(
    startRoute: NavKey,
    topLevelRoutes: Set<NavKey>
): NavigationState {
    val topLevelRoute = rememberSerializable(
        startRoute,
        topLevelRoutes,
        serializer = MutableStateSerializer(NavKeySerializer())
    ) {
        mutableStateOf(startRoute)
    }

    val backStacks = topLevelRoutes.associateWith { key -> rememberNavBackStack(key) }

    return remember(startRoute, topLevelRoutes) {
        NavigationState(
            startRoute = startRoute,
            topLevelRoute = topLevelRoute,
            backStacks = backStacks
        )
    }
}

class NavigationState(
    val startRoute: NavKey,
    topLevelRoute: MutableState<NavKey>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>
) {
    var topLevelRoute: NavKey by topLevelRoute

    val currentKey: NavKey?
        get() = backStacks[topLevelRoute]?.lastOrNull()

    val isOnTopLevelRoot: Boolean
        get() = currentKey == topLevelRoute

    @Composable
    fun toDecoratedEntries(
        entryProvider: (NavKey) -> NavEntry<NavKey>
    ): List<NavEntry<NavKey>> {
        val decoratedEntries = backStacks.mapValues { (topKey, stack) ->
            key(topKey) {
                val decorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator<NavKey>(),
                    rememberViewModelStoreNavEntryDecorator<NavKey>()
                )
                rememberDecoratedNavEntries(
                    backStack = stack,
                    entryDecorators = decorators,
                    entryProvider = entryProvider
                )
            }
        }

        val combined = getTopLevelRoutesInUse()
            .flatMap { decoratedEntries[it] ?: emptyList() }

        // Keep the latest occurrence of any contentKey so NavDisplay never receives duplicate keys
        val seenKeys = HashSet<Any>(combined.size)
        val deduplicatedReversed = ArrayList<NavEntry<NavKey>>(combined.size)
        for (i in combined.lastIndex downTo 0) {
            val entry = combined[i]
            if (seenKeys.add(entry.contentKey)) {
                deduplicatedReversed.add(entry)
            }
        }
        deduplicatedReversed.reverse()
        return deduplicatedReversed
    }

    private fun getTopLevelRoutesInUse(): List<NavKey> = if (topLevelRoute == startRoute) {
        listOf(startRoute)
    } else {
        listOf(startRoute, topLevelRoute)
    }
}

class Navigator(val state: NavigationState) {
    /**
     * Navigates to [route].
     * - If [route] is a top-level tab and is already selected, pops its stack back to its root.
     * - If [route] is a top-level tab and not selected, switches to it preserving its stack.
     * - If [route] is a secondary route, pushes it onto the active tab's stack without duplicates.
     */
    fun navigate(route: NavKey) {
        if (route in state.backStacks.keys) {
            if (state.topLevelRoute == route) {
                popStackToRoot(route)
            } else {
                state.topLevelRoute = route
            }
        } else {
            val activeStack = state.backStacks[state.topLevelRoute] ?: return
            if (activeStack.lastOrNull() != route) {
                activeStack.removeAll { it == route }
                activeStack.add(route)
            }
        }
    }

    /**
     * Switches to a top-level tab, popping to its root if already selected.
     * Returns `true` if the user was ALREADY on that tab's root (useful for scroll-to-top).
     */
    fun selectTab(route: NavKey): Boolean {
        if (route !in state.backStacks.keys) {
            navigate(route)
            return false
        }
        val wasAlreadyAtRoot = state.topLevelRoute == route &&
            (state.backStacks[route]?.size ?: 0) <= 1
        navigate(route)
        return wasAlreadyAtRoot
    }

    fun navigateToRoot(route: NavKey) {
        if (route in state.backStacks.keys) {
            state.topLevelRoute = route
            popStackToRoot(route)
        } else {
            navigate(route)
        }
    }

    fun goBack(): Boolean {
        val currentStack = state.backStacks[state.topLevelRoute] ?: return false
        val currentRoute = currentStack.lastOrNull()
        return if (currentRoute == state.topLevelRoute || currentStack.size <= 1) {
            if (state.topLevelRoute != state.startRoute) {
                state.topLevelRoute = state.startRoute
                true
            } else {
                false
            }
        } else {
            currentStack.removeLastOrNull()
            true
        }
    }

    private fun popStackToRoot(topLevelKey: NavKey) {
        val stack = state.backStacks[topLevelKey] ?: return
        while (stack.size > 1) {
            stack.removeLastOrNull()
        }
    }
}
