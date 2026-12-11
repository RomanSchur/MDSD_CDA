package com.example.rgr_23.data.remote

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

interface ApiClientProvider {
    fun getService(baseUrl: String): CompensationApiService
}

class ApiClientFactory : ApiClientProvider {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .writeTimeout(5, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var cachedUrl: String? = null

    @Volatile
    private var cachedService: CompensationApiService? = null

    override fun getService(baseUrl: String): CompensationApiService {
        val safeUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        if (cachedUrl == safeUrl && cachedService != null) {
            return cachedService!!
        }
        return synchronized(this) {
            if (cachedUrl == safeUrl && cachedService != null) {
                cachedService!!
            } else {
                val retrofit = Retrofit.Builder()
                    .baseUrl(safeUrl)
                    .client(httpClient)
                    .addConverterFactory(GsonConverterFactory.create())
                    .build()
                val service = retrofit.create(CompensationApiService::class.java)
                cachedUrl = safeUrl
                cachedService = service
                service
            }
        }
    }
}
