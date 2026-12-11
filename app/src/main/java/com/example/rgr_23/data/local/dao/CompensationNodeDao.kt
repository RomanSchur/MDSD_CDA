package com.example.rgr_23.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.rgr_23.data.local.entity.CompensationNodeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CompensationNodeDao {
    @Query("SELECT * FROM compensation_nodes ORDER BY isActive DESC, name ASC")
    fun observeAll(): Flow<List<CompensationNodeEntity>>

    @Query("SELECT * FROM compensation_nodes WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<CompensationNodeEntity?>

    @Query("SELECT * FROM compensation_nodes WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): CompensationNodeEntity?

    @Query("SELECT * FROM compensation_nodes")
    suspend fun getAllOnce(): List<CompensationNodeEntity>

    @Query("SELECT COUNT(*) FROM compensation_nodes")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(node: CompensationNodeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(nodes: List<CompensationNodeEntity>)

    @Query("UPDATE compensation_nodes SET isActive = 0")
    suspend fun clearActiveFlags()

    @Query("UPDATE compensation_nodes SET isActive = 1 WHERE id = :nodeId")
    suspend fun markActive(nodeId: String)

    @Transaction
    suspend fun setActiveNode(nodeId: String) {
        clearActiveFlags()
        markActive(nodeId)
    }

    @Query("UPDATE compensation_nodes SET mode = :mode WHERE id = :nodeId")
    suspend fun updateMode(nodeId: String, mode: String)

    @Query("DELETE FROM compensation_nodes WHERE id = :nodeId AND isActive = 0")
    suspend fun deleteInactiveById(nodeId: String): Int
}
