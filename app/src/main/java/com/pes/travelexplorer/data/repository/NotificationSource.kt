package com.pes.travelexplorer.data.repository

import com.pes.travelexplorer.data.model.SocialNotification
import kotlinx.coroutines.flow.Flow

/** [fromCache] is true while the list is the saved copy and the server has not confirmed it. */
data class NotificationSnapshot(val items: List<SocialNotification>, val fromCache: Boolean = false)

/** What the notification screen and badge need. Every call names the account it is about. */
interface NotificationSource {
    fun observeNotifications(uid: String): Flow<NotificationSnapshot>
    fun observeUnreadNotifications(uid: String): Flow<List<SocialNotification>>

    /** Reads from the server only, so it fails when offline. */
    suspend fun refreshNotifications(uid: String): Result<NotificationSnapshot>
    suspend fun markNotificationsRead(uid: String, ids: List<String>): Result<Unit>
    suspend fun markAllNotificationsRead(uid: String): Result<Unit>
    suspend fun deleteNotifications(uid: String, ids: List<String>): Result<Unit>
}
