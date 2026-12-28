package com.pes.travelexplorer.data.model

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewFormDataTest {

    private val valid = ReviewFormData(rating = 4, title = "Lovely", text = "A lovely long trip")

    private val full = ReviewRecommendations(
        stays = listOf(
            StayRecommendation("Sea View", "Hotel", "₹2000", 4, "Quiet"),
            StayRecommendation("Backpackers", "Hostel")
        ),
        restaurants = listOf(
            RestaurantRecommendation("Cafe One", "Goan", "₹500", 5, "Fish curry", "Busy"),
            RestaurantRecommendation("Cafe Two")
        ),
        tips = listOf(TravelTip("Go early", "Winter", "Bus", "₹100"), TravelTip("Carry water"))
    )

    @Test
    fun eachRequiredFieldHasItsOwnMessage() {
        assertTrue(valid.isValid)
        assertNotNull(valid.copy(rating = 0).ratingError)
        assertNotNull(valid.copy(title = "  ").titleError)
        assertNotNull(valid.copy(text = "short").textError)
        assertNotNull(valid.copy(text = "          ").textError)
        assertNotNull(valid.copy(text = "a".repeat(501)).textError)
        assertNull(valid.copy(text = "a".repeat(500)).textError)
    }

    @Test
    fun severalRecommendationsAreAccepted() {
        assertTrue(valid.copy(recommendations = full).isValid)
    }

    @Test
    fun entriesNeedTheirNameButBlankOnesAreIgnored() {
        val blank = ReviewRecommendations(stays = listOf(StayRecommendation()), tips = listOf(TravelTip()))
        assertTrue(valid.copy(recommendations = blank).isValid)
        val unnamed = ReviewRecommendations(restaurants = listOf(RestaurantRecommendation(cuisine = "Thai")))
        assertFalse(valid.copy(recommendations = unnamed).isValid)
    }

    @Test
    fun editingKeepsTheIdAndEveryRecommendationField() {
        val review = DestinationReview(
            reviewId = "uid_goa", rating = 3, title = "Good", reviewText = "Good beaches here",
            recommendations = full, authorVisibility = "PUBLIC"
        )
        val form = ReviewFormData.from(review)
        assertTrue(form.isEditing)
        assertEquals("uid_goa", form.reviewId)
        assertEquals(full, form.recommendations)
        // The form is kept through rotation as JSON.
        assertEquals(form, Gson().fromJson(Gson().toJson(form), ReviewFormData::class.java))
    }

    @Test
    fun anyChangeIsDetectedAsUnsaved() {
        val original = valid.copy(recommendations = full)
        assertEquals(original, original.copy())
        assertFalse(original == original.copy(rating = 5))
        assertFalse(original == original.copy(recommendations = full.copy(tips = full.tips.drop(1))))
    }
}
