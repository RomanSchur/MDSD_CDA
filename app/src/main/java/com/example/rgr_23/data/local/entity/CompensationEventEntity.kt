package com.example.rgr_23.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "compensation_events",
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
data class CompensationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nodeId: String,
    val timestamp: Long,
    val severity: String, // CRITICAL, WARNING, INFO
    val category: String, // LOW_COS_PHI, OVERCOMPENSATION, HIGH_THD, VOLTAGE_DEVIATION, MODE_CHANGE
    val message: String,
    val acknowledged: Boolean = false
)
