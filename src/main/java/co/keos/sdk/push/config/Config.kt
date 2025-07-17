package co.keos.sdk.push.config

import co.keos.sdk.push.R

data class Config(
    val serverUrl: String,
    val clientUserId: String,
    val userExternalId: String? = "",
    val apiKey: String? = null,
    val defaultTopic: String? = null,
    // --- NEW: Notification branding fields ---
    val defaultNotificationTitle: String = "KeosPush Notifications", // Default app name/title
    val defaultSmallIconResId: Int = R.drawable.kpushlogo, // Default small icon (e.g., your SDK's icon)
    val defaultLargeIconResId: Int? = null, // Optional: Default large icon resource ID

    val companyLogoUrl: String? = null // NEW: URL for company logo
)

enum class SubscriptionType (val value:String) {
    FCM("fcm"),
    WSS("wss"),
    SSE("sse"),
    JSO("json")
}