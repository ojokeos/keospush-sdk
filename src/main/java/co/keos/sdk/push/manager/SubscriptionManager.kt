package co.keos.sdk.push.manager

import android.util.Log // Import Log for better logging
import com.google.gson.Gson
import co.keos.sdk.push.config.Config
import co.keos.sdk.push.events.EventManager
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.suspendCancellableCoroutine // Import for proper coroutine bridging

class SubscriptionManager(
    private val config: Config,
    private val eventManager: EventManager // Assuming EventManager will handle events
) {
    // OkHttpClient should ideally be a singleton for efficiency
    // Configure it here with SSE specific timeouts
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.SECONDS) // Important for SSE: infinite read timeout
        .connectTimeout(10, TimeUnit.SECONDS) // Connection timeout
        .callTimeout(0, TimeUnit.SECONDS) // Overall call timeout, 0 for no timeout
        .build()

    private var eventSource: EventSource? = null
    private val gson: Gson = Gson()

    suspend fun subscribeToTopic(topic: String) {
        val fullSseUrl = "${config.serverUrl}/$topic/sse"
        Log.i("KEOSPUSH", "Attempting to subscribe to SSE topic: $topic at $fullSseUrl")

        val headers = Headers.Builder()
            .add("Accept", "text/event-stream") // Crucial for SSE
            .add("Cache-Control", "no-cache") // Good practice for SSE
            .apply {
                config.apiKey?.takeIf { it.isNotBlank() }?.let { // Only add if API key exists and is not blank
                    add("Authorization", "Bearer $it")
                }
            }
            .build()

        val request = Request.Builder()
            .url(fullSseUrl)
            .headers(headers)
            .build()

        // Use suspendCancellableCoroutine to bridge the callback-based EventSource to a suspend function.
        // This will block the coroutine until the EventSource connection is established or fails.
        // Once established, the coroutine can remain suspended, and events are handled by the listener.
        suspendCancellableCoroutine<Unit> { continuation ->
            val listener = object : EventSourceListener() {
                override fun onOpen(eventSource: EventSource, response: okhttp3.Response) {
                    Log.d("KEOSPUSH", "SSE connection OPENED for topic: $topic. Response: ${response.code}")
                    // Connection is open. Resume the coroutine.
                    // The coroutine will then stay active as long as the EventSource is active.
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.success(Unit))
                    }
                }

                override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                    Log.d("KEOSPUSH", "SSE Event received - Type: $type, ID: $id, Data: $data")
                    // Notify EventManager about the new event
                    // You might need a specific data class for your notification
                    // For example: val notificationData = gson.fromJson(data, NotificationData::class.java)
                    // eventManager.handleNotification(notificationData) // Assuming EventManager has such a method
                }

                override fun onClosed(eventSource: EventSource) {
                    Log.d("KEOSPUSH", "SSE Connection CLOSED for topic: $topic")
                    // If the coroutine is still active, it implies a graceful close.
                    // The LaunchedEffect will likely cancel this coroutine on scope termination.
                    // If you want the suspend function to complete on close, uncomment the line below.
                    // if (continuation.isActive) continuation.resumeWith(Result.success(Unit))
                }

                override fun onFailure(eventSource: EventSource, t: Throwable?, response: okhttp3.Response?) {
                    Log.e("KEOSPUSH", "SSE Connection FAILURE for topic: $topic", t)
                    response?.let {
                        Log.e("KEOSPUSH", "Failure Response Code: ${it.code}")
                        Log.e("KEOSPUSH", "Failure Response Message: ${it.message}")
                        // It's generally not safe to call response.body?.string() here as it might be consumed.
                    }
                    // Signal failure back to the coroutine
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(t ?: Exception("SSE connection failed")))
                    }
                    // Cancel the EventSource if it failed
                    eventSource.cancel()
                }
            }

            // Create and start the EventSource connection
            this@SubscriptionManager.eventSource = EventSources.createFactory(client).newEventSource(request, listener)

            // If the coroutine is cancelled externally, also cancel the EventSource connection
            continuation.invokeOnCancellation {
                this@SubscriptionManager.eventSource?.cancel()
                Log.d("KEOSPUSH", "SSE subscription coroutine cancelled for topic: $topic")
            }
        }
    }

    fun unsubscribe() {
        eventSource?.cancel()
        eventSource = null
        Log.i("KEOSPUSH", "[KEOSPUSH]SSE EventSource cancelled.")
    }
}