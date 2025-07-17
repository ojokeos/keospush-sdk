package co.keos.sdk.push.manager

import android.content.Intent
import android.util.Log
import com.google.firebase.messaging.RemoteMessage
import co.keos.sdk.push.events.EventManager
import co.keos.sdk.push.events.NotificationEvent
import co.keos.sdk.push.service.NotificationService
import co.keos.sdk.push.model.NtfyMessage
import co.keos.sdk.push.model.NtfyAction
import co.keos.sdk.push.model.NtfyAttachment
import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.google.gson.reflect.TypeToken
import co.keos.sdk.push.utils.UrlUtils

class NotificationManager(
    private val notificationService: NotificationService,
    private val eventManager: EventManager
) {
    private val gson = Gson()
    private val TAG = "NotificationManager" // Add TAG for logging

    fun showSimpleNotification(title: String, message: String): Int {
        return notificationService.showNotification(
            title = title,
            message = message
        )
    }

    fun showNotification(
        notificationId: String,
        title: String,
        message: String,
        intent: Intent, // This 'intent' parameter might be redundant if you're building based on NtfyMessage.click
        data: Map<String, String> = emptyMap(),
        remoteMessage: RemoteMessage, // This is the parameter you need to pass
    ) {
        Log.d(TAG, "Handling FCM message for ID: $notificationId")
        Log.d(TAG, "Received Data Payload: $data") // Log the raw data payload

        eventManager.dispatchEvent(
            NotificationEvent.NotificationDelivered(remoteMessage)
        )

        val ntfyTitle = remoteMessage.notification?.title ?: data["title"] ?: title
        val ntfyMessageBody = remoteMessage.notification?.body ?: data["message"] ?: message
        val ntfyPriority = data["priority"]?.toIntOrNull() ?: 3
        val ntfyTopic = remoteMessage.from ?: data["topic"] ?: "general" // Default to "general" if 'from' and 'topic' are missing

        // --- Handle Ntfy Actions (JSON Array Parsing) ---
        var ntfyActions: List<NtfyAction>? = null
        data["actions"]?.let { actionsJson ->
            try {
                if (actionsJson.isNotBlank()) {
                    ntfyActions = gson.fromJson(actionsJson, object : TypeToken<List<NtfyAction>>() {}.type)
                } else {
                    ntfyActions = emptyList()
                }
            } catch (e: JsonSyntaxException) {
                Log.e(TAG, "Error parsing NtfyAction from JSON: ${e.message}", e)
                Log.e(TAG, "Problematic actions JSON: $actionsJson")
            }
        }

        // --- Handle Ntfy Attachment from flattened fields ---
        var ntfyAttachment: NtfyAttachment? = null
        val attachmentUrl = data["attachment_url"]
        val attachmentType = data["attachment_type"]
        val attachmentName = data["attachment_name"]

        if (!attachmentUrl.isNullOrBlank()) {
            val (extractedFileName, extractedContentType) = UrlUtils.getFileNameAndMimeTypeFromUrl(attachmentUrl)
println("extractedContentType $extractedContentType extractedFileName $extractedFileName")
            ntfyAttachment = NtfyAttachment(
                url = attachmentUrl,
                contentType =  extractedContentType ?: "application/octet-stream", // Use provided type, or extracted, or default
                name = attachmentName ?: extractedFileName
                // size, expires, hash etc. would come from other data["attachment_..."] fields if available
            )
            Log.d(TAG, "Parsed attachment: URL=${ntfyAttachment.url}, Type=${ntfyAttachment.contentType}, Name=${ntfyAttachment.name}")
        } else {
            Log.d(TAG, "No attachment_url provided or it is blank. No attachment will be set.")
        }

        // --- Handle Icon (Empty String Case) ---
        val ntfyIcon = data["icon"]?.takeIf { it.isNotBlank() } // Use takeIf to ensure it's not blank
            ?: remoteMessage.notification?.imageUrl?.toString() // Fallback to FCM notification image URL

        // Build the NtfyMessage object
        val ntfyMessage = NtfyMessage(
            id = notificationId, // Using the string ID from FCM data as the unique identifier for NtfyMessage
            time = data["time"]?.toLongOrNull() ?: System.currentTimeMillis() / 1000, // Ntfy 'time' is seconds since epoch
            expires = data["expires"]?.toLongOrNull(),
            event = "message",
            topic = ntfyTopic,
            message = ntfyMessageBody,
            title = ntfyTitle,
            priority = ntfyPriority,
            tags = data["tags"]?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() },
            click = data["click"],
            actions = ntfyActions,
            attachment = ntfyAttachment, // Use the now-correctly parsed NtfyAttachment
            icon = ntfyIcon, // Use the now-cleaned icon URL
            contentType = data["content_type"],
            call = data["call"],
            email = data["email"],
            transactionId = data["transaction_id"], // Ensure you map this from data
            campaignId = data["campaign_id"],       // Ensure you map this from data
            pollId = data["poll_id"]                 // Ensure you map this from data
        )

        Log.d(TAG, "Constructed NtfyMessage for ID: ${ntfyMessage.id}, Title: ${ntfyMessage.title}")
        Log.d(TAG, "Final NtfyMessage icon: ${ntfyMessage.icon ?: "null (or empty after takeIf)"}")
        Log.d(TAG, "Final NtfyMessage attachment URL: ${ntfyMessage.attachment?.url ?: "null (or no attachment)"}")

        // Call the NotificationService to show the notification
        notificationService.showNtfyNotification(
            message = ntfyMessage,
            originalRemoteMessage = remoteMessage // <-- FIXED: Pass the originalRemoteMessage
        )
    }

    fun cancelNotification(notificationId: Int) {
        notificationService.cancelNotification(notificationId)
    }

    fun cancelAllNotifications() {
        notificationService.cancelAllNotifications()
    }
}