package com.pes.travelexplorer.data.push

import com.pes.travelexplorer.data.model.NotificationType
import com.pes.travelexplorer.data.model.SocialNotification
import com.pes.travelexplorer.data.model.notificationMessage
import com.pes.travelexplorer.data.model.notificationRoute

/**
 * The data a push carries. These are the fields of the in-app notification document it stands
 * for, under the same names, so both describe one event.
 */
object PushKeys {
    const val NOTIFICATION_ID = "notificationId"
    const val RECIPIENT_UID = "recipientUid"
    const val TYPE = "type"
    const val RELATED_ID = "relatedId"
    const val ACTOR_NAME = "actorName"

    val ALL = listOf(NOTIFICATION_ID, RECIPIENT_UID, TYPE, RELATED_ID, ACTOR_NAME)
}

private val KNOWN_TYPES = setOf(
    NotificationType.FRIEND_REQUEST, NotificationType.FRIEND_ACCEPT,
    NotificationType.POST_LIKE, NotificationType.POST_COMMENT, NotificationType.POST_REPLY,
    NotificationType.REVIEW_LIKE, NotificationType.REVIEW_COMMENT, NotificationType.REVIEW_REPLY
)

/** A push as shown on the phone. */
data class PushMessage(
    /** Pushes with the same key are the same event, and are shown once. */
    val key: String,
    /** The account it is for; blank when the sender did not say. */
    val recipientUid: String,
    val notificationId: String,
    val title: String,
    val text: String,
    /** The screen a tap opens; null opens the app where it was left. */
    val route: String?
)

/**
 * @param data the push's data fields, named as in [PushKeys]
 * @param title the sender's own title and [body], used only for a push that is not one of the
 *   app's events (a test message from the Firebase console)
 * @param messageId identifies the push when it carries no notification id
 * @return null when there is nothing to show
 */
fun pushMessage(data: Map<String, String>, title: String?, body: String?, messageId: String?): PushMessage? {
    val type = data[PushKeys.TYPE].orEmpty()
    val notificationId = data[PushKeys.NOTIFICATION_ID].orEmpty()
    val event = SocialNotification(
        notificationId = notificationId,
        type = type,
        relatedId = data[PushKeys.RELATED_ID].orEmpty(),
        actorName = data[PushKeys.ACTOR_NAME].orEmpty().trim().take(MAX_NAME_LENGTH)
    )
    val known = type in KNOWN_TYPES
    val text = if (known) notificationMessage(event) else body?.trim().orEmpty()
    val shownTitle = if (known) pushTitle(type) else title?.trim().orEmpty()
    if (text.isEmpty() && shownTitle.isEmpty()) return null
    val key = notificationId.ifBlank { messageId.orEmpty() }.ifBlank { "$shownTitle|$text" }
    return PushMessage(
        key = key,
        recipientUid = data[PushKeys.RECIPIENT_UID].orEmpty(),
        notificationId = notificationId,
        title = shownTitle.ifEmpty { DEFAULT_TITLE },
        text = text,
        route = if (known) notificationRoute(event) else null
    )
}

private fun pushTitle(type: String): String = when (type) {
    NotificationType.FRIEND_REQUEST -> "New friend request"
    NotificationType.FRIEND_ACCEPT -> "Friend request accepted"
    NotificationType.POST_LIKE, NotificationType.REVIEW_LIKE -> "New like"
    NotificationType.POST_COMMENT, NotificationType.REVIEW_COMMENT -> "New comment"
    else -> "New reply"
}

/**
 * Only the account a push is for sees it. A push that names nobody is shown to whoever is
 * signed in, and nothing is shown to a signed-out phone.
 */
fun isForAccount(push: PushMessage, signedInUid: String?): Boolean =
    signedInUid != null && (push.recipientUid.isBlank() || push.recipientUid == signedInUid)

/**
 * Remembers that [key] was shown.
 * @param shown the keys shown so far, oldest first
 * @return the keys to remember from now on, or null if [key] was already shown
 */
fun rememberShown(shown: List<String>, key: String, limit: Int = REMEMBERED_PUSHES): List<String>? =
    if (key in shown) null else (shown + key).takeLast(limit)

/** A tapped phone notification, waiting to be opened. */
data class PushLink(val route: String, val recipientUid: String, val notificationId: String)

/**
 * @param extras what the tapped notification carried, named as in [PushKeys]
 * @return null if the tap leads to no particular screen
 */
fun pushLink(extras: Map<String, String>): PushLink? {
    val push = pushMessage(extras, null, null, null) ?: return null
    return push.route?.let { PushLink(it, push.recipientUid, push.notificationId) }
}

/** Whether a tapped notification may open its screen for the account now signed in. */
fun opensFor(link: PushLink, signedInUid: String?, emailVerified: Boolean): Boolean =
    signedInUid != null && emailVerified && (link.recipientUid.isBlank() || link.recipientUid == signedInUid)

private const val DEFAULT_TITLE = "Travel Explorer"
private const val MAX_NAME_LENGTH = 60
private const val REMEMBERED_PUSHES = 50
