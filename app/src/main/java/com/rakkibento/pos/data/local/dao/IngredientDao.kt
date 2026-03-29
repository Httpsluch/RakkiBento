package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.IngredientEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface IngredientDao {
    @Query("SELECT * FROM ingredients WHERE is_active = 1 ORDER BY name COLLATE NOCASE ASC")
    fun getAllActiveIngredients(): Flow<List<IngredientEntity>>

    @Query("SELECT * FROM ingredients")
    fun getAllIngredientsFlow(): Flow<List<IngredientEntity>>

    @Query("SELECT * FROM ingredients WHERE firebase_id = :firebaseId LIMIT 1")
    suspend fun getIngredientByFirebaseId(firebaseId: String): IngredientEntity?

    @Query("SELECT * FROM ingredients WHERE stock_qty <= reorder_level AND is_active = 1")
    fun getLowStockIngredients(): Flow<List<IngredientEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(ingredient: IngredientEntity)

    @Update
    suspend fun updateIngredient(ingredient: IngredientEntity)

    @Query("UPDATE ingredients SET stock_qty = stock_qty + :quantity, last_updated = :timestamp WHERE firebase_id = :firebaseId")
    suspend fun updateStock(firebaseId: String, quantity: Double, timestamp: Long)

    @Query("UPDATE ingredients SET is_active = 0, last_updated = :timestamp WHERE firebase_id = :firebaseId")
    suspend fun archiveIngredient(firebaseId: String, timestamp: Long)

    @Query("SELECT * FROM ingredients WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedIngredients(): List<IngredientEntity>

    @Query("UPDATE ingredients SET last_synced = :timestamp WHERE firebase_id = :firebaseId")
    suspend fun updateLastSynced(firebaseId: String, timestamp: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM ingredients WHERE firebase_id = :id)")
    suspend fun isIngredientIdTaken(id: String): Boolean
}
