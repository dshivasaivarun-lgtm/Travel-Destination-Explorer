package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationRulesTest {

    @Test
    fun emptyRecommendationsAreValidAndHaveNoEntries() {
        val empty = ReviewRecommendations()
        assertNull(empty.prepared().validationError())
        assertFalse(empty.prepared().hasAny)
    }

    @Test
    fun blankEntriesAreDroppedAndTextIsTrimmed() {
        val recs = ReviewRecommendations(
            stays = listOf(StayRecommendation(name = "  Hotel Sun  ", type = "Hotel"), StayRecommendation()),
            tips = listOf(TravelTip(tip = "   "), TravelTip(tip = " Carry cash ")),
        ).prepared()
        assertEquals(1, recs.stays.size)
        assertEquals("Hotel Sun", recs.stays[0].name)
        assertEquals(1, recs.tips.size)
        assertEquals("Carry cash", recs.tips[0].tip)
        assertNull(recs.validationError())
    }

    @Test
    fun partialEntryWithoutNameIsRejected() {
        val recs = ReviewRecommendations(
            restaurants = listOf(RestaurantRecommendation(cuisine = "Thai"))
        ).prepared()
        assertNotNull(recs.validationError())
    }

    @Test
    fun tooManyEntriesAreRejected() {
        val stays = (1..RecommendationLimits.MAX_ENTRIES + 1).map { StayRecommendation(name = "Place $it") }
        assertNotNull(ReviewRecommendations(stays = stays).prepared().validationError())
    }

    @Test
    fun overlongFieldsAreRejected() {
        val longName = "x".repeat(RecommendationLimits.NAME + 1)
        assertNotNull(ReviewRecommendations(stays = listOf(StayRecommendation(name = longName))).validationError())
        val longTip = "x".repeat(RecommendationLimits.TIP + 1)
        assertNotNull(ReviewRecommendations(tips = listOf(TravelTip(tip = longTip))).validationError())
    }

    @Test
    fun ratingsOutsideZeroToFiveAreRejected() {
        assertNotNull(ReviewRecommendations(stays = listOf(StayRecommendation(name = "A", rating = 6))).validationError())
        assertNotNull(ReviewRecommendations(restaurants = listOf(RestaurantRecommendation(name = "B", rating = -1))).validationError())
        assertNull(ReviewRecommendations(stays = listOf(StayRecommendation(name = "A", rating = 0))).validationError())
    }

    @Test
    fun unknownAccommodationTypeIsRejected() {
        assertNotNull(ReviewRecommendations(stays = listOf(StayRecommendation(name = "A", type = "Castle"))).validationError())
        assertTrue(RecommendationLimits.STAY_TYPES.contains("Homestay"))
    }
}
