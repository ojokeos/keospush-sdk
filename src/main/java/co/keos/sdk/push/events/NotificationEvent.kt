package co.keos.sdk.push.events

import com.google.firebase.messaging.RemoteMessage

sealed class NotificationEvent {
    data class TokenRefresh(val token: String) : NotificationEvent()
    data class MessageReceived(val remoteMessage: RemoteMessage) : NotificationEvent()
    data class NotificationDelivered(val remoteMessage: RemoteMessage) : NotificationEvent()
    data class NotificationClicked(val data: Map<String, String>) : NotificationEvent()
    data class NotificationDismissed(val data: Map<String, String>) : NotificationEvent()
}