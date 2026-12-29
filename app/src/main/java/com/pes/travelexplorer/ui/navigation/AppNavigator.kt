package com.pes.travelexplorer.ui.navigation

import android.util.Log
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController

/** How the app moves between screens. Every screen goes through here, so all follow the same rules. */
internal class AppNavigator(private val controller: NavHostController) {

    /** Only the screen on top may navigate: not one that is closing, and not twice for a double tap. */
    private fun isOnTop(screen: NavBackStackEntry) = controller.currentBackStackEntry?.id == screen.id

    /** Opens [route] from [from]. */
    fun open(from: NavBackStackEntry, route: String) {
        if (!isOnTop(from)) return
        try {
            controller.navigate(route)
        } catch (e: IllegalArgumentException) {
            // No screen matches, which happens when a name or id in the route is empty.
            Log.e("AppNavigator", "Cannot open $route", e)
        }
    }

    /** Opens [route] on top of the open screen, for a tap outside the app such as a phone notification. */
    fun openFromOutside(route: String) {
        try {
            controller.navigate(route) { launchSingleTop = true }
        } catch (e: IllegalArgumentException) {
            Log.e("AppNavigator", "Cannot open $route", e)
        }
    }

    /** Closes [screen], unless it is the only one, which would leave the app blank. */
    fun close(screen: NavBackStackEntry): Boolean =
        isOnTop(screen) && controller.previousBackStackEntry != null && controller.popBackStack()

    /** Back on the first screen leaves the app. */
    fun isFirstScreen(): Boolean =
        controller.currentBackStackEntry != null && controller.previousBackStackEntry == null

    /** The tab the open screen was reached from. */
    fun selectedTab(): String = selectedTab(TOP_LEVEL_ROUTES.filter(::isOnBackStack))

    private fun isOnBackStack(route: String): Boolean = try {
        controller.getBackStackEntry(route)
        true
    } catch (_: IllegalArgumentException) {
        false
    }

    /** A tap on the bottom bar. Tapping the open tab again returns to its first screen. */
    fun selectTab(route: String) {
        if (route == selectedTab()) controller.popBackStack(route, inclusive = false) else showTab(route)
    }

    /** Switches to a tab, which reopens on the screen it was left on. */
    fun showTab(route: String) {
        controller.navigate(route) {
            // Home stays underneath, so Back from any tab ends there.
            popUpTo(HOME_ROUTE) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    /**
     * Makes [route] the only screen, for signing in and out. Nothing of the previous account
     * stays behind: neither the open screens nor the ones the tabs remember.
     */
    fun resetTo(route: String) {
        TOP_LEVEL_ROUTES.filter { it != HOME_ROUTE }.forEach { controller.clearBackStack(it) }
        // Home's remembered screens are kept without Home itself, so clearBackStack cannot
        // remove them. Brought back here, they are removed with everything else below.
        controller.navigate(HOME_ROUTE) { restoreState = true }
        controller.navigate(route) {
            popUpTo(controller.graph.id) { inclusive = true }
        }
    }
}
