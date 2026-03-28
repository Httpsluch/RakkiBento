package com.rakkibento.pos.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.rakkibento.pos.data.local.entities.SaleItemCustomizationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleItemCustomizationDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomizations(customizations: List<SaleItemCustomizationEntity>)

    @Query("SELECT * FROM sale_item_customizations WHERE sale_item_id = :saleItemId")
    fun getCustomizationsForItem(saleItemId: String): Flow<List<SaleItemCustomizationEntity>>

    @Query("SELECT * FROM sale_item_customizations WHERE sale_item_id = :saleItemId")
    suspend fun getCustomizationsForItemSync(saleItemId: String): List<SaleItemCustomizationEntity>

    @Query("SELECT sic.* FROM sale_item_customizations sic JOIN sale_items si ON sic.sale_item_id = si.sale_item_id JOIN sales s ON si.sale_id = s.sale_id WHERE s.created_at >= :start AND s.created_at <= :end AND LOWER(s.fulfillment_status) = 'completed'")
    suspend fun getCompletedCustomizationsForDay(start: Long, end: Long): List<SaleItemCustomizationEntity>

    @Query("SELECT sic.* FROM sale_item_customizations sic JOIN sale_items si ON sic.sale_item_id = si.sale_item_id JOIN sales s ON si.sale_id = s.sale_id WHERE s.created_at >= :start AND s.created_at <= :end AND LOWER(s.fulfillment_status) = 'completed'")
    fun getCompletedCustomizationsForDayFlow(start: Long, end: Long): Flow<List<SaleItemCustomizationEntity>>
}
