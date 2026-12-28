package com.pes.travelexplorer.data.model

import com.google.firebase.firestore.util.CustomClassMapper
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
}
