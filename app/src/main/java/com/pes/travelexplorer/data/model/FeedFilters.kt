package com.pes.travelexplorer.data.model

import com.pes.travelexplorer.data.repository.CountryCatalog

// Filters over items already loaded, so typing a search costs no Firestore reads.

private fun contains(query: String, vararg fields: String): Boolean {
    val text = query.trim()
    return text.isEmpty() || fields.any { it.contains(text, ignoreCase = true) }
}

fun SocialPost.matchesDestination(query: String): Boolean = contains(query, destinationName, country)

/** [minRating] 0 means any rating. */
fun DestinationReview.matches(query: String, minRating: Int): Boolean =
    rating >= minRating && contains(query, destinationName, countryName().orEmpty())

private val overviewId = Regex("(?:state|city)_overview_([A-Za-z]{2})(?:_.*)?")

/**
 * The country a review belongs to, or null when the review does not record it. Reviews store no
 * country of their own; it is read from the destination id where that contains one.
 */
fun DestinationReview.countryName(): String? = when (destinationType) {
    "COUNTRY" -> CountryCatalog.find(destinationId)?.names?.common
    else -> overviewId.matchEntire(destinationId)?.let { match ->
        CountryCatalog.countries.firstOrNull { it.codes?.alpha2.equals(match.groupValues[1], ignoreCase = true) }
            ?.names?.common
    }
}
