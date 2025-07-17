package co.keos.sdk.push.model

import com.google.gson.annotations.SerializedName


data class NtfyMessage(
    val id: String, // Corresponds to 'id' in your payload (e.g., "49iAeY62L9hZ")
    val time: Long,
    val expires: Long? = null,
    val event: String,
    val topic: String,
    val title: String? = null,
    val message: String? = null,
    val priority: Int? = null,
    val tags: List<String>? = null,
    val click: String? = null,
    val icon: String? = null, // Will be parsed as String, but can be blank/null
    val actions: List<NtfyAction>? = null,
    val attachment: NtfyAttachment? = null, // This object is manually constructed in NotificationManager
    val contentType: String? = null, // Corresponds to 'content_type'
    val encoding: String? = null,
    val externalId: String? = null, // Corresponds to 'external_id'
    val call: String? = null,   // <-- ADD THIS (if your server sends 'call' data)
    val email: String? = null,  // <-- ADD THIS (if your server sends 'email' data)
    val transactionId: String? = null, // <-- ADD THIS (corresponds to 'transaction_id')
    val campaignId: String? = null ,    // <-- ADD THIS (corresponds to 'campaign_id')
    val pollId: String? = null, // <--- ADD THIS LINE FOR pollId
 )

data class NtfyAction(
    val id: String,
    val action: String,
    val label: String,
    val clear: Boolean = false,
    val url: String? = null,
    val method: String? = null,
    val headers: Map<String, String>? = null,
    val body: String? = null,
    val intent: String? = null,
    val extras: Map<String, String>? = null
)

data class NtfyAttachment(
    val name: String? = null,
    val url: String? = null,
    val size: Long? = null,
    val expires: Long? = null,
    @SerializedName("type") // Ensure this is on contentType if 'type' is the JSON key
    val contentType: String? = null,
    val checksum: String? = null// <--- THIS MUST BE 'String?' for it to be optional
)