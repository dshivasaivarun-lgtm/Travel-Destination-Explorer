package com.pes.travelexplorer.data.remote.firebase

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.pes.travelexplorer.data.push.PushNotifier
import com.pes.travelexplorer.data.push.PushTokens
import com.pes.travelexplorer.data.push.pushMessage

/**
 * Receives pushes while the app is open, and data-only pushes also while it is closed.
 * The in-app notification list does not depend on this: it reads Firestore.
 */
class TravelMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        PushTokens.onNewToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val push = pushMessage(
            data = message.data,
            title = message.notification?.title,
            body = message.notification?.body,
            messageId = message.messageId
        ) ?: return
        PushNotifier.show(applicationContext, push, message.data)
    }
}
