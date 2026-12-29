package com.pes.travelexplorer.ui.navigation

import com.pes.travelexplorer.data.model.SocialNotification
import com.pes.travelexplorer.data.model.notificationRoute
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavRulesTest {

    /** What a screen receives: the route's last part, with each %XX decoded once. */
    private fun received(route: String) = URI("app://x/" + route.substringAfterLast('/')).path.removePrefix("/")

    @Test
    fun anyNameArrivesUnchanged() {
        listOf("New Delhi", "50% off", "a+b", "Baden-Württemberg", "São Paulo", "a/b?c#d&e=f", "100%25", " x ").forEach {
            assertEquals(it, received("p/${navArg(it)}"))
            assertEquals("still one part: $it", 2, "p/${navArg(it)}".split('/').size)
        }
    }

    @Test
    fun routesKeepTheirShapeWithAwkwardNames() {
        assertEquals("cities/IN/TN/Tamil%20Nadu", Routes.cities("IN", "TN", "Tamil Nadu"))
        assertEquals(4, Routes.cities("IN", "T/N", "A/B").split('/').size)
        assertEquals("tourist_places/New%20Delhi/28.6/77.2", Routes.touristPlaces("New Delhi", 28.6, 77.2))
        assertEquals(
            "map/Goa/15.3/-74.1?radius=5000&query=50%25%20off%20%26%20more",
            Routes.map("Goa", 15.3, -74.1, 5000, "50% off & more")
        )
        assertEquals("region/IN/IN-TN", Routes.region("IN", "IN-TN"))
        assertEquals("trip_form?countryCode=IND", Routes.newTrip("IND"))
        assertEquals("trip_form?tripId=7", Routes.editTrip(7))
    }

    @Test
    fun aNotificationOpensTheSameScreenAsATap() {
        val id = "uid_tourist_overview_New Delhi"
        assertEquals(Routes.review(id), notificationRoute(SocialNotification(type = "REVIEW_COMMENT", relatedId = id)))
        assertEquals(Routes.post("p1"), notificationRoute(SocialNotification(type = "POST_REPLY", relatedId = "p1")))
    }

    @Test
    fun theBottomBarIsHiddenWhileSigningInAndInFullScreenForms() {
        listOf("explore", "community", "profile", "post_detail/{postId}", "country_details/{countryCode}?openReview={openReview}")
            .forEach { assertTrue(it, showsBottomBar(it)) }
        listOf(
            null, "login", "register", "forgot", "email_verification", "set_password", "create_profile",
            "trip_form?tripId={tripId}&countryCode={countryCode}", "country_explorer/{countryCode}/{countryName}"
        ).forEach { assertFalse("$it", showsBottomBar(it)) }
    }

    @Test
    fun theTabOfTheOpenScreenIsTheOneItWasReachedFrom() {
        assertEquals("explore", selectedTab(listOf("explore")))
        assertEquals("wishlist", selectedTab(listOf("explore", "wishlist")))
        assertEquals("explore", selectedTab(emptyList()))
    }
}
