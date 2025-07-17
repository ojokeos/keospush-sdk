package co.keos.sdk.push.events

import android.util.Log
import java.util.Collections

typealias NotificationEventListener = (NotificationEvent) -> Unit

class EventManager {
    private val listeners = Collections.synchronizedSet(mutableSetOf<NotificationEventListener>())

    fun addEventListener(listener: NotificationEventListener) {
        listeners.add(listener)
        Log.d("EventManager", "Listener added. Total: ${listeners.size}")
    }

    fun removeEventListener(listener: NotificationEventListener) {
        listeners.remove(listener)
        Log.d("EventManager", "Listener removed. Total: ${listeners.size}")
    }

    fun dispatchEvent(event: NotificationEvent) {
        Log.d("EventManager", "Dispatching ${event::class.simpleName}")
        synchronized(listeners) {
            listeners.forEach { listener ->
                try {
                    println("MESSAGE WAITING FOR EVENT")
                    listener(event)
                } catch (e: Exception) {
                    Log.e("EventManager", "Listener error", e)
                }
            }
        }
    }
}