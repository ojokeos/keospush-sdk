package co.keos.sdk.push.api.model

import com.google.gson.annotations.SerializedName

data class TokenUpdate(
    @SerializedName("device_id")
    val deviceId: String,

    @SerializedName("push_token")
    val pushToken: String,

    @SerializedName("external_id")
    val externalId: String? = null
)