package com.pes.travelexplorer.data.push

import com.pes.travelexplorer.data.model.NotificationType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PushRulesTest {

    private fun data(type: String, relatedId: String = "", id: String = "n1", actor: String = "Asha", to: String = "me") = mapOf(
        PushKeys.NOTIFICATION_ID to id,
        PushKeys.RECIPIENT_UID to to,
        PushKeys.TYPE to type,
        PushKeys.RELATED_ID to relatedId,
        PushKeys.ACTOR_NAME to actor
    )

    @Test
    fun everyEventHasTextAndTheScreenItsListRowOpens() {
        val expected = mapOf(
            NotificationType.FRIEND_REQUEST to ("Asha sent you a friend request." to "friend_requests"),
            NotificationType.FRIEND_ACCEPT to ("Asha accepted your friend request." to "friends"),
            NotificationType.POST_LIKE to ("Asha liked your post." to "post_detail/x1"),
            NotificationType.POST_COMMENT to ("Asha commented on your post." to "post_detail/x1"),
            NotificationType.POST_REPLY to ("Asha replied to your comment on a post." to "post_detail/x1"),
            NotificationType.REVIEW_LIKE to ("Asha liked your review." to "review/x1"),
            NotificationType.REVIEW_COMMENT to ("Asha commented on your review." to "review/x1"),
            NotificationType.REVIEW_REPLY to ("Asha replied to your comment on a review." to "review/x1")
        )
        expected.forEach { (type, textAndRoute) ->
            val push = pushMessage(data(type, "x1"), null, null, "m1")
            assertNotNull(type, push)
            assertEquals(type, textAndRoute.first, push!!.text)
            assertEquals(type, textAndRoute.second, push.route)
            assertTrue(type, push.title.isNotBlank())
        }
    }

    @Test
    fun anEventIgnoresTextTheSenderAdded() {
        val push = pushMessage(data(NotificationType.POST_LIKE, "x1"), "Win a prize", "Tap here", "m1")!!
        assertEquals("Asha liked your post.", push.text)
        assertEquals("New like", push.title)
    }

    @Test
    fun aMissingNameStillReadsWell() {
        val push = pushMessage(data(NotificationType.POST_LIKE, "x1", actor = ""), null, null, "m1")!!
        assertEquals("A traveler liked your post.", push.text)
    }

    @Test
    fun theSameEventHasTheSameKeyHoweverOftenItIsDelivered() {
        val first = pushMessage(data(NotificationType.POST_LIKE, "x1", id = "POST_LIKE_a_x1"), null, null, "m1")!!
        val again = pushMessage(data(NotificationType.POST_LIKE, "x1", id = "POST_LIKE_a_x1"), null, null, "m2")!!
        assertEquals("POST_LIKE_a_x1", first.key)
        assertEquals(first.key, again.key)
    }

    @Test
    fun aConsoleTestMessageShowsItsOwnTextAndOpensNoScreen() {
        val push = pushMessage(emptyMap(), "Hello", "A test", "m1")!!
        assertEquals("Hello", push.title)
        assertEquals("A test", push.text)
        assertEquals("m1", push.key)
        assertNull(push.route)
    }

    @Test
    fun nothingToShowGivesNoPush() {
        assertNull(pushMessage(emptyMap(), null, null, "m1"))
        assertNull(pushMessage(mapOf(PushKeys.TYPE to "SOMETHING_ELSE"), " ", "", "m1"))
    }

    @Test
    fun anEventWithoutItsPostOpensTheAppOnly() {
        val push = pushMessage(data(NotificationType.POST_COMMENT, relatedId = ""), null, null, "m1")!!
        assertNull(push.route)
        assertNull(pushLink(data(NotificationType.POST_COMMENT, relatedId = "")))
    }

    @Test
    fun idsAreEncodedInTheRoute() {
        assertEquals("post_detail/a%2Fb%20c", pushMessage(data(NotificationType.POST_LIKE, "a/b c"), null, null, null)!!.route)
    }

    @Test
    fun onlyTheAccountItIsForSeesAPush() {
        val push = pushMessage(data(NotificationType.POST_LIKE, "x1", to = "me"), null, null, "m1")!!
        assertTrue(isForAccount(push, "me"))
        assertFalse(isForAccount(push, "someone-else"))
        assertFalse(isForAccount(push, null))
        val unnamed = pushMessage(emptyMap(), "Hello", "A test", "m1")!!
        assertTrue(isForAccount(unnamed, "me"))
        assertFalse(isForAccount(unnamed, null))
    }

    @Test
    fun aRepeatedPushIsNotShownAgain() {
        val afterFirst = rememberShown(emptyList(), "a")
        assertEquals(listOf("a"), afterFirst)
        assertNull(rememberShown(afterFirst!!, "a"))
        assertEquals(listOf("a", "b"), rememberShown(afterFirst, "b"))
    }

    @Test
    fun onlyTheLatestPushesAreRemembered() {
        assertEquals(listOf("b", "c", "d"), rememberShown(listOf("a", "b", "c"), "d", limit = 3))
    }

    @Test
    fun aTapOpensItsScreenOnlyForItsVerifiedAccount() {
        val link = pushLink(data(NotificationType.FRIEND_REQUEST, to = "me", id = "n9"))!!
        assertEquals(PushLink("friend_requests", "me", "n9"), link)
        assertTrue(opensFor(link, "me", emailVerified = true))
        assertFalse(opensFor(link, "me", emailVerified = false))
        assertFalse(opensFor(link, "someone-else", emailVerified = true))
        assertFalse(opensFor(link, null, emailVerified = false))
    }

    @Test
    fun aTapWithNothingRecognisedOpensNoScreen() {
        assertNull(pushLink(emptyMap()))
        assertNull(pushLink(mapOf(PushKeys.TYPE to "SOMETHING_ELSE", PushKeys.RELATED_ID to "x1")))
    }
}
