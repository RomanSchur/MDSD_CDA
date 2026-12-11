package com.example.rgr_23.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.rgr_23.data.local.entity.CompensationEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompensationEventDao {
    @Query("SELECT * FROM compensation_events ORDER BY timestamp DESC LIMIT 100")
    fun observeAll(): Flow<List<CompensationEventEntity>>

    @Query("SELECT * FROM compensation_events WHERE nodeId = :nodeId AND category = :category ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestByCategory(nodeId: String, category: String): CompensationEventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: CompensationEventEntity): Long

    @Query("UPDATE compensation_events SET acknowledged = 1 WHERE id = :eventId")
    suspend fun acknowledge(eventId: Long)

    @Query("UPDATE compensation_events SET acknowledged = 1 WHERE acknowledged = 0")
    suspend fun acknowledgeAll()
}
