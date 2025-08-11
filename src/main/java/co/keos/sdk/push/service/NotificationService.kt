package co.keos.sdk.push.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import co.keos.sdk.push.NotificationHandlerActivity
import co.keos.sdk.push.model.NtfyMessage
import co.keos.sdk.push.model.NtfyAction
import co.keos.sdk.push.utils.DownloadImageTask
import co.keos.sdk.push.utils.NotificationUtils
import android.util.Log
import com.google.gson.Gson
import java.util.concurrent.atomic.AtomicInteger
import com.google.firebase.messaging.RemoteMessage
import co.keos.sdk.push.events.EventManager
import co.keos.sdk.push.events.NotificationEvent
import co.keos.sdk.push.KeosPush
import co.keos.sdk.push.NotificationDismissReceiver
import co.keos.sdk.push.storage.NotificationDataStore.StoredNotificationData
import co.keos.sdk.push.config.Config
import co.keos.sdk.push.ui.LiveChatWidget

class NotificationService(
    private val context: Context,
    private val eventManager: EventManager,
    private val config: Config
) {

    companion object {
        const val DEFAULT_CHANNEL_ID = "keospush_channel_id"
        const val DEFAULT_CHANNEL_NAME = "KeosPush Notifications" // This will be updated dynamically
        const val IMPORTANT_CHANNEL_ID = "keospush_important_channel_id"
        const val IMPORTANT_CHANNEL_NAME = "Important Notifications" // This will be updated dynamically
        private val notificationIdCounter = AtomicInteger(0)
        private const val TAG = "NotificationService"
    }

    private val gson = Gson()

    init {
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        Log.d(TAG, "Creating notification channels.")

        // Use config.defaultNotificationTitle as the channel name if available, else a default hardcoded one
        val defaultChannelName = config.defaultNotificationTitle.takeIf { it.isNotBlank() } ?: "KeosPush Notifications"
        val importantChannelName = "${config.defaultNotificationTitle.takeIf { it.isNotBlank() } ?: "KeosPush"} (Important)"

        NotificationUtils.createNotificationChannel(
            context,
            DEFAULT_CHANNEL_ID,
            defaultChannelName, // Use dynamic name here
            NotificationManager.IMPORTANCE_DEFAULT
        )

        NotificationUtils.createNotificationChannel(
            context,
            IMPORTANT_CHANNEL_ID,
            importantChannelName, // Use dynamic name here
            NotificationManager.IMPORTANCE_HIGH
        )
    }

    /**
     * Helper: create PendingIntent that opens the SDK's LiveChatWidget activity.
     * Uses chatUrl if provided, otherwise falls back to config.serverUrl + "/livechat"
     */
    private fun createChatPendingIntent(notificationId: Int, chatUrl: String? = null): PendingIntent {
        val resolvedUrl = chatUrl ?: (config.serverUrl.trimEnd('/') + "/livechat")
        val chatIntent = Intent(context, LiveChatWidget::class.java).apply {
            putExtra("CHAT_URL", resolvedUrl)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        // make a unique request code to avoid collisions with other pending intents
        val requestCode = notificationId * 1000 + 999
        return PendingIntent.getActivity(
            context,
            requestCode,
            chatIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showNotification(
        title: String,
        message: String,
        intent: Intent? = null,
        originalRemoteMessage: RemoteMessage? = null
    ): Int {
        val notificationId = generateNotificationId()
        val channelId = DEFAULT_CHANNEL_ID

        val actualTitle = title.takeIf { it.isNotBlank() } ?: config.defaultNotificationTitle

        Log.d(TAG, "Showing simple notification. ID: $notificationId, Title: $actualTitle")

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(config.defaultSmallIconResId)
            .setContentTitle(actualTitle)
            .setContentText(message)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))

        // Set default large icon from config if available (before trying company logo for simple notifications)
        config.defaultLargeIconResId?.let { resId ->
            try {
                val bitmap = BitmapFactory.decodeResource(context.resources, resId)
                builder.setLargeIcon(bitmap)
                Log.d(TAG, "Set default large icon from resource ID: $resId")
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding default large icon resource $resId: ${e.message}", e)
            }
        }
        // For simple notifications, we don't handle companyLogoUrl or ntfy specific icons
        // as they are primarily for rich Ntfy messages.

        val finalIntent = intent ?: Intent(context, NotificationHandlerActivity::class.java).apply {
            putExtra("notification_id", notificationId)
            originalRemoteMessage?.data?.forEach { (key, value) -> putExtra(key, value) }
            putExtra("action_type", "fcm_default_click")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            finalIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.setContentIntent(pendingIntent)

        val deleteIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
            putExtra("notification_id", notificationId)
            originalRemoteMessage?.data?.forEach { (key, value) -> putExtra(key, value) }
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            deleteIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.setDeleteIntent(deletePendingIntent)

        // --- ADD: Open Live Chat action button for all simple notifications ---
        val chatUrlFromPayload = originalRemoteMessage?.data?.get("chat_url")
        val chatPendingIntent = createChatPendingIntent(notificationId, chatUrlFromPayload)
        builder.addAction(NotificationCompat.Action(0, "Open Chat", chatPendingIntent))
        Log.d(TAG, "Added 'Open Chat' action to simple notification ID: $notificationId (chatUrl: $chatUrlFromPayload)")

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())

        originalRemoteMessage?.let {
            eventManager.dispatchEvent(NotificationEvent.NotificationDelivered(it))
            Log.d(TAG, "Dispatched NotificationDelivered event for simple notification ID: $notificationId")
        }

        return notificationId
    }

    /**
     * Shows an Ntfy-style rich notification based on the provided NtfyMessage object.
     * @param message The NtfyMessage object containing all notification details.
     * @param originalRemoteMessage The original RemoteMessage from FCM. Required for data storage.
     * @return The ID of the displayed notification.
     */
    fun showNtfyNotification(
        message: NtfyMessage,
        originalRemoteMessage: RemoteMessage
    ): Int {
        val notificationId = generateNotificationId()
        val ntfyTitle = message.title ?: originalRemoteMessage.notification?.title ?: config.defaultNotificationTitle

        Log.d(TAG, "Showing Ntfy notification. ID: $notificationId, Title: $ntfyTitle")
        Log.d(TAG, "NtfyMessage details: $message")

        val ntfyIdString = message.id ?: System.currentTimeMillis().toString() + "-" + notificationId

        val storedData = StoredNotificationData(
            ntfyIdString = ntfyIdString,
            androidNotificationId = notificationId,
            title = ntfyTitle,
            message = message.message ?: originalRemoteMessage.notification?.body,
            topic = message.topic,
            clickUrl = message.click,
            priority = message.priority,
            tags = message.tags,
            iconUrl = message.icon,
            attachment = message.attachment,
            actions = message.actions,
            callNumber = message.call,
            emailAddress = message.email,
            expires = message.expires,
            pollId = message.pollId,
            contentType = message.contentType,
            encoding = message.encoding,
            remoteMessageData = originalRemoteMessage.data
        )
        KeosPush.getInstance().notificationDataStore.storeNotificationData(storedData)
        Log.d(TAG, "Stored notification data for ID: $ntfyIdString")

        val channelId = when (message.priority ?: 0) {
            4, 5 -> IMPORTANT_CHANNEL_ID
            else -> DEFAULT_CHANNEL_ID
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(config.defaultSmallIconResId)
            .setContentTitle(ntfyTitle)
            .setContentText(message.message)
            .setAutoCancel(true)
            .setPriority(getNotificationPriority(message.priority ?: 0))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)

        builder.setStyle(NotificationCompat.BigTextStyle().bigText(message.message))
        if (message.contentType == "text/markdown") {
            Log.d(TAG, "Notification content type is markdown. Displaying as plain text.")
        }

        val mainClickIntent = Intent(context, NotificationHandlerActivity::class.java).apply {
            putExtra("notification_id", notificationId)
            putExtra("ntfy_id_string", ntfyIdString)
            putExtra("action_type", message.click?.let { "ntfy_click_url" } ?: "default_ntfy_click")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val mainContentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            mainClickIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.setContentIntent(mainContentPendingIntent)
        Log.d(TAG, "Main content click intent set to NotificationHandlerActivity with minimal data.")

        val deleteIntent = Intent(context, NotificationDismissReceiver::class.java).apply {
            putExtra("notification_id", notificationId)
            putExtra("ntfy_id_string", ntfyIdString)
            originalRemoteMessage.data.forEach { (key, value) -> putExtra(key, value) }
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            deleteIntent,
            PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
        )
        builder.setDeleteIntent(deletePendingIntent)

        message.tags?.let { tags ->
            Log.d(TAG, "Adding tags: $tags")
            tags.forEach { tag ->
                builder.addPerson(tag)
            }
        }

        // Add custom actions (if any) from message
        message.actions?.let { actions ->
            Log.d(TAG, "Adding ${actions.size} custom actions.")
            actions.forEachIndexed { index, action ->
                builder.addAction(createNotificationAction(action, notificationId, index, ntfyIdString))
            }
        } ?: Log.d(TAG, "No custom actions provided in NtfyMessage.")

        // Add call/email actions if present
        message.call?.let { callNumber ->
            if (callNumber.isNotBlank()) {
                Log.d(TAG, "Adding 'Call' action for: $callNumber")
                val callIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$callNumber"))
                val callPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId + 1,
                    callIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(NotificationCompat.Action(0, "Call", callPendingIntent))
            }
        }

        message.email?.let { emailAddress ->
            if (emailAddress.isNotBlank()) {
                Log.d(TAG, "Adding 'Email' action for: $emailAddress")
                val emailIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$emailAddress"))
                val emailPendingIntent = PendingIntent.getActivity(
                    context,
                    notificationId + 2,
                    emailIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(NotificationCompat.Action(0, "Email", emailPendingIntent))
            }
        }

        // --- ADD: Always append "Open Chat" action for Ntfy notifications ---
        val chatUrlFromMessageOrPayload = message.click ?: originalRemoteMessage.data["chat_url"]
        val chatPendingIntent = createChatPendingIntent(notificationId, chatUrlFromMessageOrPayload)
        builder.addAction(NotificationCompat.Action(0, "Open Chat", chatPendingIntent))
        Log.d(TAG, "Added 'Open Chat' action to Ntfy notification ID: $notificationId (chatUrl: $chatUrlFromMessageOrPayload)")

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        Log.d(TAG, "Notified initial Ntfy notification with ID: $notificationId. Actions should be visible.")

        Log.d(TAG, "Calling handleNotificationImageLoading for ID: $notificationId")
        handleNotificationImageLoading(notificationId, builder, message, originalRemoteMessage)

        return notificationId
    }

    private fun handleNotificationImageLoading(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        message: NtfyMessage,
        originalRemoteMessage: RemoteMessage
    ) {
        Log.d(TAG, "handleNotificationImageLoading: Checking for attachment...")
        if (message.attachment == null) {
            Log.d(TAG, "handleNotificationImageLoading: No attachment in NtfyMessage. Proceeding to company logo/Ntfy icon/config large icon.")
        } else {
            Log.d(TAG, "handleNotificationImageLoading: Attachment found: URL=${message.attachment.url}, ContentType=${message.attachment.contentType}")
        }

        message.attachment?.let { attachment ->
            if (attachment.contentType?.startsWith("image/") == true && !attachment.url.isNullOrBlank()) {
                Log.d(TAG, "Attempting to load attachment image from: ${attachment.url}")
                DownloadImageTask(object : DownloadImageTask.Callback {
                    override fun onImageDownloaded(bitmap: Bitmap?) {
                        bitmap?.let {
                            Log.d(TAG, "Attachment image downloaded successfully for ID: $notificationId from ${attachment.url}. Applying BigPictureStyle.")
                            builder.setStyle(
                                NotificationCompat.BigPictureStyle()
                                    .bigPicture(it)
                                    .setBigContentTitle(message.title ?: message.topic ?: config.defaultNotificationTitle)
                                    .setSummaryText(message.message)
                                    .bigLargeIcon(null as Bitmap?) // Clear large icon when BigPicture is set
                            )
                            builder.setLargeIcon(it) // Also set attachment as large icon
                            notifyNow(notificationId, builder, originalRemoteMessage)
                        } ?: run {
                            Log.e(TAG, "Failed to download attachment image for ID: $notificationId from ${attachment.url}. Bitmap is null. Falling back to company logo/Ntfy icon.")
                            loadCompanyLogoOrNtfyIconOrConfigLargeIconAndNotify(notificationId, builder, message, originalRemoteMessage)
                        }
                    }
                }).execute(attachment.url)
                return
            } else {
                Log.w(TAG, "Attachment exists, but is not an image or URL is blank. Type=${attachment.contentType}, URL=${attachment.url}. Proceeding to company logo/Ntfy icon/config large icon.")
            }
        }

        // If no valid attachment or attachment conditions not met, proceed to try and load other icons
        loadCompanyLogoOrNtfyIconOrConfigLargeIconAndNotify(notificationId, builder, message, originalRemoteMessage)
    }

    /**
     * Handles the sequential loading of large icons:
     * 1. Tries to load company logo from config.
     * 2. If no company logo or fails, tries to load Ntfy icon (from message).
     * 3. If no Ntfy icon or fails, tries to load default large icon from config.
     * 4. If all fail, notifies without a large icon.
     */
    private fun loadCompanyLogoOrNtfyIconOrConfigLargeIconAndNotify(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        message: NtfyMessage,
        originalRemoteMessage: RemoteMessage
    ) {
        Log.d(TAG, "loadCompanyLogoOrNtfyIconOrConfigLargeIconAndNotify: Checking for company logo...")
        config.companyLogoUrl?.let { companyLogoUrl ->
            if (companyLogoUrl.isNotBlank()) {
                Log.d(TAG, "Attempting to load company logo from config URL: $companyLogoUrl")
                DownloadImageTask(object : DownloadImageTask.Callback {
                    override fun onImageDownloaded(bitmap: Bitmap?) {
                        bitmap?.let {
                            Log.d(TAG, "Company logo downloaded successfully for ID: $notificationId from $companyLogoUrl. Setting as large icon.")
                            builder.setLargeIcon(it)
                            notifyNow(notificationId, builder, originalRemoteMessage)
                        } ?: run {
                            Log.e(TAG, "Failed to download company logo for ID: $notificationId from $companyLogoUrl. Bitmap is null. Falling back to Ntfy icon.")
                            loadNtfyIconAndNotify(notificationId, builder, message, originalRemoteMessage)
                        }
                    }
                }).execute(companyLogoUrl)
                return
            }
        }

        Log.d(TAG, "No company logo URL in config or blank. Proceeding to Ntfy icon.")
        loadNtfyIconAndNotify(notificationId, builder, message, originalRemoteMessage)
    }

    private fun loadNtfyIconAndNotify(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        message: NtfyMessage,
        originalRemoteMessage: RemoteMessage
    ) {
        Log.d(TAG, "loadNtfyIconAndNotify: Checking for Ntfy icon...")
        message.icon?.let { iconUrl ->
            Log.d(TAG, "Attempting to load large icon from NtfyMessage icon URL: $iconUrl")
            DownloadImageTask(object : DownloadImageTask.Callback {
                override fun onImageDownloaded(bitmap: Bitmap?) {
                    bitmap?.let {
                        Log.d(TAG, "Ntfy icon image downloaded successfully for ID: $notificationId from ${iconUrl}. Setting as large icon.")
                        builder.setLargeIcon(it)
                        notifyNow(notificationId, builder, originalRemoteMessage)
                    } ?: run {
                        Log.e(TAG, "Failed to download Ntfy icon for ID: $notificationId from $iconUrl. Bitmap is null. Falling back to default large icon.")
                        loadConfigLargeIconAndNotify(notificationId, builder, originalRemoteMessage)
                    }
                }
            }).execute(iconUrl)
        } ?: run {
            Log.d(TAG, "No Ntfy icon URL provided. Falling back to default large icon for ID: $notificationId")
            loadConfigLargeIconAndNotify(notificationId, builder, originalRemoteMessage)
        }
    }

    private fun loadConfigLargeIconAndNotify(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        originalRemoteMessage: RemoteMessage
    ) {
        Log.d(TAG, "loadConfigLargeIconAndNotify: Checking for config large icon...")
        config.defaultLargeIconResId?.let { resId ->
            try {
                val bitmap = BitmapFactory.decodeResource(context.resources, resId)
                bitmap?.let {
                    Log.d(TAG, "Default large icon loaded from config resource ID: $resId for ID: $notificationId. Setting as large icon.")
                    builder.setLargeIcon(it)
                    notifyNow(notificationId, builder, originalRemoteMessage)
                } ?: run {
                    Log.e(TAG, "Default large icon resource $resId resulted in null bitmap for ID: $notificationId. Notifying without large icon.")
                    notifyNow(notificationId, builder, originalRemoteMessage)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding default large icon resource $resId for ID: $notificationId: ${e.message}. Notifying without large icon.", e)
                notifyNow(notificationId, builder, originalRemoteMessage)
            }
        } ?: run {
            Log.d(TAG, "No default large icon resource ID configured. Notifying without large icon for ID: $notificationId.")
            notifyNow(notificationId, builder, originalRemoteMessage)
        }
    }

    private fun notifyNow(notificationId: Int, builder: NotificationCompat.Builder, originalRemoteMessage: RemoteMessage) {
        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        originalRemoteMessage.let {
            eventManager.dispatchEvent(NotificationEvent.NotificationDelivered(it))
            Log.d(TAG, "Dispatched NotificationDelivered event for Ntfy notification ID: $notificationId AFTER display (potential update).")
        }
    }

    private fun createNotificationAction(
        action: NtfyAction,
        notificationId: Int,
        actionIndex: Int,
        ntfyMessageId: String?
    ): NotificationCompat.Action {
        val requestCode = notificationId * 100 + actionIndex
        Log.d(TAG, "Creating action '${action.label}' with request code: $requestCode")

        val intent = Intent(context, NotificationHandlerActivity::class.java).apply {
            putExtra("notification_id", notificationId)
            putExtra("ntfy_id_string", ntfyMessageId)
            putExtra("action_type", action.action)
            putExtra("action_label", action.label)
            putExtra("action_request_code", requestCode)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Action.Builder(
            0,
            action.label,
            pendingIntent
        ).build()
    }

    private fun getNotificationPriority(priority: Int): Int {
        return when (priority) {
            1 -> NotificationCompat.PRIORITY_MIN
            2 -> NotificationCompat.PRIORITY_LOW
            3 -> NotificationCompat.PRIORITY_DEFAULT
            4 -> NotificationCompat.PRIORITY_HIGH
            5 -> NotificationCompat.PRIORITY_MAX
            else -> NotificationCompat.PRIORITY_DEFAULT
        }
    }

    fun cancelNotification(notificationId: Int) {
        Log.d(TAG, "Cancelling notification ID: $notificationId")
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    fun cancelAllNotifications() {
        Log.d(TAG, "Cancelling all notifications.")
        NotificationManagerCompat.from(context).cancelAll()
    }

    private fun generateNotificationId(): Int {
        return notificationIdCounter.incrementAndGet()
    }
}
