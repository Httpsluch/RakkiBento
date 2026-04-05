package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.MenuItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MenuItemDao {
    @Query("SELECT * FROM menu_items WHERE is_active = 1 ORDER BY sort_order ASC, name ASC")
    fun getAllActiveMenuItems(): Flow<List<MenuItemEntity>>

    @Query("SELECT * FROM menu_items ORDER BY is_active DESC, sort_order ASC, name ASC")
    fun getAllMenuItems(): Flow<List<MenuItemEntity>>

    @Query("SELECT * FROM menu_items WHERE firebase_id = :firebaseId LIMIT 1")
    suspend fun getMenuItemByFirebaseId(firebaseId: String): MenuItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(menuItem: MenuItemEntity)

    @Update
    suspend fun updateMenuItem(menuItem: MenuItemEntity)

    @Delete
    suspend fun deleteMenuItem(menuItem: MenuItemEntity)

    @Query("UPDATE menu_items SET is_active = 0 WHERE firebase_id = :firebaseId")
    suspend fun archiveMenuItem(firebaseId: String)

    @Query("UPDATE menu_items SET is_active = 1 WHERE firebase_id = :firebaseId")
    suspend fun activateMenuItem(firebaseId: String)

    @Query("SELECT * FROM menu_items WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedMenuItems(): List<MenuItemEntity>

    @Query("SELECT * FROM menu_items WHERE image_path IS NOT NULL AND (image_last_synced IS NULL OR last_updated > image_last_synced)")
    suspend fun getUnsyncedImages(): List<MenuItemEntity>

    @Query("UPDATE menu_items SET last_synced = :timestamp WHERE firebase_id = :firebaseId")
    suspend fun updateLastSynced(firebaseId: String, timestamp: Long)

    @Query("UPDATE menu_items SET image_last_synced = :timestamp, image_url = :imageUrl WHERE firebase_id = :firebaseId")
    suspend fun updateImageSynced(firebaseId: String, imageUrl: String, timestamp: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM menu_items WHERE firebase_id = :firebaseId)")
    suspend fun isMenuItemIdTaken(firebaseId: String): Boolean
}
