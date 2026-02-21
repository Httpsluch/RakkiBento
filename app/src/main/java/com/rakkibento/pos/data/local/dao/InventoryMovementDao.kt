package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryMovementDao {
    @Insert
    suspend fun insertMovement(movement: InventoryMovementEntity)

    @Query("SELECT * FROM inventory_movements WHERE ingredient_id = :ingredientId ORDER BY created_at DESC")
    fun getMovementsForIngredient(ingredientId: String): Flow<List<InventoryMovementEntity>>

    @Query("SELECT * FROM inventory_movements WHERE synced = 0")
    suspend fun getUnsyncedMovements(): List<InventoryMovementEntity>
}
