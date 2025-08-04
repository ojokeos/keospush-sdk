package co.keos.sdk.push.utils

class Cache {
    private val storage = mutableMapOf<String, Any>()

    fun getItem(key: String): Any? {
        return storage[key]
    }

    fun setItem(key: String, payload: Any) {
        storage[key] = payload
    }
}
