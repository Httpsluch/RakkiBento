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
}
