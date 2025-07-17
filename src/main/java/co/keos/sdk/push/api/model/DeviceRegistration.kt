// File: api/model/DeviceRegistration.kt
package co.keos.sdk.push.api.model

import com.google.gson.annotations.SerializedName

data class DeviceRegistration(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("external_id")
    val externalId: String?,

    @SerializedName("device_info")
    val deviceInfo: DeviceInfo,

    @SerializedName("push_token")
    val pushToken: String? = null
)