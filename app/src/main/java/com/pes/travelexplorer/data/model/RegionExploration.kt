package com.pes.travelexplorer.data.model

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TravelStatus {
    const val VISITED = "VISITED"
    const val PLANNED = "PLANNED"
    const val WANT_TO_VISIT = "WANT_TO_VISIT"
}

/** The identifier used for tracking, reviews and places of a region. */
fun AdministrativeDivision.regionKey(): String? = id ?: code ?: isoCode ?: name

/** PlaceDB adds a "Division not recorded" bucket for settlements without a region. */
fun List<AdministrativeDivision>.realRegions(): List<AdministrativeDivision> =
    filter { it.unassigned != true && !it.name.isNullOrBlank() && it.regionKey() != null }

// Union Territories as classified by ISO 3166-2:IN. PlaceDB does not return a division type.
private val indianUnionTerritories =
    setOf("IN-AN", "IN-CH", "IN-DH", "IN-DL", "IN-JK", "IN-LA", "IN-LD", "IN-PY")

/** Division type to display. Falls back to a neutral label rather than guessing. */
fun regionTypeLabel(countryCode: String, division: AdministrativeDivision): String {
    val iso = division.isoCode?.uppercase(Locale.ROOT)
    return when {
        countryCode.equals("IN", ignoreCase = true) && iso != null ->
            if (iso in indianUnionTerritories) "Union Territory" else "State"
        !division.type.isNullOrBlank() -> division.type
        else -> "State / province"
    }
}

object PlaceCategory {
    val all = listOf("City", "Attraction", "Beach", "Monument", "Nature", "Historical Site", "Other")
}

object RegionValidation {
    const val MAX_NAME = 100
    const val MAX_TEXT = 2000

    /** Case and spacing differences do not make a new place. */
    fun nameKey(name: String): String =
        name.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    /** Blank is allowed; otherwise a real yyyy-MM-dd date that is not after [today]. */
    fun dateError(date: String, today: String): String? {
        if (date.isBlank()) return null
        val format = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        val position = ParsePosition(0)
        val parsed: Date? = if (date.length == 10) format.parse(date, position) else null
        return when {
            parsed == null || position.index != date.length -> "Use the format YYYY-MM-DD."
            date > today -> "The visit date cannot be in the future."
            else -> null
        }
    }

    fun placeError(name: String, category: String, date: String, rating: Int, today: String): String? = when {
        name.isBlank() -> "Enter the place name."
        name.trim().length > MAX_NAME -> "Keep the name under $MAX_NAME characters."
        category !in PlaceCategory.all -> "Choose a category."
        rating !in 0..5 -> "Rating must be between 1 and 5 stars."
        else -> dateError(date, today)
    }

    fun reviewError(rating: Int, text: String, tips: String): String? = when {
        rating !in 1..5 -> "Choose a rating from 1 to 5 stars."
        text.isBlank() -> "Write about your experience."
        text.length > MAX_TEXT || tips.length > MAX_TEXT -> "Keep each field under $MAX_TEXT characters."
        else -> null
    }
}

/** A tracked region: (alpha-2 country, status). */
data class TrackedRegion(val countryCode: String, val regionId: String, val status: String)

data class CountryRegionProgress(val countryCode: String, val visited: Int, val planned: Int, val wanted: Int)

data class ExplorationSummary(
    val countriesVisited: Set<String>,
    val countriesPlanned: Set<String>,
    val regionsVisited: Int,
    val regionsPlanned: Int,
    val perCountry: List<CountryRegionProgress>
)

/**
 * All codes are alpha-2. A country counts as visited when the journal has it or one of its
 * regions is visited; planned when not visited and it has a planned region or a planned trip.
 * Region counts come from region tracking only, never from trips.
 */
fun summarizeExploration(
    regions: List<TrackedRegion>,
    journalCountries: Set<String>,
    tripCountries: Set<String>
): ExplorationSummary {
    val perCountry = regions.groupBy { it.countryCode }.map { (code, list) ->
        CountryRegionProgress(
            code,
            list.count { it.status == TravelStatus.VISITED },
            list.count { it.status == TravelStatus.PLANNED },
            list.count { it.status == TravelStatus.WANT_TO_VISIT }
        )
    }.sortedWith(compareByDescending<CountryRegionProgress> { it.visited }.thenBy { it.countryCode })
    val visited = journalCountries + perCountry.filter { it.visited > 0 }.map { it.countryCode }
    val planned = (tripCountries + perCountry.filter { it.planned > 0 }.map { it.countryCode }) - visited
    return ExplorationSummary(visited, planned, perCountry.sumOf { it.visited }, perCountry.sumOf { it.planned }, perCountry)
}
