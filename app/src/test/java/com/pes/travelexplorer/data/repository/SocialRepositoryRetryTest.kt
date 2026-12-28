package com.pes.travelexplorer.data.repository

import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * Tests the retry decision by Firestore code name. FirebaseFirestoreException.Code cannot be
 * initialised in JVM unit tests (Android SparseArray is a stub), so codes are passed as names.
 */
class SocialRepositoryRetryTest {

    @Test
    fun transientFirestoreErrorsAreRetried() {
        assertTrue(SocialRepository.isTransientCode("UNAVAILABLE"))
        assertTrue(SocialRepository.isTransientCode("DEADLINE_EXCEEDED"))
        assertTrue(SocialRepository.isTransientCode("ABORTED"))
    }

    @Test
    fun networkIoErrorsAreRetried() {
        assertTrue(SocialRepository.isTransient(IOException("timeout")))
    }

    @Test
    fun permissionAndInvalidDataErrorsAreNotRetried() {
        assertFalse(SocialRepository.isTransientCode("PERMISSION_DENIED"))
        assertFalse(SocialRepository.isTransientCode("INVALID_ARGUMENT"))
        assertFalse(SocialRepository.isTransientCode("NOT_FOUND"))
    }

    @Test
    fun cancellationIsNotRetried() {
        assertFalse(SocialRepository.isTransient(CancellationException("cancelled")))
    }
}
