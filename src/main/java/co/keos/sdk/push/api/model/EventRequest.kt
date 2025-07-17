// In file: api/model/EventRequest.kt
package co.keos.sdk.push.api.model
import com.google.gson.annotations.SerializedName

data class EventRequest(
    @SerializedName("event")
    val message: Message,

    @SerializedName("type")
    val type: String
)

data class Message(
    @SerializedName("id")
    val id: String,

    @SerializedName("time")
    val time: Long = System.currentTimeMillis() / 1000, // Unix timestamp in seconds

    @SerializedName("expires")
    val expires: Long? = null,

    @SerializedName("event")
    val event: String, // e.g., "delivery", "click", etc.

    @SerializedName("topic")
    val topic: String,

    @SerializedName("title")
    val title: String? = null,

    @SerializedName("message")
    val message: String? = null,

    @SerializedName("priority")
    val priority: Int? = null,

    @SerializedName("tags")
    val tags: List<String>? = null,

    @SerializedName("click")
    val click: String? = null,

    @SerializedName("icon")
    val icon: String? = null,

    @SerializedName("actions")
    val actions: List<Action>? = null,

    @SerializedName("attachment")
    val attachment: Attachment? = null,

    @SerializedName("poll_id")
    val pollId: String? = null,

    @SerializedName("content_type")
    val contentType: String? = null,

    @SerializedName("encoding")
    val encoding: String? = null,

    // KEOS-specific fields
    @SerializedName("external_id")
    val externalId: String? = null,

    @SerializedName("campaign_id")
    val campaignId: String,

    @SerializedName("transaction_id")
    val transactionId: String,

    @SerializedName("message_uuid")
    val messageUUID: String,

    @SerializedName("customerTransactionId")
    val customerTransactionId: String
)

data class Action(
    @SerializedName("action")
    val action: String,

    @SerializedName("title")
    val title: String,

    @SerializedName("icon")
    val icon: String? = null
)

data class Attachment(
    @SerializedName("name")
    val name: String,

    @SerializedName("type")
    val type: String,

    @SerializedName("size")
    val size: Long,

    @SerializedName("expires")
    val expires: Long? = null,

    @SerializedName("url")
    val url: String
)