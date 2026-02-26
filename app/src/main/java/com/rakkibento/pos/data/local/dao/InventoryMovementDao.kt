package com.rakkibento.pos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryMovementDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMovement(movement: InventoryMovementEntity)

    @Query("SELECT * FROM inventory_movements ORDER BY created_at DESC")
    fun getAllMovements(): Flow<List<InventoryMovementEntity>>

    @Query("SELECT * FROM inventory_movements WHERE last_synced IS NULL")
    suspend fun getUnsyncedMovements(): List<InventoryMovementEntity>

    @Query("UPDATE inventory_movements SET last_synced = :timestamp WHERE movement_id = :movementId")
    suspend fun markAsSynced(movementId: String, timestamp: Long)
}
