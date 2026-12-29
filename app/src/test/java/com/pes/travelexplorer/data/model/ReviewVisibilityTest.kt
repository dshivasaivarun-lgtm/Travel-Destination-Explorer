package com.pes.travelexplorer.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewVisibilityTest {

    @Test
    fun onlyPublicAccountsExpectPublicReviews() {
        assertEquals("PUBLIC", ReviewVisibility.expectedFor("PUBLIC"))
        assertEquals("PRIVATE", ReviewVisibility.expectedFor("FRIENDS"))
        assertEquals("PRIVATE", ReviewVisibility.expectedFor("PRIVATE"))
        assertEquals("PRIVATE", ReviewVisibility.expectedFor(""))
    }

    @Test
    fun privateAccountWithStalePublicReviewIsRepaired() {
        val stored = mapOf("a" to "PUBLIC", "b" to "PRIVATE", "c" to null)
        // A missing value (legacy review) is backfilled, so "c" is repaired too.
        val repair = ReviewVisibility.idsNeedingRepair("PRIVATE", stored).toSet()
        assertEquals(setOf("a", "c"), repair)
    }

    @Test
    fun publicAccountWithPrivateOrLegacyReviewsIsRepaired() {
        val stored = mapOf("a" to "PUBLIC", "b" to "PRIVATE", "c" to null)
        val repair = ReviewVisibility.idsNeedingRepair("PUBLIC", stored).toSet()
        assertEquals(setOf("b", "c"), repair)
    }

    @Test
    fun consistentReviewsNeedNoRepair() {
        assertTrue(ReviewVisibility.idsNeedingRepair("PUBLIC", mapOf("a" to "PUBLIC")).isEmpty())
        assertTrue(ReviewVisibility.idsNeedingRepair("FRIENDS", mapOf("a" to "PRIVATE")).isEmpty())
    }
}
