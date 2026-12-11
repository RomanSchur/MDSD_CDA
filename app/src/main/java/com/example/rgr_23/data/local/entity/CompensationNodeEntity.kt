package com.example.rgr_23.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "compensation_nodes")
data class CompensationNodeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val unitType: String,
    val ratedKvar: Double,
    val totalSteps: Int,
    val nominalVoltageV: Double,
    val mode: String,
    val isActive: Boolean
)
