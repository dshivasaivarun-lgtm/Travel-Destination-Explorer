package com.pes.travelexplorer.data.model

import com.google.firebase.firestore.PropertyName
object ProfileVisibility {
    const val PUBLIC = "PUBLIC"
    const val FRIENDS = "FRIENDS"
    const val PRIVATE = "PRIVATE"
}

object FriendshipStatus {
    const val NOT_FRIENDS = "NOT_FRIENDS"
    const val REQUEST_SENT = "REQUEST_SENT"
    const val REQUEST_RECEIVED = "REQUEST_RECEIVED"
    const val FRIENDS = "FRIENDS"
    const val BLOCKED = "BLOCKED"
}

data class UserProfile(
    val uid: String = "",
    val displayName: String = "",
    val username: String = "",
    val usernameLowercase: String = "",
    val bio: String = "",
    val homeCity: String = "",
    val profileImageUrl: String = "",
    val avatarEmoji: String = "🌍",
    val travelInterests: List<String> = emptyList(),
    val travelStyle: String = "",
    val visibility: String = ProfileVisibility.PUBLIC,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val visitedCount: Int = 0,
    val statesCount: Int = 0,
    val friendCount: Int = 0,
    val postCount: Int = 0,
    val reviewCount: Int = 0,
    val privacySettings: Map<String, Boolean> = mapOf("isPublicProfile" to true)
) {
    fun safeAvatarEmoji(): String = avatarEmoji.ifBlank { "🌍" }
}

data class FriendRequest(
    val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderAvatarEmoji: String = "🌍",
    val receiverUid: String = "",
    val status: String = "PENDING", // PENDING, ACCEPTED, REJECTED, CANCELED
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class SocialPost(
    val postId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarEmoji: String = "🌍",
    val content: String = "",
    val destinationName: String = "",
    val country: String = "",
    val visibility: String = "PUBLIC", // PUBLIC, FRIENDS, PRIVATE
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val likeCount: Int = 0,
    val commentCount: Int = 0
)

data class PostComment(
    val commentId: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarEmoji: String = "🌍",
    val text: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    // Replies only: the first comment of the thread, and the comment being answered.
    val parentId: String = "",
    val replyToId: String = ""
)

/** What a comment is on. */
enum class CommentsOn(val collection: String) { Post("posts"), Review("reviews") }

/** A first comment and its replies, oldest first. [first] is null if it was deleted or is hidden. */
data class CommentThread(val id: String, val first: PostComment?, val replies: List<PostComment>)

fun commentThreads(comments: List<PostComment>): List<CommentThread> =
    comments.sortedBy { it.createdAt }
        .groupBy { it.parentId.ifBlank { it.commentId } }
        .map { (id, thread) ->
            val (first, replies) = thread.partition { it.parentId.isBlank() }
            CommentThread(id, first.firstOrNull(), replies)
        }

data class DestinationReview(
    val reviewId: String = "",
    val destinationId: String = "",
    val entityId: String = "",
    val destinationType: String = "COUNTRY", // COUNTRY, STATE, CITY, ATTRACTION
    val entityType: String = "COUNTRY",
    val destinationName: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorAvatarEmoji: String = "🌍",
    val rating: Int = 5,
    val title: String = "",
    val reviewText: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val likeCount: Int = 0,
    val commentCount: Int = 0,
    // PUBLIC or PRIVATE (author + accepted friends). Mirrors the author's account
    // visibility; kept in sync by SocialRepository. Missing on legacy reviews,
    // which default to PRIVATE so strangers cannot read them until backfilled.
    val authorVisibility: String = ProfileVisibility.PRIVATE,
    // Personal travel recommendations. Stored inside the review document, so they
    // share its visibility, edits and deletion. Not verified endorsements.
    val recommendations: ReviewRecommendations = ReviewRecommendations()
)

data class ReviewRecommendations(
    val stays: List<StayRecommendation> = emptyList(),
    val restaurants: List<RestaurantRecommendation> = emptyList(),
    val tips: List<TravelTip> = emptyList()
)

data class StayRecommendation(
    val name: String = "",
    val type: String = "Hotel",
    val priceRange: String = "",
    val rating: Int = 0, // 0 = not rated, otherwise 1..5
    val description: String = ""
)

data class RestaurantRecommendation(
    val name: String = "",
    val cuisine: String = "",
    val priceRange: String = "",
    val rating: Int = 0, // 0 = not rated, otherwise 1..5
    val recommendedDish: String = "",
    val description: String = ""
)

data class TravelTip(
    val tip: String = "",
    val bestTime: String = "",
    val transport: String = "",
    val expenses: String = ""
)

data class SocialNotification(
    val notificationId: String = "",
    val recipientUid: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorAvatarEmoji: String = "🌍",
    val type: String = "", // one of NotificationType
    val relatedId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    // Without the names, Firestore would store this Kotlin "is" property as "read".
    @get:PropertyName("isRead")
    @field:PropertyName("isRead")
    val isRead: Boolean = false
)

data class UserReport(
    val reportId: String = "",
    val reporterUid: String = "",
    val targetType: String = "", // POST, REVIEW, USER
    val targetId: String = "",
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val status: String = "PENDING"
)
