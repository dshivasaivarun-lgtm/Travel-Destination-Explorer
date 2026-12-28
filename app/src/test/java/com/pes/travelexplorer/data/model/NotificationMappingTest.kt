package com.pes.travelexplorer.data.model

import com.google.firebase.firestore.util.CustomClassMapper
import com.google.firebase.firestore.util.Logger
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationMappingTest {

    /** The rules accept exactly these keys, so the stored names matter. */
    @Test
    fun storedFieldNamesMatchTheRules() {
        val stored = CustomClassMapper.convertToPlainJavaTypes(SocialNotification()) as Map<*, *>
        assertEquals(
            setOf(
                "notificationId", "recipientUid", "actorUid", "actorName", "actorAvatarEmoji",
                "type", "relatedId", "createdAt", "isRead"
            ),
            stored.keys
        )
    }

    /** Older app versions stored the flag as "read", and marking one read added "isRead". */
    @Test
    fun olderDocumentsStillLoad() {
        // The mapper warns that "read" is unused; android.util.Log does not exist in unit tests.
        Logger.setLogLevel(Logger.Level.NONE)

        fun load(vararg flags: Pair<String, Any>) = CustomClassMapper.convertToCustomClass(
            mapOf("notificationId" to "n", "actorName" to "Bob", *flags),
            SocialNotification::class.java,
            null
        )

        assertEquals("Bob", load("read" to false).actorName)
        assertEquals(false, load("read" to false).isRead)
        assertEquals(true, load("read" to false, "isRead" to true).isRead)
        assertEquals(true, load("isRead" to true).isRead)
    }
}
