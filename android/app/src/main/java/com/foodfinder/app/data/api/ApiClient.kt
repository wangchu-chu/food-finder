package com.foodfinder.app.data.api

import com.foodfinder.app.data.ServerConfig
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory

object ApiClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .addInterceptor { chain ->
            val request = chain.request().newBuilder()
                .addHeader("ngrok-skip-browser-warning", "1")
                .build()
            chain.proceed(request)
        }
        .build()

    @Volatile
    private var retrofit: Retrofit? = null

    @Volatile
    var api: FoodFinderApi? = null
        private set

    fun init(context: android.content.Context) {
        val url = ServerConfig.getUrl(context)
        retrofit = Retrofit.Builder()
            .baseUrl(if (url.endsWith("/")) url else "$url/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
        api = retrofit!!.create(FoodFinderApi::class.java)
    }

    fun requireApi(): FoodFinderApi {
        return api ?: throw IllegalStateException("ApiClient not initialized. Call init(context) first.")
    }
}
