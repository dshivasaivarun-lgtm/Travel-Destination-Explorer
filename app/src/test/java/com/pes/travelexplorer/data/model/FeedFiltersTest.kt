package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFiltersTest {
    private fun review(id: String, type: String, name: String, rating: Int = 4) =
        DestinationReview(destinationId = id, destinationType = type, destinationName = name, rating = rating)

    @Test
    fun postsMatchByDestinationOrCountry() {
        val post = SocialPost(destinationName = "Goa", country = "India", content = "Paris is nicer")
        assertTrue(post.matchesDestination(" goa "))
        assertTrue(post.matchesDestination("IND"))
        assertTrue(post.matchesDestination(""))
        assertFalse(post.matchesDestination("paris"))
    }

    @Test
    fun reviewCountryComesFromTheDestinationId() {
        assertEquals("India", review("IND", "COUNTRY", "India").countryName())
        assertEquals("France", review("state_overview_FR", "STATE", "Regions of FR").countryName())
        assertEquals("India", review("city_overview_IN_KA", "CITY", "Cities in Karnataka").countryName())
        // Attractions and older ids do not record one, and it is not guessed.
        assertNull(review("tourist_overview_Paris", "ATTRACTION", "Attractions in Paris").countryName())
        assertNull(review("paris", "CITY", "Paris").countryName())
        assertNull(review("", "", "").countryName())
    }

    @Test
    fun reviewsMatchByPlaceCountryAndRating() {
        val review = review("city_overview_IN_KA", "CITY", "Cities in Karnataka", rating = 4)
        assertTrue(review.matches("karnataka", 0))
        assertTrue(review.matches("india", 4))
        assertFalse(review.matches("", 5))
        assertFalse(review.matches("france", 0))
    }
}
