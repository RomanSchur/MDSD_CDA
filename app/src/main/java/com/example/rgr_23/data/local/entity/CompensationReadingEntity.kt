package com.example.rgr_23.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "compensation_readings",
    foreignKeys = [
        ForeignKey(
            entity = CompensationNodeEntity::class,
            parentColumns = ["id"],
            childColumns = ["nodeId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["nodeId"]), Index(value = ["timestamp"])]
)
data class CompensationReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
    val mode: String
)
