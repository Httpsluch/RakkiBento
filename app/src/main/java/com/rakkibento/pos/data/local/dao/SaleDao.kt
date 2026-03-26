package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.SaleEntity
import com.rakkibento.pos.data.local.entities.SaleItemCustomizationEntity
import com.rakkibento.pos.data.local.entities.SaleItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity)

    @Query("SELECT * FROM sales ORDER BY created_at DESC")
    fun getAllSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales WHERE sale_id = :saleId")
    suspend fun getSaleById(saleId: String): SaleEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM sales WHERE sale_id = :saleId)")
    suspend fun isSaleIdTaken(saleId: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM sale_items WHERE sale_item_id = :saleItemId)")
    suspend fun isSaleItemIdTaken(saleItemId: String): Boolean

    @Query("SELECT * FROM sales WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedSales(): List<SaleEntity>

    @Query("UPDATE sales SET last_synced = :timestamp WHERE sale_id = :saleId")
    suspend fun markAsSynced(saleId: String, timestamp: Long)

    @Query("SELECT * FROM sale_items WHERE sale_id = :saleId")
    suspend fun getSaleItemsForSale(saleId: String): List<SaleItemEntity>

    @Query("SELECT * FROM sale_item_customizations WHERE sale_item_id = :saleItemId")
    suspend fun getCustomizationsForSaleItem(saleItemId: String): List<SaleItemCustomizationEntity>

    @Update
    suspend fun updateSale(sale: SaleEntity)

    @Query("SELECT COUNT(*) FROM sales WHERE created_at >= :startOfDay AND created_at <= :endOfDay")
    suspend fun getSalesCountForDay(startOfDay: Long, endOfDay: Long): Int

    @Query("SELECT * FROM sales WHERE created_at >= :startOfDay AND created_at <= :endOfDay")
    fun getSalesForDay(startOfDay: Long, endOfDay: Long): Flow<List<SaleEntity>>

    @Query("SELECT SUM(total_amount) FROM sales WHERE created_at >= :startOfDay AND created_at <= :endOfDay AND LOWER(fulfillment_status) = 'completed'")
    fun getTotalSalesAmountForDay(startOfDay: Long, endOfDay: Long): Flow<Double?>

    @Query("SELECT SUM(quantity) FROM sale_items si JOIN sales s ON si.sale_id = s.sale_id WHERE s.created_at >= :startOfDay AND s.created_at <= :endOfDay AND LOWER(s.fulfillment_status) = 'completed'")
    fun getTotalItemsSoldForDay(startOfDay: Long, endOfDay: Long): Flow<Double?>
}
