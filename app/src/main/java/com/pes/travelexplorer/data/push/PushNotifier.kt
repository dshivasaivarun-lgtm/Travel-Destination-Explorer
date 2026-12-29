package com.pes.travelexplorer.data.push

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pes.travelexplorer.MainActivity
import com.pes.travelexplorer.R

/** Shows pushes in the phone's notification tray. */
object PushNotifier {
    /** Also named in AndroidManifest.xml, for pushes Android shows by itself. */
    const val CHANNEL_ID = "social"
    private const val TAG = "PushNotifier"

    /** Android 8+ shows nothing without a channel. Creating it again changes nothing. */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.push_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = context.getString(R.string.push_channel_description) }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** Whether the phone lets this app show notifications. */
    fun canShow(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** @return true if the notification was put in the tray */
    fun show(context: Context, push: PushMessage, data: Map<String, String>): Boolean {
        if (!isForAccount(push, PushTokens.signedInUid())) return false
        if (!canShow(context)) return false
        // A push delivered twice is shown once.
        if (!PushTokens.markShown(context, push.key)) return false
        ensureChannel(context)

        val open = Intent(context, MainActivity::class.java).apply {
            // Distinct per event, so one notification's tap never carries another's data.
            action = "com.pes.travelexplorer.OPEN_NOTIFICATION.${push.key}"
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            PushKeys.ALL.forEach { key -> data[key]?.let { putExtra(key, it) } }
        }
        val tap = PendingIntent.getActivity(
            context, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(push.title)
            .setContentText(push.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(push.text))
            .setContentIntent(tap)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        return try {
            // The key is the tag, so the same event would replace itself rather than stack.
            NotificationManagerCompat.from(context).notify(push.key, 0, notification)
            true
        } catch (e: SecurityException) {
            // Permission was withdrawn between the check and here.
            Log.w(TAG, "Notification not shown", e)
            false
        }
    }
}

/** A tapped phone notification the app has not opened yet. */
object PushLinks {
    val pending = kotlinx.coroutines.flow.MutableStateFlow<PushLink?>(null)

    /** Called with the intent that opened or re-opened the app. */
    fun onOpened(intent: Intent?) {
        val extras = intent?.extras ?: return
        val data = PushKeys.ALL.mapNotNull { key -> extras.getString(key)?.let { key to it } }.toMap()
        if (data.isEmpty()) return
        pushLink(data)?.let { pending.value = it }
        // Read once: turning the phone or returning to the app must not open the screen again.
        PushKeys.ALL.forEach { intent.removeExtra(it) }
    }
}
