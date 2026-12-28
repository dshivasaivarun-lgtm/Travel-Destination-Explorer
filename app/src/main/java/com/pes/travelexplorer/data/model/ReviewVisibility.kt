package com.pes.travelexplorer.data.model

/**
 * A review's stored authorVisibility mirrors its author's account visibility.
 * PUBLIC only for PUBLIC accounts; every other account value means PRIVATE.
 */
object ReviewVisibility {

    fun expectedFor(accountVisibility: String): String =
        if (accountVisibility == ProfileVisibility.PUBLIC) ProfileVisibility.PUBLIC else ProfileVisibility.PRIVATE

    /**
     * Review ids whose stored value differs from the expected one. A missing value (null)
     * counts as a mismatch, so legacy reviews are backfilled.
     */
    fun idsNeedingRepair(accountVisibility: String, storedByReviewId: Map<String, String?>): List<String> {
        val expected = expectedFor(accountVisibility)
        return storedByReviewId.filterValues { it != expected }.keys.toList()
    }
}
