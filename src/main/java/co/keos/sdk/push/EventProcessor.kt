package co.keos.sdk.push

import android.util.Log
import com.google.firebase.messaging.RemoteMessage
import com.google.gson.Gson
import co.keos.sdk.push.api.KeosPushApi
import co.keos.sdk.push.api.model.EventRequest
import co.keos.sdk.push.api.model.Message
import co.keos.sdk.push.api.model.TokenUpdate
import co.keos.sdk.push.config.Config
import co.keos.sdk.push.events.NotificationEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.*

class EventProcessor(
    private val apiService: KeosPushApi,
    private val config: Config
) {

    private  val gson: Gson = Gson()
    suspend fun processEvent(event: NotificationEvent) = withContext(Dispatchers.IO) {
        when (event) {
            is NotificationEvent.TokenRefresh -> handleTokenRefresh(event.token)
            is NotificationEvent.MessageReceived -> handleMessageReceived(event.remoteMessage)
            is NotificationEvent.NotificationDelivered -> handleDelivery(event.remoteMessage)
            is NotificationEvent.NotificationClicked -> handleClick(event.data)
            is NotificationEvent.NotificationDismissed -> handleDismissal(event.data)
        }
    }

    private suspend fun handleTokenRefresh(token: String) {
        try {
            val response = apiService.updateToken(
                TokenUpdate(
                    deviceId = getDeviceId(),
                    pushToken = token,
                    externalId = config.userExternalId
                )
            ).execute()

            if (!response.isSuccessful) {
                Log.e("KeosPush", "Token update failed: ${response.code()}")
            } else {
                Log.d("KeosPush", "Token successfully updated")
            }
        } catch (e: Exception) {
            Log.e("KeosPush", "Token update error", e)
        }
    }

    private suspend fun handleMessageReceived(remoteMessage: RemoteMessage) {
        try {
            val eventRequest = createEventRequest(
                eventType = "message_received",
                notificationId = remoteMessage.messageId ?: generateId(),
                data = remoteMessage.data,
                notification = remoteMessage.notification
            )
            apiService.logEvent(eventRequest).execute()
            Log.d("KeosPush", "Message received event logged")
        } catch (e: Exception) {
            Log.e("KeosPush", "Message received event error", e)
        }
    }

    private suspend fun handleDelivery(remoteMessage: RemoteMessage) {
        try {
            val eventRequest = createEventRequest(
                eventType = "delivery",
                notificationId = remoteMessage.messageId ?: generateId(),
                data = remoteMessage.data,
                notification = remoteMessage.notification
            )
            apiService.logEvent(eventRequest).execute()
            Log.d("KeosPush", "Delivery event logged")
        } catch (e: Exception) {
            Log.e("KeosPush", "Delivery event error", e)
        }
    }

    private suspend fun handleClick(data: Map<String, String>) {
        try {
            println("[CLICK EVENT WITH EVENT DATA] : ${gson.toJson(data)}")
            val notificationId = data["notification_id"] ?: generateId()
            val eventRequest = createEventRequest(
                eventType = "click",
                notificationId = notificationId,
                data = data
            )
            apiService.logEvent(eventRequest).execute()
            Log.d("KeosPush", "Click event logged")
        } catch (e: Exception) {
            Log.e("KeosPush", "Click event error", e)
        }
    }

    private suspend fun handleDismissal(data: Map<String, String>) {
        try {
            val notificationId = data["notification_id"] ?: generateId()
            val eventRequest = createEventRequest(
                eventType = "dismiss",
                notificationId = notificationId,
                data = data
            )
            apiService.logEvent(eventRequest).execute()
            Log.d("KeosPush", "Dismissal event logged")
        } catch (e: Exception) {
            Log.e("KeosPush", "Dismissal event error", e)
        }
    }

    private fun createEventRequest(
        eventType: String,
        notificationId: String,
        data: Map<String, String>,
        notification: RemoteMessage.Notification? = null
    ): EventRequest {
        return EventRequest(
            message = Message(
                id = notificationId,
                time = System.currentTimeMillis() / 1000,
                event = eventType,
                topic = data["topic"] ?: "general",
                title = notification?.title ?: data["title"],
                message = notification?.body ?: data["message"],
                externalId = config.userExternalId,
                campaignId = data["campaign_id"] ?: "",
                transactionId = data["transaction_id"] ?: "",
                messageUUID = data["message_uuid"] ?: "",
                customerTransactionId = data["customerTransactionId"] ?: "",
                expires = null,
                priority = null,
                tags = null,
                click = null,
                icon = null,
                actions = null,
                attachment = null,
                pollId = null,
                contentType = null,
                encoding = null
            ),
            type = when (eventType) {
                "delivery" -> "delivered"
                "click" -> "clicked"
                "dismiss" -> "closed"
                "message_received" -> "delivered"
                else -> eventType
            }
        )
    }

    private fun getDeviceId(): String {
        return UUID.randomUUID().toString() // Replace with real device ID logic if needed
    }

    private fun generateId(): String {
        return System.currentTimeMillis().toString()
    }
}
