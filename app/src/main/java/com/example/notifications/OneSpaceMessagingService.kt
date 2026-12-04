package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

object OneSpaceNotificationHelper {
    const val CHANNEL_MESSAGES = "onespace_messages"
    const val CHANNEL_CALLS = "onespace_calls"
    const val CHANNEL_ADMIN = "onespace_admin"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_MESSAGES,
                context.getString(R.string.notification_channel_messages_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_CALLS,
                context.getString(R.string.notification_channel_calls_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            },
            NotificationChannel(
                CHANNEL_ADMIN,
                context.getString(R.string.notification_channel_admin_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun showNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        hideSensitivePreview: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannels(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayBody = if (hideSensitivePreview) {
            "OneSpace — Private update received"
        } else {
            body
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(displayBody)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(
                if (channelId == CHANNEL_CALLS) NotificationCompat.PRIORITY_MAX
                else NotificationCompat.PRIORITY_HIGH
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        }
    }
}

class OneSpaceMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data["type"] ?: "message"
        val channel = when (type) {
            "call_audio", "call_video" -> OneSpaceNotificationHelper.CHANNEL_CALLS
            "registration_request", "download_request", "download_decision", "account_decision" ->
                OneSpaceNotificationHelper.CHANNEL_ADMIN
            else -> OneSpaceNotificationHelper.CHANNEL_MESSAGES
        }
        val title = message.data["title"] ?: message.notification?.title ?: "OneSpace"
        val body = message.data["body"] ?: message.notification?.body ?: "New private activity"
        OneSpaceNotificationHelper.showNotification(
            context = applicationContext,
            channelId = channel,
            notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            title = title,
            body = body,
            hideSensitivePreview = true
        )
    }

    override fun onNewToken(token: String) {
        // Token is synced to /users/{uid}/private/info by Auth/Chat repository when user is signed in
    }
}
