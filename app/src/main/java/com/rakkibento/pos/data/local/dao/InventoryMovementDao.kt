package com.rakkibento.pos.data.local.dao

import androidx.paging.PagingSource
import androidx.room.*
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity

@Dao
interface InventoryMovementDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(movement: InventoryMovementEntity)

    @Query("""
        SELECT * FROM inventory_movements 
        WHERE (:startDate IS NULL OR created_at >= :startDate) 
        AND (:endDate IS NULL OR created_at <= :endDate) 
        ORDER BY 
            CASE WHEN :sortColumn = 'ITEM' AND :isDesc = 1 THEN ingredient_id END DESC,
            CASE WHEN :sortColumn = 'ITEM' AND :isDesc = 0 THEN ingredient_id END ASC,
            CASE WHEN :sortColumn = 'TYPE' AND :isDesc = 1 THEN movement_type END DESC,
            CASE WHEN :sortColumn = 'TYPE' AND :isDesc = 0 THEN movement_type END ASC,
            CASE WHEN :sortColumn = 'QTY' AND :isDesc = 1 THEN quantity END DESC,
            CASE WHEN :sortColumn = 'QTY' AND :isDesc = 0 THEN quantity END ASC,
            CASE WHEN :sortColumn = 'DATE' AND :isDesc = 1 THEN created_at END DESC,
            CASE WHEN :sortColumn = 'DATE' AND :isDesc = 0 THEN created_at END ASC,
            created_at DESC
    """)
    fun getFilteredMovements(
        startDate: Long?,
        endDate: Long?,
        sortColumn: String,
        isDesc: Int
    ): PagingSource<Int, InventoryMovementEntity>

    @Query("SELECT * FROM inventory_movements WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedMovements(): List<InventoryMovementEntity>

    @Query("UPDATE inventory_movements SET last_synced = :timestamp WHERE movement_id = :movementId")
    suspend fun markAsSynced(movementId: String, timestamp: Long)

    @Query("SELECT * FROM inventory_movements WHERE movement_id = :id")
    suspend fun getMovementById(id: String): InventoryMovementEntity?

    @Query("SELECT * FROM inventory_movements WHERE reference_id = :saleId AND movement_type = :type")
    suspend fun getMovementsByReferenceAndType(saleId: String, type: String): List<InventoryMovementEntity>
}
