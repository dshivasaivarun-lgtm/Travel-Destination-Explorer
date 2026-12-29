package com.pes.travelexplorer.data.model

import java.net.URLEncoder

object NotificationType {
    const val FRIEND_REQUEST = "FRIEND_REQUEST"
    const val FRIEND_ACCEPT = "FRIEND_ACCEPT"
    const val POST_LIKE = "POST_LIKE"
    const val POST_COMMENT = "POST_COMMENT"
    const val POST_REPLY = "POST_REPLY"
    const val REVIEW_LIKE = "REVIEW_LIKE"
    const val REVIEW_COMMENT = "REVIEW_COMMENT"
    const val REVIEW_REPLY = "REVIEW_REPLY"

    /** Each of these is about one comment, so none stands for another. */
    val COMMENTS = setOf(POST_COMMENT, POST_REPLY, REVIEW_COMMENT, REVIEW_REPLY)
}

/**
 * One id per real action, so repeating the action cannot add a second notification.
 * firestore.rules builds the same ids and refuses any other.
 */
object NotificationIds {
    fun friendRequest(actorUid: String, requestCreatedAt: Long) =
        "${NotificationType.FRIEND_REQUEST}_${actorUid}_$requestCreatedAt"

    fun friendAccept(actorUid: String, requestCreatedAt: Long) =
        "${NotificationType.FRIEND_ACCEPT}_${actorUid}_$requestCreatedAt"

    fun postLike(actorUid: String, postId: String) = "${NotificationType.POST_LIKE}_${actorUid}_$postId"

    /** @param type one of [NotificationType.COMMENTS] */
    fun comment(type: String, commentId: String) = "${type}_$commentId"

    fun reviewLike(actorUid: String, reviewId: String) = "${NotificationType.REVIEW_LIKE}_${actorUid}_$reviewId"
}

/** One row in the list. [ids] are all the stored notifications it stands for. */
data class NotificationItem(
    val notification: SocialNotification,
    val ids: List<String>,
    val isRead: Boolean
)

/**
 * Newest first, with repeats of the same like or friend event shown once (older app versions
 * could store several). Every comment stays separate.
 */
fun groupNotifications(all: List<SocialNotification>): List<NotificationItem> =
    all.distinctBy { it.notificationId }
        .sortedByDescending { it.createdAt }
        .groupBy {
            if (it.type in NotificationType.COMMENTS || it.actorUid.isBlank()) it.notificationId
            else "${it.type}|${it.actorUid}|${it.relatedId}"
        }
        .values
        .map { same -> NotificationItem(same.first(), same.map { it.notificationId }, same.all { it.isRead }) }

fun notificationMessage(notification: SocialNotification): String {
    val name = notification.actorName.ifBlank { "A traveler" }
    return when (notification.type) {
        NotificationType.FRIEND_REQUEST -> "$name sent you a friend request."
        NotificationType.FRIEND_ACCEPT -> "$name accepted your friend request."
        NotificationType.POST_LIKE -> "$name liked your post."
        NotificationType.POST_COMMENT -> "$name commented on your post."
        NotificationType.POST_REPLY -> "$name replied to your comment on a post."
        NotificationType.REVIEW_LIKE -> "$name liked your review."
        NotificationType.REVIEW_COMMENT -> "$name commented on your review."
        NotificationType.REVIEW_REPLY -> "$name replied to your comment on a review."
        else -> "You have a new notification from $name."
    }
}

/** The screen a notification opens, or null if there is nowhere to go. */
fun notificationRoute(notification: SocialNotification): String? {
    val id = notification.relatedId.takeIf { it.isNotBlank() }
        ?.let { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    return when (notification.type) {
        NotificationType.FRIEND_REQUEST -> "friend_requests"
        NotificationType.FRIEND_ACCEPT -> "friends"
        NotificationType.POST_LIKE, NotificationType.POST_COMMENT, NotificationType.POST_REPLY -> id?.let { "post_detail/$it" }
        NotificationType.REVIEW_LIKE, NotificationType.REVIEW_COMMENT, NotificationType.REVIEW_REPLY -> id?.let { "review/$it" }
        else -> null
    }
}
