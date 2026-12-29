package com.pes.travelexplorer.ui.navigation

import java.net.URLEncoder

/** The first screen of the app, which stays underneath every other tab. */
internal const val HOME_ROUTE = "explore"

/** The bottom bar's tabs, in the order shown. */
internal val TOP_LEVEL_ROUTES = listOf(HOME_ROUTE, "community", "wishlist", "trips", "journal")

private val AUTH_ROUTES = setOf("welcome", "login", "register", "forgot", "email_verification", "set_password", "create_profile")

/** Signing in or setting up an account; nothing else may open on top of these. */
internal fun isAuthRoute(route: String?): Boolean = route in AUTH_ROUTES

/** Signing in and full-screen forms have no bottom bar. */
internal fun showsBottomBar(route: String?): Boolean =
    route != null && route !in AUTH_ROUTES && !route.startsWith("trip_form") && !route.startsWith("country_explorer")

/** @param tabsOnBackStack the tabs whose first screen is open or underneath the open screen */
internal fun selectedTab(tabsOnBackStack: Collection<String>): String =
    TOP_LEVEL_ROUTES.firstOrNull { it != HOME_ROUTE && it in tabsOnBackStack } ?: HOME_ROUTE

/**
 * [value] as one part of a route. The screen receives it back unchanged, whatever it contains,
 * so it must not be decoded again there.
 */
internal fun navArg(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

internal object Routes {
    fun country(code: String) = "country_details/${navArg(code)}"
    fun states(countryCode: String) = "states/${navArg(countryCode)}"
    fun cities(countryCode: String, admin1Id: String, stateName: String) =
        "cities/${navArg(countryCode)}/${navArg(admin1Id)}/${navArg(stateName)}"
    fun touristPlaces(cityName: String, latitude: Double, longitude: Double) =
        "tourist_places/${navArg(cityName)}/$latitude/$longitude"
    fun map(cityName: String, latitude: Double, longitude: Double, radiusMeters: Int, query: String) =
        "map/${navArg(cityName)}/$latitude/$longitude?radius=$radiusMeters&query=${navArg(query)}"
    fun region(countryCode: String, regionId: String) = "region/${navArg(countryCode)}/${navArg(regionId)}"
    fun post(postId: String) = "post_detail/${navArg(postId)}"
    fun review(reviewId: String) = "review/${navArg(reviewId)}"
    fun user(uid: String) = "user_profile/${navArg(uid)}"
    fun newTrip(countryCode: String) = "trip_form?countryCode=${navArg(countryCode)}"
    fun editTrip(tripId: Int) = "trip_form?tripId=$tripId"
}
