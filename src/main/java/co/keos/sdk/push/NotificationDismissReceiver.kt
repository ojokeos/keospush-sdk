package co.keos.sdk.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import co.keos.sdk.push.events.NotificationEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationDismissReceiver : BroadcastReceiver() {

    private val TAG = "NtfyDismissReceiver"

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) {
            Log.w(TAG, "onReceive: Context or Intent is null.")
            return
        }

        val androidNotificationId = intent.getIntExtra("notification_id", -1)
        val ntfyIdString = intent.getStringExtra("ntfy_id_string") // Ntfy ID for cleanup

        Log.d(TAG, "Notification dismissed. Android ID: $androidNotificationId, Ntfy ID: $ntfyIdString")

        val eventDataMap = mutableMapOf<String, String>().apply {
            put("android_notification_id", androidNotificationId.toString())
            ntfyIdString?.let { put("ntfy_id_string", it) }
            // Add any other original RemoteMessage.data that was passed to the deleteIntent
            // You might have custom fields you want to log on dismissal
            intent.extras?.keySet()?.forEach { key ->
                if (!listOf("notification_id", "ntfy_id_string").contains(key)) {
                    intent.extras?.get(key)?.toString()?.let { value ->
                        put(key, value)
                    }
                }
            }
        }

        CoroutineScope(Dispatchers.IO).launch {
            // NEW: Cleanup stored notification data on dismissal
            if (!ntfyIdString.isNullOrBlank()) {
                KeosPush.getInstance().notificationDataStore.removeNotificationData(ntfyIdString)
                Log.d(TAG, "Removed stored notification data for ID: $ntfyIdString on dismissal.")
            }

            Log.d(TAG, "Dispatching NotificationDismissed event: $eventDataMap")
            KeosPush.getInstance().eventManager.dispatchEvent(
                NotificationEvent.NotificationDismissed(eventDataMap)
            )
        }
    }
}