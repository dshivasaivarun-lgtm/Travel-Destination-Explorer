package com.pes.travelexplorer.data.model

/**
 * Who can read one post. Chosen per post and independent of the author's profile visibility:
 * a private account may publish a public post, and a public account a friends-only one.
 */
object PostAudience {
    const val PUBLIC = "PUBLIC"
    const val FRIENDS = "FRIENDS"
    const val PRIVATE = "PRIVATE" // only the author

    val all = listOf(PUBLIC, FRIENDS, PRIVATE)

    /**
     * Audience the composer starts on. Accounts that once chose "friends only" as their default
     * (privacySettings.postVisibility == false) keep starting there.
     */
    fun preselected(privacySettings: Map<String, Boolean>): String =
        if (privacySettings["postVisibility"] == false) FRIENDS else PUBLIC

    /**
     * Visibility values to ask for when listing one author's posts, matching what the rules
     * allow. Null means no restriction (the author's own posts).
     */
    fun listable(isOwnPosts: Boolean, isFriend: Boolean): List<String>? = when {
        isOwnPosts -> null
        isFriend -> listOf(PUBLIC, FRIENDS)
        else -> listOf(PUBLIC)
    }
}

/** Profile visibility is only PUBLIC or PRIVATE. Legacy "FRIENDS" always behaved as PRIVATE. */
fun normalizedProfileVisibility(stored: String): String =
    if (stored == ProfileVisibility.PUBLIC) ProfileVisibility.PUBLIC else ProfileVisibility.PRIVATE

/** True when a viewer can only see the search-level details of an account. */
fun isLimitedProfile(visibility: String, isFriend: Boolean, isSelf: Boolean): Boolean =
    !isSelf && !isFriend && normalizedProfileVisibility(visibility) == ProfileVisibility.PRIVATE
