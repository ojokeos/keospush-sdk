package co.keos.sdk.push.service

import android.content.Intent
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import co.keos.sdk.push.KeosPush
import co.keos.sdk.push.NotificationHandlerActivity
import co.keos.sdk.push.events.NotificationEvent

class KeosPushMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("KeosPush", "Refreshed FCM token: $token")

        try {
            val keosPush = KeosPush.getInstance()
//            TODO: register new token when there is one
//            keosPush.registerFCMToken()
            keosPush.eventManager.dispatchEvent(NotificationEvent.TokenRefresh(token))
        } catch (e: IllegalStateException) {
            Log.e("KeosPush", "KeosPush not initialized", e)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.d("KeosPush", "From: ${remoteMessage.from}")
        Log.d("[MESSAGE EVENT LOG]", "Data: ${remoteMessage.data}")

        try {
            val keosPush = KeosPush.getInstance()
            val notificationId = remoteMessage.messageId ?: System.currentTimeMillis().toString()

            // Prepare intent
            val intent = Intent(this, NotificationHandlerActivity::class.java).apply {
                putExtra("notification_id", notificationId)
                remoteMessage.data.forEach { (key, value) -> putExtra(key, value) }
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }

            // Show notification
            keosPush.notificationManager.showNotification(
                notificationId = notificationId,
                // Prioritize RemoteMessage notification title, then data "title", else empty string
                title = remoteMessage.notification?.title ?: remoteMessage.data["title"] ?: "",
                message = remoteMessage.notification?.body ?: remoteMessage.data["message"] ?: "",
                intent = intent,
                data = remoteMessage.data,
                remoteMessage = remoteMessage
            )

        } catch (e: Exception) {
            Log.e("KeosPush", "Error handling message", e)
        }
    }
}