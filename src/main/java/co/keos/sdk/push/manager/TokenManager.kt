package co.keos.sdk.push

import android.content.Context
import android.util.Log
import co.keos.sdk.push.api.KeosPushApi
import co.keos.sdk.push.api.model.AuthData
import co.keos.sdk.push.api.model.DeviceDeRegisterResponse
import co.keos.sdk.push.api.model.DeviceRegistration
import co.keos.sdk.push.api.model.DeviceRegistrationResponse
import co.keos.sdk.push.api.model.TopicSubscription
import co.keos.sdk.push.api.model.UserAuth
import co.keos.sdk.push.api.model.UserAuthResponse
import com.google.firebase.messaging.FirebaseMessaging
import com.google.gson.Gson
import com.google.gson.JsonObject
import co.keos.sdk.push.config.Config
import co.keos.sdk.push.utils.LocalStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

class TokenManager(private val context: Context, private val config: Config) {
    private  val gson:Gson =  Gson()
    private  val reqClient = OkHttpClient()
    private val apiService: KeosPushApi by lazy {
        KeosPushApi.create(config.serverUrl, config.apiKey)
    }
    private  val localStorage: LocalStorage =  LocalStorage(context)

    fun authenticateUser(){
        try {
            val response = apiService.authenticateSubscriber(UserAuth(
                externalId=config.userExternalId,
                username = config.username
            )).execute()
            if (response.isSuccessful) {
                Log.d("KeosPush", "Fetched ${response.body().toString()} USER AUTH DATA")
//              Subscribe and Register device here
                response.body()?.let {
                    localStorage.setItem("user", gson.toJson(it))
                    registerDevice(auth = it)
                }
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e("KeosPushAuthUser", "Failed to Authenticate External ID '${config.userExternalId}'. " +
                        "Code: ${response.code()}, " +
                        "Error: $errorBody \n " )
                null
            }
        } catch (e: Exception) {
            Log.e("KeosPushAauthUser", "Exception:", e)
            null
        }
    }

    fun registerDevice(auth: UserAuthResponse) {
        registerFcmToken { token ->
            // Launch coroutine on IO dispatcher
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    Log.d("KeosPushDeviceReg", "FCM_TOKEN: $token")

                    val response = apiService.registerDevice(
                        DeviceRegistration(
                            userId = auth.data.UserID,
                            auth = token,
                            isEnabled = true,
                            deviceType = "android",
                            deviceId = ""
                        )
                    ).execute()

                    if (response.isSuccessful) {
//                        Next is to initiate topic subscription
                        val resBody = response.body()
                        if (resBody != null) {
                            localStorage.setItem("device_credential", gson.toJson(resBody))
                            initiateSubscription(
                                TopicSubscription(
                                    deviceId = resBody.deviceId,
                                    userId = resBody.userId,
                                    externalId = config.userExternalId,
                                    status = "enable",
                                    topics = listOf("general"),
                                    auth = token
                                )
                            )
                        }
                        Log.d("KeosPushDeviceReg", "Fetched ${response.body()?.toString()} Device subscription to general topic initiated")
                    } else {
                        Log.e("KeosPushDeviceReg", "Failed: ${response.code()} - ${response.errorBody()?.string()}")
                    }
                } catch (e: Exception) {
                    Log.e("KeosPushDeviceReg", "Exception: ${e.message}", e)
                }
            }
        }
    }


    fun deRegisterDevice(deviceId: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                Log.d("KeospushDeRegDevice", "FCM_TOKEN: $deviceId")

                val response = apiService.deRegisterDevice(
                  deviceId=deviceId
                ).execute()

                if (response.isSuccessful) {
//                        Next is to initiate topic subscription
                    val resBody = response.body()
                    Log.d("KeosPushDeviceDeReg", "Fetched ${response.body()?.toString()} Device subscription to general topic initiated")
                } else {
                    Log.e("KeosPushDeviceDeReg", "Failed: ${response.code()} - ${response.errorBody()?.string()}")
                }
            } catch (e: Exception) {
                Log.e("KeosPushDeviceDeReg", "Exception: ${e.message}", e)
            }
        }
    }

    fun initiateSubscription(newSubscription: TopicSubscription){
        try {
            val response = apiService.initiateSubscription(newSubscription).execute()
            if (response.isSuccessful) {
                Log.d("KeosPushInitSubs", "Fetched ${response.body().toString()} Completed subscription initialization")
//              Subscribe and Register device here
                val resData =  response.body()
            } else {
                val errorBody = response.errorBody()?.string()
                Log.e("KeosPushInitSubs", "Failed to Authenticate External ID '${config.userExternalId}'. " +
                        "Code: ${response.code()}, " +
                        "Error: $errorBody \n " )
                null
            }
        } catch (e: Exception) {
            Log.e("KeosPushInitSubs", "Exception:", e)
            null
        }
    }

    fun allRegisteredDevices(): List<DeviceRegistrationResponse> {
        return try {
            val userData = localStorage.getItem("user")
            val user: UserAuthResponse? = userData?.let {
                gson.fromJson(it, UserAuthResponse::class.java)
            }

            if (user != null) {
                val request = KeosPushApi.create(baseUrl = config.serverUrl, apiKey = user.token)
                val response = request.allRegisteredDevices().execute()

                if (response.isSuccessful) {
                    Log.d("KeosPushDevices", "Fetched ${response.body().toString()}")
                    return response.body() ?: emptyList()
                } else {
                    Log.w("KeosPushDevices", "Failed to fetch devices: ${response.code()} - ${response.message()}")
                }
            }

            emptyList()
        } catch (e: Exception) {
            Log.e("KeosPushDevices", "Exception:", e)
            emptyList()
        }
    }




    fun registerFcmToken(onResult:(token: String)->Unit){
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            if (task.isSuccessful) {
                val tk = task.result
                onResult(tk)

            } else {
                // Handle error
                onResult("")
            }
        }

    }

//    fun registerToken() {
//        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
//            if (task.isSuccessful) {
//                val token = task.result
////                serverDeviceTokenManagement(token, "enable")
//            } else {
//                // Handle error
//            }
//        }
//    }

//    fun deRegisterToken() {
//        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
//            if (task.isSuccessful) {
//                val token = task.result
////                serverDeviceTokenManagement(token, "disable")
//            } else {
//                // Handle error
//            }
//        }
//    }
}