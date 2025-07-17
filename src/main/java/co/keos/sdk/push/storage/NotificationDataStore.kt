package co.keos.sdk.push.storage

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.gson.Gson
import co.keos.sdk.push.model.NtfyAction
import co.keos.sdk.push.model.NtfyAttachment

class NotificationDataStore(context: Context, private val gson: Gson) {

    private val PREF_NAME = "keos_push_notification_data"
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    private val TAG = "NotificationDataStore"

    // Data class to store all relevant notification information for later retrieval
    // This should ideally mirror the data you'd need to reconstruct for your backend event
    data class StoredNotificationData(
        val ntfyIdString: String,
        val androidNotificationId: Int, // The Android notification ID for cancellation
        val title: String?,
        val message: String?,
        val topic: String?,
        val clickUrl: String?, // The main content click URL from NtfyMessage
        val priority: Int?,
        val tags: List<String>?,
        val iconUrl: String?,
        val attachment: NtfyAttachment?, // <-- Keep this. This holds ALL attachment details.
        val actions: List<NtfyAction>?, // Store the full list of actions
        val callNumber: String?,
        val emailAddress: String?,
        val expires: Long?,
        val pollId: String?,
        val contentType: String?,
        val encoding: String?,
        // Store the full map from RemoteMessage.data as well, as it might contain custom fields
        val remoteMessageData: Map<String, String>?
        // === REMOVE THESE DUPLICATE FIELDS FROM HERE ===
        // val name: String?,
        // val size: Long?,
        // @SerializedName("type")
        // val url: String?,
        // val checksum: String?
        // ===============================================
    )

    /**
     * Stores notification data in SharedPreferences.
     * @param data The StoredNotificationData object to save.
     */
    fun storeNotificationData(data: StoredNotificationData) {
        try {
            val json = gson.toJson(data)
            sharedPreferences.edit().putString(data.ntfyIdString, json).apply()
            Log.d(TAG, "Stored notification data for ID: ${data.ntfyIdString}")
        } catch (e: Exception) {
            Log.e(TAG, "Error storing notification data for ID: ${data.ntfyIdString}", e)
        }
    }

    /**
     * Retrieves notification data from SharedPreferences.
     * @param ntfyId The unique string ID of the notification.
     * @return The StoredNotificationData object, or null if not found.
     */
    fun retrieveNotificationData(ntfyId: String): StoredNotificationData? {
        return try {
            val json = sharedPreferences.getString(ntfyId, null)
            json?.let {
                gson.fromJson(it, StoredNotificationData::class.java)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving notification data for ID: $ntfyId", e)
            null
        }
    }

    /**
     * Removes notification data from SharedPreferences.
     * @param ntfyId The unique string ID of the notification to remove.
     */
    fun removeNotificationData(ntfyId: String) {
        try {
            sharedPreferences.edit().remove(ntfyId).apply()
            Log.d(TAG, "Removed notification data for ID: $ntfyId")
        } catch (e: Exception) {
            Log.e(TAG, "Error removing notification data for ID: $ntfyId", e)
        }
    }
}