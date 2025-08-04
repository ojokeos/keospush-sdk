package co.keos.sdk.push.api

import co.keos.sdk.push.api.model.DeviceDeRegisterResponse
import co.keos.sdk.push.api.model.DeviceRegistration
import co.keos.sdk.push.api.model.DeviceRegistrationResponse
import co.keos.sdk.push.api.model.EventRequest
import co.keos.sdk.push.api.model.TokenUpdate
import co.keos.sdk.push.api.model.TopicSubscription
import co.keos.sdk.push.api.model.TopicSubscriptionResponse
import co.keos.sdk.push.api.model.UserAuth
import co.keos.sdk.push.api.model.UserAuthResponse
import co.keos.sdk.push.model.NtfyMessage
import com.google.android.gms.common.internal.safeparcel.SafeParcelable.Param
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.POST  // <-- This is the missing import
import java.util.concurrent.TimeUnit

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface KeosPushApi {
    @POST("/v1/event")
    fun logEvent(@Body event: EventRequest): Call<ResponseBody>
    @POST("/v1/c/messages/{externalId}")
    fun fetchMessagesByExternalId(
        @Path("externalId") externalId: String
    ): Call<List<NtfyMessage>>
    @POST("/v1/c/messages/{externalId}/{topic}")
    fun fetchTopicMessagesByExternalId(
        @Path("externalId") externalId: String,
        @Path("topic") topic: String = "general"
    ): Call<List<NtfyMessage>>
    @POST("/v1/subscribers/auth")
    fun authenticateSubscriber(@Body body: UserAuth): Call<UserAuthResponse>
    @POST("/v1/subscribers/enable")
    fun initiateSubscription(@Body registration: TopicSubscription): Call<TopicSubscriptionResponse>
    @POST("/v1/devices")
    fun registerDevice(@Body registration: DeviceRegistration): Call<DeviceRegistrationResponse>
    @DELETE("/v1/devices/{deviceId}")
    fun deRegisterDevice(@Path("deviceId") deviceId: String): Call<DeviceDeRegisterResponse>
    @GET("/v1/devices")
    fun allRegisteredDevices(): Call<List<DeviceRegistrationResponse>>
    @POST("device/token")
    fun updateToken(@Body tokenUpdate: TokenUpdate): Call<ResponseBody>

    companion object {
        fun create(baseUrl: String, apiKey: String? = null): KeosPushApi {
            val client = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val original = chain.request()
                    val request = original.newBuilder().apply {
                        header("Content-Type", "application/json")
                        apiKey?.let { header("Authorization", "Bearer $it") }
                        method(original.method, original.body)
                    }.build()
                    chain.proceed(request)
                }
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(GsonConverterFactory.create())
                .build()

            return retrofit.create(KeosPushApi::class.java)
        }
    }
}