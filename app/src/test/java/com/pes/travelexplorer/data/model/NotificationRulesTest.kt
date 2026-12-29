package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationRulesTest {

    private fun n(id: String, type: String, actor: String = "bob", related: String = "p1", at: Long = 1, read: Boolean = false) =
        SocialNotification(notificationId = id, actorUid = actor, actorName = "Bob", type = type, relatedId = related, createdAt = at, isRead = read)

    @Test
    fun repeatedLikesShowOnceAndKeepEveryId() {
        val items = groupNotifications(
            listOf(n("a", NotificationType.POST_LIKE, at = 1, read = true), n("b", NotificationType.POST_LIKE, at = 2))
        )
        assertEquals(1, items.size)
        assertEquals("b", items[0].notification.notificationId)
        assertEquals(listOf("b", "a"), items[0].ids)
        assertEquals(false, items[0].isRead)
    }

    @Test
    fun commentsPeopleAndTargetsStaySeparate() {
        val items = groupNotifications(
            listOf(
                n("c1", NotificationType.POST_COMMENT, at = 1),
                n("c2", NotificationType.POST_COMMENT, at = 2),
                n("l1", NotificationType.POST_LIKE, at = 3),
                n("l2", NotificationType.POST_LIKE, actor = "carol", at = 4),
                n("l3", NotificationType.POST_LIKE, related = "p2", at = 5),
                n("l3", NotificationType.POST_LIKE, related = "p2", at = 5)
            )
        )
        assertEquals(listOf("l3", "l2", "l1", "c2", "c1"), items.map { it.notification.notificationId })
    }

    @Test
    fun everyTypeHasItsOwnMessage() {
        assertEquals("Bob liked your review.", notificationMessage(n("x", NotificationType.REVIEW_LIKE)))
        val messages = listOf("FRIEND_REQUEST", "FRIEND_ACCEPT", "POST_LIKE", "POST_COMMENT", "POST_REPLY", "REVIEW_LIKE", "REVIEW_COMMENT", "REVIEW_REPLY")
            .map { notificationMessage(n("x", it)) }
        assertEquals(8, messages.toSet().size)
    }

    @Test
    fun severalRepliesByOnePersonStaySeparate() {
        val items = groupNotifications(NotificationType.COMMENTS.flatMap { listOf(n("${it}_1", it), n("${it}_2", it)) })
        assertEquals(8, items.size)
    }

    @Test
    fun everyTypeOpensTheRightScreen() {
        assertEquals("friend_requests", notificationRoute(n("x", "FRIEND_REQUEST")))
        assertEquals("friends", notificationRoute(n("x", "FRIEND_ACCEPT")))
        assertEquals("post_detail/p1", notificationRoute(n("x", "POST_LIKE")))
        assertEquals("post_detail/p1", notificationRoute(n("x", "POST_COMMENT")))
        assertEquals(
            "review/uid_tourist_overview_New%20Delhi",
            notificationRoute(n("x", "REVIEW_LIKE", related = "uid_tourist_overview_New Delhi"))
        )
        assertEquals("post_detail/p1", notificationRoute(n("x", "POST_REPLY")))
        assertEquals("review/r1", notificationRoute(n("x", "REVIEW_COMMENT", related = "r1")))
        assertEquals("review/r1", notificationRoute(n("x", "REVIEW_REPLY", related = "r1")))
        assertNull(notificationRoute(n("x", "REVIEW_LIKE", related = "")))
        assertNull(notificationRoute(n("x", "SOMETHING_ELSE")))
    }

    @Test
    fun idsAreTheSameForTheSameAction() {
        assertEquals(NotificationIds.postLike("bob", "p1"), NotificationIds.postLike("bob", "p1"))
        assertEquals("POST_COMMENT_c9", NotificationIds.comment(NotificationType.POST_COMMENT, "c9"))
        assertEquals("FRIEND_REQUEST_bob_5", NotificationIds.friendRequest("bob", 5))
    }
}
