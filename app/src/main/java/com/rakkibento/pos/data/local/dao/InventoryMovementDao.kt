package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryMovementDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(movement: InventoryMovementEntity)

    @Query("SELECT * FROM inventory_movements ORDER BY created_at DESC")
    fun getAllMovements(): Flow<List<InventoryMovementEntity>>

    @Query("SELECT * FROM inventory_movements WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedMovements(): List<InventoryMovementEntity>

    @Query("UPDATE inventory_movements SET last_synced = :timestamp WHERE movement_id = :movementId")
    suspend fun markAsSynced(movementId: String, timestamp: Long)

    @Query("SELECT * FROM inventory_movements WHERE movement_id = :id")
    suspend fun getMovementById(id: String): InventoryMovementEntity?
}
