package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Firestore rules themselves are tested against the emulator (rules-tests/privacy.test.mjs). */
class PostPrivacyTest {

    @Test
    fun everyAudienceCanBeChosenWithEveryProfileVisibility() {
        for (profile in listOf("PUBLIC", "PRIVATE", "FRIENDS")) {
            for (audience in PostAudience.all) {
                // The post keeps its own choice; the profile setting plays no part.
                val post = SocialPost(visibility = audience)
                assertEquals("$profile account, $audience post", audience, post.visibility)
            }
        }
        assertEquals(listOf("PUBLIC", "FRIENDS", "PRIVATE"), PostAudience.all)
    }

    @Test
    fun listedVisibilitiesDependOnlyOnTheRelationship() {
        assertNull(PostAudience.listable(isOwnPosts = true, isFriend = false))
        assertEquals(listOf("PUBLIC", "FRIENDS"), PostAudience.listable(isOwnPosts = false, isFriend = true))
        assertEquals(listOf("PUBLIC"), PostAudience.listable(isOwnPosts = false, isFriend = false))
    }

    @Test
    fun composerStartsOnAnOlderFriendsOnlyChoice() {
        assertEquals("FRIENDS", PostAudience.preselected(mapOf("postVisibility" to false)))
        assertEquals("PUBLIC", PostAudience.preselected(mapOf("postVisibility" to true)))
        assertEquals("PUBLIC", PostAudience.preselected(mapOf("isPublicProfile" to false)))
    }

    @Test
    fun legacyFriendsProfileIsPrivate() {
        assertEquals("PUBLIC", normalizedProfileVisibility("PUBLIC"))
        assertEquals("PRIVATE", normalizedProfileVisibility("PRIVATE"))
        assertEquals("PRIVATE", normalizedProfileVisibility("FRIENDS"))
        assertEquals("PRIVATE", normalizedProfileVisibility(""))
    }

    @Test
    fun onlyStrangersToAPrivateAccountGetTheLimitedProfile() {
        assertTrue(isLimitedProfile("PRIVATE", isFriend = false, isSelf = false))
        assertTrue(isLimitedProfile("FRIENDS", isFriend = false, isSelf = false))
        assertFalse(isLimitedProfile("PRIVATE", isFriend = true, isSelf = false))
        assertFalse(isLimitedProfile("PRIVATE", isFriend = false, isSelf = true))
        assertFalse(isLimitedProfile("PUBLIC", isFriend = false, isSelf = false))
    }
}
