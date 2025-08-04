package co.keos.sdk.push.api.model
import com.google.gson.annotations.SerializedName

data class UserAuth (
    @SerializedName("device_id")
    val username: String?=null,
    @SerializedName("external_id")
    val externalId: String
)

//"type": "subscription",
//"user_id": "ab9c2d52-e0fd-4fbe-bccf-dc8fe24542be",
//"role": "subscriber",
//"external_id": "danielojo@keos.co",
//"created_at": "1753791295"
data class AuthData (
    @SerializedName("type")
    val TokenType: String,
    @SerializedName("user_id")
    val UserID: String,
    @SerializedName("role")
    val Role: String,
    @SerializedName("external_id")
    val ExternalID: String,
    @SerializedName("created_at")
    val CreatedID: String,
)
data class UserAuthResponse(
    @SerializedName("data")
    val data: AuthData,
    @SerializedName("token")
    val token: String
)