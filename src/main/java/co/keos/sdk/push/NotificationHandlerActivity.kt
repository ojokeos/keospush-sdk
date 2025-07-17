package co.keos.sdk.push

import android.app.Activity
import android.content.Context // Make sure this is imported
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import com.google.gson.Gson
import co.keos.sdk.push.events.NotificationEvent
import co.keos.sdk.push.model.NtfyAction
import co.keos.sdk.push.storage.NotificationDataStore.StoredNotificationData

class NotificationHandlerActivity : Activity() {

    private val TAG = "NtfyHandlerActivity"
    private val gson = Gson()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "[NOTIFICATION HAS BEEN CLICKED] onCreate called.")
        Log.d(TAG, "Intent received in onCreate: ${intent?.extras?.keySet()?.joinToString(", ") { "$it=${intent.extras?.get(it)}" }}")

        handleNotificationIntent(intent)
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        Log.d(TAG, "[NOTIFICATION HAS BEEN CLICKED] onNewIntent called.")
        Log.d(TAG, "New Intent received in onNewIntent: ${intent?.extras?.keySet()?.joinToString(", ") { "$it=${intent.extras?.get(it)}" }}")
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) {
            Log.w(TAG, "handleNotificationIntent: Intent is null. Finishing activity.")
            finish()
            return
        }

        val androidNotificationId = intent.getIntExtra("notification_id", -1)
        val ntfyIdString = intent.getStringExtra("ntfy_id_string")
        val actionType = intent.getStringExtra("action_type")
        val actionLabel = intent.getStringExtra("action_label")
        val actionRequestCode = intent.getIntExtra("action_request_code", -1)

        // --- Retrieve stored notification data early ---
        val storedData: StoredNotificationData? = if (!ntfyIdString.isNullOrBlank()) {
            KeosPush.getInstance().notificationDataStore.retrieveNotificationData(ntfyIdString)
        } else {
            null
        }

        if (androidNotificationId == -1 || ntfyIdString.isNullOrBlank() || storedData == null) {
            Log.e(TAG, "handleNotificationIntent: Could not retrieve valid 'notification_id' or 'ntfy_id_string' or storedData. Skipping event dispatch and finishing.")

            val statusMessage = when {
                androidNotificationId == -1 -> "invalid_android_id"
                ntfyIdString.isNullOrBlank() -> "invalid_ntfy_id_string"
                storedData == null -> "no_stored_data_found"
                else -> "unknown_error"
            }

            // Fallback: Dispatch an event with available minimal info even if stored data is missing
            val fallbackEventDataMap = mutableMapOf<String, String>().apply {
                put("android_notification_id", androidNotificationId.toString())
                ntfyIdString?.let { put("ntfy_id_string", it) }
                actionType?.let { put("action_type", it) }
                actionLabel?.let { put("action_label", it) }
                if (actionRequestCode != -1) { put("action_request_code", actionRequestCode.toString()) }
                intent.extras?.keySet()?.forEach { key ->
                    if (!listOf("notification_id", "ntfy_id_string", "action_type", "action_label", "action_request_code", "android.remoteinput.resultsData").contains(key)) {
                        intent.extras?.get(key)?.toString()?.let { value -> put(key, value) }
                    }
                    // IMPORTANT: If you are copying other complex objects from intent.extras,
                    // you might need a more robust way than .toString()
                }
                put("data_retrieval_status", statusMessage)
            }
            KeosPush.getInstance().eventManager.dispatchEvent(
                NotificationEvent.NotificationClicked(fallbackEventDataMap)
            )
            Log.e(TAG, "Dispatching fallback NotificationClicked event with status: $statusMessage.")

            handleAction(actionType, null, storedData, this)
            KeosPush.getInstance().notificationManager.cancelNotification(androidNotificationId)
            finish()
            return
        }

        Log.d(TAG, "Retrieved stored data for Ntfy ID: $ntfyIdString: $storedData")

        val eventDataMap = mutableMapOf<String, String>()

        eventDataMap["android_notification_id"] = androidNotificationId.toString()
        eventDataMap["ntfy_id_string"] = storedData.ntfyIdString
        actionType?.let { eventDataMap["action_type"] = it }
        actionLabel?.let { eventDataMap["action_label"] = it }
        if (actionRequestCode != -1) {
            eventDataMap["action_request_code"] = actionRequestCode.toString()
        }

        storedData.title?.let { eventDataMap["ntfy_title"] = it }
        storedData.message?.let { eventDataMap["ntfy_message"] = it }
        storedData.topic?.let { eventDataMap["ntfy_topic"] = it }
        storedData.clickUrl?.let { eventDataMap["ntfy_click_url"] = it }
        storedData.priority?.let { eventDataMap["ntfy_priority"] = it.toString() }
        storedData.tags?.joinToString(",")?.let { eventDataMap["ntfy_tags"] = it }
        storedData.iconUrl?.let { eventDataMap["ntfy_icon_url"] = it }
        storedData.attachment?.url?.let { eventDataMap["ntfy_attachment_url"] = it }
        storedData.attachment?.contentType?.let { eventDataMap["ntfy_attachment_contentType"] = it }
        storedData.attachment?.name?.let { eventDataMap["ntfy_attachment_name"] = it }
        storedData.attachment?.size?.let { eventDataMap["ntfy_attachment_size"] = it.toString() }
        storedData.attachment?.checksum?.let { eventDataMap["ntfy_attachment_checksum"] = it } // This assumes checksum is in NtfyAttachment
        storedData.callNumber?.let { eventDataMap["ntfy_call_number"] = it }
        storedData.emailAddress?.let { eventDataMap["ntfy_email_address"] = it }
        storedData.expires?.let { eventDataMap["ntfy_expires"] = it.toString() }
        storedData.pollId?.let { eventDataMap["poll_id"] = it }
        storedData.contentType?.let { eventDataMap["ntfy_content_type"] = it }
        storedData.encoding?.let { eventDataMap["ntfy_encoding"] = it }

        storedData.remoteMessageData?.forEach { (key, value) ->
            if (!eventDataMap.containsKey(key) && !key.startsWith("ntfy_") && !key.startsWith("action_")) {
                eventDataMap[key] = value
            }
        }

        var clickedAction: NtfyAction? = null
        if (actionType != null && actionType != "default_ntfy_click" && actionType != "ntfy_click_url") {
            clickedAction = storedData.actions?.find { it.action == actionType && it.label == actionLabel }

            clickedAction?.method?.let { eventDataMap["action_method"] = it }
            clickedAction?.headers?.let { eventDataMap["action_headers"] = gson.toJson(it) }
            clickedAction?.body?.let { eventDataMap["action_body"] = it }
            clickedAction?.intent?.let { eventDataMap["action_broadcast_intent"] = it }
            clickedAction?.extras?.let { eventDataMap["action_broadcast_extras"] = gson.toJson(it) }
            clickedAction?.url?.let { eventDataMap["action_url"] = it }
        }

        Log.d(TAG, "Dispatching NotificationClicked event for Android ID: $androidNotificationId, Ntfy ID: $ntfyIdString, Action: $actionType")
        Log.d(TAG, "Event Data Map for backend: $eventDataMap")

        KeosPush.getInstance().eventManager.dispatchEvent(
            NotificationEvent.NotificationClicked(eventDataMap)
        )

        handleAction(actionType, clickedAction, storedData, this)

        KeosPush.getInstance().notificationDataStore.removeNotificationData(ntfyIdString)
        Log.d(TAG, "Removed stored notification data for ID: $ntfyIdString after click.")

        KeosPush.getInstance().notificationManager.cancelNotification(androidNotificationId)
        Log.d(TAG, "Cancelled notification with Android ID: $androidNotificationId")

        finish()
    }

    private fun handleAction(actionType: String?, clickedAction: NtfyAction?, storedData: StoredNotificationData?, context: Context) {
        val finalUrlToOpen = when (actionType) {
            "ntfy_click_url" -> storedData?.clickUrl
            "view" -> clickedAction?.url
            else -> null
        }

        if (!finalUrlToOpen.isNullOrBlank()) {
            Log.d(TAG, "Opening URL: $finalUrlToOpen (from action type: $actionType)")
            val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(finalUrlToOpen)).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            runCatching { context.startActivity(browserIntent) }
                .onFailure { exception: Throwable -> // <--- EXPLICITLY SPECIFY THE TYPE HERE
                    Log.e(TAG, "Failed to open URL: $finalUrlToOpen", exception)
                }
            return
        }

        when (actionType) {
            "http" -> {
                Log.d(TAG, "Handling HTTP action (background): URL=${clickedAction?.url}, Method=${clickedAction?.method}, Headers=${clickedAction?.headers}, Body=${clickedAction?.body}")
                openDefaultHostAppActivity()
            }
            "broadcast" -> {
                Log.d(TAG, "Handling Broadcast action (background): Intent=${clickedAction?.intent}, Extras=${clickedAction?.extras}")
                openDefaultHostAppActivity()
            }
            else -> {
                Log.d(TAG, "No specific action type, Ntfy click URL, or deep link. Opening default host app activity.")
                openDefaultHostAppActivity()
            }
        }
    }

    private fun openDefaultHostAppActivity() {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        if (launchIntent != null) {
            Log.d(TAG, "Opening default host app activity: ${launchIntent.component?.className}")
            runCatching { startActivity(launchIntent) }
                .onFailure { exception: Throwable -> // <--- EXPLICITLY SPECIFY THE TYPE HERE
                    Log.e(TAG, "Failed to open default host app activity.", exception)
                }
        } else {
            Log.e(TAG, "Could not find launch intent for package: $packageName. Cannot open app.")
        }
    }
}