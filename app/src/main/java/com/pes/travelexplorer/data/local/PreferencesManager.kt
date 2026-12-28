package com.pes.travelexplorer.data.local

import android.content.Context

class PreferencesManager(context: Context) {

    private val preferences = context.getSharedPreferences(
        "travel_explorer_preferences",
        Context.MODE_PRIVATE
    )

    // Save currency
    fun saveCurrency(currency: String) {
        preferences.edit()
            .putString("preferred_currency", currency)
            .apply()
    }

    // Get saved currency
    fun getCurrency(): String {
        return preferences.getString("preferred_currency", "INR") ?: "INR"
    }

    // Save dark mode
    fun saveDarkMode(enabled: Boolean) {
        preferences.edit()
            .putBoolean("dark_mode", enabled)
            .apply()
    }

    // Get dark mode
    fun isDarkModeEnabled(): Boolean {
        return preferences.getBoolean("dark_mode", false)
    }

    fun saveRegion(region: String) {
        preferences.edit().putString("explore_region", region).apply()
    }

    fun getRegion(): String = preferences.getString("explore_region", "All") ?: "All"

    fun saveExploreMode(mode: String) {
        preferences.edit().putString("explore_mode", mode).apply()
    }

    fun getExploreMode(): String = preferences.getString("explore_mode", "World") ?: "World"

    /** The Country Explorer selection as alpha-2, or "" for none. */
    fun saveExplorerCountry(countryCode: String) {
        preferences.edit().putString("explorer_country", countryCode).apply()
    }

    fun getExplorerCountry(): String = preferences.getString("explorer_country", "") ?: ""

    fun addRecentlyViewed(cca3: String) {
        if (cca3.isBlank()) return
        val current = getRecentlyViewed().toMutableList()
        current.remove(cca3)
        current.add(0, cca3)
        val trimmed = current.take(10).joinToString(",")
        preferences.edit().putString("recently_viewed", trimmed).apply()
    }

    fun getRecentlyViewed(): List<String> {
        val raw = preferences.getString("recently_viewed", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(",").map { it.trim() }.filter { it.isNotBlank() }
    }
}
