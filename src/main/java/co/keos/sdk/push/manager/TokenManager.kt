package co.keos.sdk.push

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.Gson
import com.google.gson.JsonObject
import co.keos.sdk.push.config.Config
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class TokenManager(private val context: Context, private val config: Config) {
    private  val gson:Gson =  Gson()
    private  val reqClient = OkHttpClient()

    fun registerDevice():String{
        val prefs = context.getSharedPreferences("keos_sdk_identity", Context.MODE_PRIVATE)
        val deviceToken = prefs.getString("device_token", null)
        println("$deviceToken [DEVICE TOKEN LOG]")
        if (config.userExternalId != "") {
          if (deviceToken!== null) {
              return deviceToken
          }
            val jsonMediaType = "application/json; charset=utf-8".toMediaType()
            val reqBodyString = """
                {
                    "external_id":"${config.userExternalId}"
                }
            """.trimIndent()
            val req = Request.Builder().url("${config.serverUrl}/v1/subscribers/auth")
                .method("POST", body = reqBodyString.toRequestBody(jsonMediaType))
                .addHeader("Authorization", "Bearer ${config.apiKey}")
                .build()

            reqClient.newCall(req).enqueue(object: Callback {
                override fun onFailure(call: Call, e: IOException) {
                    TODO("Not yet implemented")
                }

                override fun onResponse(call: Call, response: Response) {
                    val responseBodyString = response.body?.string() ?: ""

                    if (response.isSuccessful){
                        println("$responseBodyString [APP REGISTRATION BODY RESPONSE]")
                        try {
                            // Parse the response string to JsonObject using Gson
                            val gson = Gson()
                            val jsonObject = gson.fromJson(responseBodyString, JsonObject::class.java)

                            // Extract a value by key, e.g., "externalId"
                            val extractedValue = jsonObject.get("token")?.asString ?: ""

                            // Save extracted value to SharedPreferences
                            prefs.edit().putString("device_token", extractedValue).apply()

                            Log.d("APP_REGISTRATION", "Value saved: $extractedValue")
                        } catch (e: Exception) {
                            Log.e("APP_REGISTRATION", "JSON parsing error: ${e.message}")
                        }

                        // // Save extracted value in SharedPreferences
                        // val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                        // prefs.edit().putString("saved_value_key", extractedValue).apply()
                    }
                }
            })
        }
        return deviceToken?:""
    }

    fun registerToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                serverDeviceTokenManagement(token, "enable")
            } else {
                // Handle error
            }
        }
    }

    fun deRegisterToken() {
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val token = task.result
                serverDeviceTokenManagement(token, "disable")
            } else {
                // Handle error
            }
        }
    }

    private fun  serverDeviceTokenManagement(token: String, preferredStatus: String) : Unit{

        println("$token [Token to be registered]")
        println(
            """
                ${gson.toJson(config)}
                [ABOVE HAS THE CONFIGURATION STRINGS]
            """.trimIndent()
        )

        val deviceToken = registerDevice()
        if (deviceToken == ""){
            return
        }

        val mediaType = "application/json".toMediaType()
        val body = """
            {
                "status":"$preferredStatus",
                "auth": "$token",
                "token": "$deviceToken",
                "external_id": "${config.userExternalId}",
                "platform": "android"
            }
        """.trimIndent().toRequestBody(mediaType)

        val request = Request.Builder()
            .url("${config.serverUrl}/v1/subscribers/enable?sub=${deviceToken}")
            .post(body).headers(
                Headers.Builder()
//                    .add("Authorization", "Bearer ${config.apiKey?:""}")
                    .build())
            .build()

        reqClient.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                // Handle error
            }

            override fun onResponse(call: Call, response: Response) {
                if (!response.isSuccessful) {
                    println("[TOKEN REGISTRATION WAS SUCCESSFUL]")
                    // Handle error
                }
            }
        })
    }
}