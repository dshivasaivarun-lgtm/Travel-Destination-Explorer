package com.pes.travelexplorer.data.model

/** Limits shared by the review form, the repository and (as list sizes) the Firestore rules. */
object RecommendationLimits {
    const val MAX_ENTRIES = 5
    const val NAME = 80
    const val PRICE = 40
    const val CUISINE = 60
    const val DISH = 80
    const val DESCRIPTION = 400
    const val TIP = 400
    const val BEST_TIME = 80
    const val TRANSPORT = 300
    const val EXPENSES = 200
    val STAY_TYPES = listOf("Hotel", "Hostel", "Resort", "Homestay", "Other")
}

/** True if any recommendation entry exists. */
val ReviewRecommendations.hasAny: Boolean
    get() = stays.isNotEmpty() || restaurants.isNotEmpty() || tips.isNotEmpty()

/**
 * Trims text and drops entries that carry no information at all (no text and no rating).
 * Entries with partial data are kept so [validationError] can ask for what is missing.
 */
fun ReviewRecommendations.prepared(): ReviewRecommendations = ReviewRecommendations(
    stays = stays.map {
        it.copy(
            name = it.name.trim(),
            type = it.type.trim().ifBlank { "Other" },
            priceRange = it.priceRange.trim(),
            description = it.description.trim()
        )
    }.filter { it.name.isNotEmpty() || it.priceRange.isNotEmpty() || it.description.isNotEmpty() || it.rating > 0 },
    restaurants = restaurants.map {
        it.copy(
            name = it.name.trim(),
            cuisine = it.cuisine.trim(),
            priceRange = it.priceRange.trim(),
            recommendedDish = it.recommendedDish.trim(),
            description = it.description.trim()
        )
    }.filter {
        it.name.isNotEmpty() || it.cuisine.isNotEmpty() || it.priceRange.isNotEmpty() ||
            it.recommendedDish.isNotEmpty() || it.description.isNotEmpty() || it.rating > 0
    },
    tips = tips.map {
        it.copy(
            tip = it.tip.trim(),
            bestTime = it.bestTime.trim(),
            transport = it.transport.trim(),
            expenses = it.expenses.trim()
        )
    }.filter { it.tip.isNotEmpty() || it.bestTime.isNotEmpty() || it.transport.isNotEmpty() || it.expenses.isNotEmpty() }
)

/** Returns a user-facing message for the first problem found, or null if the (prepared) value is valid. */
fun ReviewRecommendations.validationError(): String? {
    if (stays.size > RecommendationLimits.MAX_ENTRIES) return "You can add up to ${RecommendationLimits.MAX_ENTRIES} places stayed."
    if (restaurants.size > RecommendationLimits.MAX_ENTRIES) return "You can add up to ${RecommendationLimits.MAX_ENTRIES} restaurants."
    if (tips.size > RecommendationLimits.MAX_ENTRIES) return "You can add up to ${RecommendationLimits.MAX_ENTRIES} travel tips."

    for (s in stays) {
        if (s.name.isBlank()) return "Each place you stayed needs a name."
        if (s.name.length > RecommendationLimits.NAME) return "Place names must be ${RecommendationLimits.NAME} characters or fewer."
        if (s.type !in RecommendationLimits.STAY_TYPES) return "Choose a valid accommodation type."
        if (s.priceRange.length > RecommendationLimits.PRICE) return "Price ranges must be ${RecommendationLimits.PRICE} characters or fewer."
        if (s.description.length > RecommendationLimits.DESCRIPTION) return "Stay descriptions must be ${RecommendationLimits.DESCRIPTION} characters or fewer."
        if (s.rating !in 0..5) return "Ratings must be between 1 and 5 stars."
    }
    for (r in restaurants) {
        if (r.name.isBlank()) return "Each restaurant you visited needs a name."
        if (r.name.length > RecommendationLimits.NAME) return "Restaurant names must be ${RecommendationLimits.NAME} characters or fewer."
        if (r.cuisine.length > RecommendationLimits.CUISINE) return "Cuisine must be ${RecommendationLimits.CUISINE} characters or fewer."
        if (r.priceRange.length > RecommendationLimits.PRICE) return "Price ranges must be ${RecommendationLimits.PRICE} characters or fewer."
        if (r.recommendedDish.length > RecommendationLimits.DISH) return "Dish names must be ${RecommendationLimits.DISH} characters or fewer."
        if (r.description.length > RecommendationLimits.DESCRIPTION) return "Restaurant descriptions must be ${RecommendationLimits.DESCRIPTION} characters or fewer."
        if (r.rating !in 0..5) return "Ratings must be between 1 and 5 stars."
    }
    for (t in tips) {
        if (t.tip.isBlank()) return "Each travel tip needs text."
        if (t.tip.length > RecommendationLimits.TIP) return "Tips must be ${RecommendationLimits.TIP} characters or fewer."
        if (t.bestTime.length > RecommendationLimits.BEST_TIME) return "Best-time notes must be ${RecommendationLimits.BEST_TIME} characters or fewer."
        if (t.transport.length > RecommendationLimits.TRANSPORT) return "Transport notes must be ${RecommendationLimits.TRANSPORT} characters or fewer."
        if (t.expenses.length > RecommendationLimits.EXPENSES) return "Expense notes must be ${RecommendationLimits.EXPENSES} characters or fewer."
    }
    return null
}
