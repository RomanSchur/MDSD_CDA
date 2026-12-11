package com.example.rgr_23.data.remote

import com.example.rgr_23.data.remote.dto.ControlCommandRequest
import com.example.rgr_23.data.remote.dto.ForecastResponseDto
import com.example.rgr_23.data.remote.dto.NodeDto
import com.example.rgr_23.data.remote.dto.TelemetryDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

interface CompensationApiService {
    @GET("api/v1/nodes")
    suspend fun getNodes(): List<NodeDto>

    @GET("api/v1/nodes/{id}/telemetry")
    suspend fun getTelemetry(@Path("id") nodeId: String): TelemetryDto

    @POST("api/v1/nodes/{id}/control")
    suspend fun sendControl(
        @Path("id") nodeId: String,
        @Body command: ControlCommandRequest
    ): TelemetryDto

    @GET("api/v1/nodes/{id}/forecast")
    suspend fun getForecast(@Path("id") nodeId: String): ForecastResponseDto
}
