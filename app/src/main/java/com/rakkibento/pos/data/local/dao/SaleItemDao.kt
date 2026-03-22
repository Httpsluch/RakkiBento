package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.SaleItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("SELECT * FROM sale_items WHERE sale_id = :saleId")
    fun getItemsForSale(saleId: String): Flow<List<SaleItemEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM sale_items WHERE sale_item_id = :id)")
    suspend fun isSaleItemIdTaken(id: String): Boolean

    @Query("SELECT * FROM sale_items WHERE sale_item_id = :id")
    suspend fun getSaleItemById(id: String): SaleItemEntity?
}
