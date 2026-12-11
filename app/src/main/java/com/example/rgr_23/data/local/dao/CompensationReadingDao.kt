package com.example.rgr_23.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.rgr_23.data.local.entity.CompensationReadingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompensationReadingDao {
    @Query("SELECT * FROM compensation_readings WHERE nodeId = :nodeId ORDER BY timestamp DESC LIMIT 1")
    fun observeLatestForNode(nodeId: String): Flow<CompensationReadingEntity?>

    @Query("SELECT * FROM compensation_readings WHERE nodeId = :nodeId ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentForNode(nodeId: String, limit: Int = 30): Flow<List<CompensationReadingEntity>>

    @Query("SELECT * FROM compensation_readings ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getAllRecentOnce(limit: Int = 200): List<CompensationReadingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reading: CompensationReadingEntity): Long

    @Query("DELETE FROM compensation_readings WHERE nodeId = :nodeId AND id NOT IN (SELECT id FROM compensation_readings WHERE nodeId = :nodeId ORDER BY timestamp DESC LIMIT :keepCount)")
    suspend fun trimOldReadings(nodeId: String, keepCount: Int = 120)
}
