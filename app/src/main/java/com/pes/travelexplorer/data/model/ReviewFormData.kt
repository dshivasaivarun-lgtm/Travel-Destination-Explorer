package com.pes.travelexplorer.data.model

/** What the review form is editing. A null [reviewId] means a new review. */
data class ReviewFormData(
    val reviewId: String? = null,
    val rating: Int = 0,
    val title: String = "",
    val text: String = "",
    val recommendations: ReviewRecommendations = ReviewRecommendations()
) {
    val isEditing: Boolean get() = reviewId != null

    val ratingError: String? get() = if (rating !in 1..5) "Choose a rating from 1 to 5 stars." else null

    val titleError: String? get() = if (title.isBlank()) "Add a title." else null

    val textError: String?
        get() = when {
            text.trim().length < MIN_TEXT -> "Write at least $MIN_TEXT characters."
            text.length > MAX_TEXT -> "Keep your review within $MAX_TEXT characters."
            else -> null
        }

    /** The same check the repository applies before writing. */
    val recommendationError: String? get() = recommendations.prepared().validationError()

    val isValid: Boolean
        get() = ratingError == null && titleError == null && textError == null && recommendationError == null

    companion object {
        const val MIN_TEXT = 10
        const val MAX_TEXT = 500

        fun from(review: DestinationReview) = ReviewFormData(
            reviewId = review.reviewId,
            rating = review.rating,
            title = review.title,
            text = review.reviewText,
            recommendations = review.recommendations
        )
    }
}
