package co.keos.sdk.push.utils

import android.content.Context

class LocalStorage(private val context: Context) {

    private val prefs = context.getSharedPreferences("KeospushStorage", Context.MODE_PRIVATE)

    fun setItem(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    fun getItem(key: String): String? {
        return prefs.getString(key, null)
    }

    fun removeItem(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }
}
