package co.keos.sdk.push

import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.gson.Gson
import co.keos.sdk.push.api.KeosPushApi
import co.keos.sdk.push.api.model.DeviceRegistrationResponse
import co.keos.sdk.push.api.model.UserAuthResponse
import co.keos.sdk.push.config.Config // Ensure this import is correct
import co.keos.sdk.push.events.EventManager
import co.keos.sdk.push.events.NotificationEventListener
import co.keos.sdk.push.manager.NotificationManager as SdkNotificationManager
import co.keos.sdk.push.manager.SubscriptionManager
import co.keos.sdk.push.model.NtfyMessage
import co.keos.sdk.push.service.NotificationService
import co.keos.sdk.push.storage.NotificationDataStore
import co.keos.sdk.push.ui.LiveChatWidget
import co.keos.sdk.push.utils.LocalStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class KeosPush private constructor(
    private val context: Context,
    private val config: Config // Config now contains branding info
) {
    private val gson = Gson()

    val eventManager = EventManager()

    val notificationDataStore: NotificationDataStore

    private val subscriptionManager = SubscriptionManager(config, eventManager)
    private val tokenManager by lazy { TokenManager(context, config) }
    private  val localStorage: LocalStorage =  LocalStorage(context)

    private val notificationService: NotificationService
    val notificationManager: SdkNotificationManager // SDK's NotificationManager

    private val apiService: KeosPushApi by lazy {
        KeosPushApi.create(config.serverUrl, config.apiKey)
    }

    init {
        notificationDataStore = NotificationDataStore(context.applicationContext, gson)
        // --- IMPORTANT: Pass the config object to NotificationService ---
        notificationService = NotificationService(
            context.applicationContext,
            eventManager,
            config
        )
        // If SdkNotificationManager also needs config for any reason, pass it here too.
        // Based on your previous code, it only took NotificationService and EventManager.
        notificationManager = SdkNotificationManager(notificationService, eventManager)
    }

    companion object {
        @Volatile
        private var INSTANCE: KeosPush? = null

        fun initialize(context: Context, config: Config): KeosPush {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: KeosPush(context.applicationContext, config).also {
                    INSTANCE = it
                    it.captureEvents()
                }
            }
        }

        fun getInstance(): KeosPush {
            return INSTANCE ?: throw IllegalStateException("KeosPush not initialized. Call initialize() first.")
        }
    }

    fun captureEvents() {
        val processor = EventProcessor(apiService, config)

        getInstance().eventManager.addEventListener { event ->
            Log.d("KeosPush", "Captured event: ${event::class.simpleName}")
            GlobalScope.launch {
                try {
                    processor.processEvent(event)
                } catch (e: Exception) {
                    Log.e("KeosPush", "Error processing event", e)
                }
            }
        }
    }

    fun openChat(chatUrl: String? = null) {
        val intent = Intent(context, LiveChatWidget::class.java)
        intent.putExtra("CHAT_URL", chatUrl?:"${config.serverUrl}/livechat")
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }


    // Public API methods
    fun addEventListener(listener: NotificationEventListener) = eventManager.addEventListener(listener)
    fun removeEventListener(listener: NotificationEventListener) = eventManager.removeEventListener(listener)
    suspend fun subscribeToTopic(topic: String) = subscriptionManager.subscribeToTopic(topic)

    fun registerForPushNotifications() {
        tokenManager.authenticateUser()
        Log.d("KeospusAllDevice", gson.toJson(tokenManager.allRegisteredDevices()))
    }
    fun allRegisteredDevices() =  tokenManager.allRegisteredDevices()
    fun registerDevice() =tokenManager.authenticateUser()
    fun deRegisterDevice() {
        val deviceData = localStorage.getItem("device_credential")
        val device: DeviceRegistrationResponse? = deviceData?.let {
            gson.fromJson(it, DeviceRegistrationResponse::class.java)
        }
        tokenManager.deRegisterDevice(device?.id ?: "")
    }
    fun subscribe(topic:String) {}
    fun unSubscribe(topic: String){}

    /**
     * Fetches all messages (notifications) associated with a given external user ID.
     * This will make an API call to your backend.
     *
     * @param externalId The unique identifier for the external user.
     * @return A List of NtfyMessage objects if successful, or null if an error occurs.
     */
    suspend fun fetchMessagesByExternalUser(externalId: String): List<NtfyMessage>? {
        if (externalId.isBlank()) {
            Log.w("KeosPush", "External ID cannot be blank when fetching messages.")
            return null
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.fetchMessagesByExternalId(externalId=externalId).execute()
                if (response.isSuccessful) {
                    val messages = response.body()
                    Log.d("KeosPush", "Fetched ${messages?.size ?: 0} messages for external ID: $externalId")
                    messages
                } else {
                    val errorBody = response.errorBody()?.string()
                    val headers = response.headers().toString()
                   val Raw =  response.raw().toString()
                    Log.e("KeosPush", "Failed to fetch messages for external ID '$externalId'. " +
                            "Code: ${response.code()}, " +
                            "Error: $errorBody \n " +
                            "Header: ${headers} \n " +
                            "RAW $Raw")
                    null
                }
            } catch (e: Exception) {
                Log.e("KeosPush", "Exception while fetching messages for external ID '$externalId'", e)
                null
            }
        }
    }

    suspend fun fetchTopicMessagesByExternalUser(externalId: String, topic: String): List<NtfyMessage>? {
        if (externalId.isBlank()) {
            Log.w("KeosPush", "External ID cannot be blank when fetching messages.")
            return null
        }
        return withContext(Dispatchers.IO) {
            try {
                val response = apiService.fetchTopicMessagesByExternalId(externalId=externalId, topic=topic).execute()
                if (response.isSuccessful) {
                    val messages = response.body()
                    Log.d("KeosPush", "Fetched ${messages?.size ?: 0} messages for external ID: $externalId")
                    messages
                } else {
                    val errorBody = response.errorBody()?.string()
                    val headers = response.headers().toString()
                    val Raw =  response.raw().toString()
                    Log.e("KeosPush", "Failed to fetch messages for external ID '$externalId'. " +
                            "Code: ${response.code()}, " +
                            "Error: $errorBody \n " +
                            "Header: ${headers} \n " +
                            "RAW $Raw")
                    null
                }
            } catch (e: Exception) {
                Log.e("KeosPush", "Exception while fetching messages for external ID '$externalId'", e)
                null
            }
        }
    }
}