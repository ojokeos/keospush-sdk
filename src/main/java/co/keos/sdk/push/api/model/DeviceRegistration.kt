package co.keos.sdk.push.api.model

import com.google.gson.annotations.SerializedName

data class DeviceRegistration(
    @SerializedName("user_id")
    val userId:String,
    @SerializedName("device_type")
    val deviceType: String = "android",
    @SerializedName("auth")
    val auth: String,
    @SerializedName("device_id")
    val deviceId: String?,
    @SerializedName("is_enabled")
    val isEnabled: Boolean?,
)

//auth
//endpoint
//p256dh
//token
//external_id
//topics
//status
//device_id
//user_id

data class TopicSubscription(
    @SerializedName("user_id")
    val userId:String,
    @SerializedName("external_id")
    val externalId:String,
    @SerializedName("auth")
    val auth: String,
    @SerializedName("device_id")
    val deviceId: String?,
    @SerializedName("status")
    val status: String =  "enable",
    @SerializedName("topics")
    val topics: List<String>,
)
data class TopicSubscriptionResponse(
    @SerializedName("status")
    val status: Boolean,
)

data class DeviceDeRegisterResponse(
    @SerializedName("status")
    val success: Boolean,
)


data class DeviceRegistrationResponse(
    @SerializedName("id")
    val id: String,

    @SerializedName("application_id")
    val applicationId: String,

    @SerializedName("user_id")
    val userId: String,

    @SerializedName("user_ip")
    val userIp: String? = null,

    @SerializedName("device_type")
    val deviceType: String,

    @SerializedName("auth")
    val auth: String,

    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("is_enabled")
    val isEnabled: Boolean,

    @SerializedName("last_active_at")
    val lastActiveAt: String,

    @SerializedName("created_at")
    val createdAt: String,

    @SerializedName("updated_at")
    val updatedAt: String
)

