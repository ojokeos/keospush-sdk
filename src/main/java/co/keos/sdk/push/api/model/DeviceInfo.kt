// File: api/model/DeviceInfo.kt
package co.keos.sdk.push.api.model

import android.os.Build

data class DeviceInfo(
    val os: String = "Android",
    val osVersion: String = Build.VERSION.RELEASE,
    val deviceModel: String = Build.MODEL,
    val appVersion: String? = null,
    val sdkVersion: String? = null
)