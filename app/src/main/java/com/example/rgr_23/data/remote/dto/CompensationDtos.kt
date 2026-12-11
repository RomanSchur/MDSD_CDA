package com.example.rgr_23.data.remote.dto

data class NodeDto(
    val id: String,
    val name: String,
    val unitType: String,
    val ratedKvar: Double,
    val totalSteps: Int,
    val nominalVoltageV: Double,
    val mode: String
)

data class TelemetryDto(
    val nodeId: String,
    val timestamp: Long,
    val powerFactor: Double,
    val tanPhi: Double,
    val activePowerKw: Double,
    val reactivePowerKvar: Double,
    val compensatedKvar: Double,
    val netReactiveKvar: Double,
    val apparentPowerKva: Double,
    val lineVoltageV: Double,
    val lineCurrentA: Double,
    val thdVoltagePct: Double,
    val activeSteps: Int,
    val totalSteps: Int,
    val mode: String
)

data class ControlCommandRequest(
    val mode: String,
    val manualSteps: Int? = null
)

data class ForecastResponseDto(
    val nodeId: String,
    val points: List<ForecastPointDto>
)

data class ForecastPointDto(
    val hourLabel: String,
    val predictedLoadKvar: Double,
    val recommendedSteps: Int,
    val expectedPowerFactor: Double,
    val riskLevel: String
)
