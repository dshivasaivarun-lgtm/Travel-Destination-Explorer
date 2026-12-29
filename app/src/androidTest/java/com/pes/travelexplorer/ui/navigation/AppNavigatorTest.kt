package com.pes.travelexplorer.ui.navigation

import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** The navigation rules on a real back stack, with empty screens. */
class AppNavigatorTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var controller: NavHostController
    private lateinit var nav: AppNavigator

    private fun start(first: String = HOME_ROUTE) {
        compose.setContent {
            controller = rememberNavController()
            nav = remember { AppNavigator(controller) }
            NavHost(controller, startDestination = first) {
                (TOP_LEVEL_ROUTES + listOf("login", "profile", "friends", "country_details/{countryCode}")).forEach { route ->
                    composable(route) { Text(route) }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun <T> act(block: () -> T): T = compose.runOnUiThread(block).also { compose.waitForIdle() }
    private fun top() = controller.currentBackStackEntry!!
    private fun route() = controller.currentDestination?.route
    private fun open(route: String) = act { nav.open(top(), route) }

    @Test
    fun backFromATabEndsAtHomeAlsoAfterSigningIn() {
        start("login")
        act { nav.resetTo(HOME_ROUTE) }
        act { nav.selectTab("community") }
        act { nav.selectTab("wishlist") }
        act { controller.popBackStack() }
        assertEquals(HOME_ROUTE, route())
        assertTrue(act { nav.isFirstScreen() })
    }

    @Test
    fun aTabReopensWhereItWasLeftAndATapOnItReturnsToItsStart() {
        start()
        act { nav.selectTab("community") }
        open("friends")
        act { nav.selectTab("wishlist") }
        act { nav.selectTab("community") }
        assertEquals("friends", route())
        act { nav.selectTab("community") }
        assertEquals("community", route())
    }

    @Test
    fun theSelectedTabIsTheOneTheScreenWasReachedFrom() {
        start()
        open("profile")
        assertEquals(HOME_ROUTE, act { nav.selectedTab() })
        act { nav.selectTab("wishlist") }
        open(Routes.country("IND"))
        assertEquals("wishlist", act { nav.selectedTab() })
    }

    @Test
    fun aDoubleTapOpensOneScreen() {
        start()
        val home = top()
        act { nav.open(home, "profile"); nav.open(home, "profile") }
        act { controller.popBackStack() }
        assertEquals(HOME_ROUTE, route())
    }

    @Test
    fun aDoubleTapOnBackClosesOneScreenAndNeverTheLast() {
        start()
        val home = top()
        open("profile")
        open("friends")
        val friends = top()
        act { nav.close(friends); nav.close(friends) }
        assertEquals("profile", route())
        assertFalse(act { nav.close(home) })
        act { controller.popBackStack() }
        assertFalse(act { nav.close(top()) })
        assertEquals(HOME_ROUTE, route())
    }

    @Test
    fun aRouteWithAnEmptyNameDoesNotCrash() {
        start()
        open(Routes.country(""))
        assertEquals(HOME_ROUTE, route())
    }

    @Test
    fun signingOutLeavesNothingBehind() {
        start()
        open(Routes.country("IND"))
        act { nav.selectTab("community") }
        open("friends")
        act { nav.selectTab("wishlist") }
        open("profile")
        act { nav.resetTo("login") }
        assertEquals("login", route())
        assertTrue(act { nav.isFirstScreen() })

        act { nav.resetTo(HOME_ROUTE) }
        assertTrue(act { nav.isFirstScreen() })
        act { nav.selectTab("community") }
        assertEquals("community", route())
        act { nav.selectTab(HOME_ROUTE) }
        assertEquals(HOME_ROUTE, route())
        act { nav.selectTab("wishlist") }
        assertEquals("wishlist", route())
    }
}
