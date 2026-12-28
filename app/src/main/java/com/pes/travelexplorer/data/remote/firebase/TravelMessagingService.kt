package com.pes.travelexplorer.data.remote.firebase

import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class TravelMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "TravelMessagingService"
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM token: $token")
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        Log.d(TAG, "FCM Message received from: ${message.from}")
        message.notification?.let {
            Log.d(TAG, "Notification Message Title: ${it.title}, Body: ${it.body}")
        }
    }
}
