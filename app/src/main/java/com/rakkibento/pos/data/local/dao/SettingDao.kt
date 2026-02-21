
package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.SettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE `key` = :key")
    suspend fun getSetting(key: String): SettingEntity?

    @Query("SELECT * FROM settings")
    fun getAllSettings(): Flow<List<SettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSetting(setting: SettingEntity)

    @Query("SELECT * FROM settings WHERE synced = 0 OR last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedSettings(): List<SettingEntity>

    @Query("UPDATE settings SET last_synced = :timestamp, synced = 1 WHERE `key` = :key")
    suspend fun updateLastSynced(key: String, timestamp: Long)

    @Query("UPDATE settings SET synced = 0, last_updated = :timestamp WHERE `key` = 'database_synced'")
    suspend fun markDatabaseAsUnsynced(timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE settings SET synced = 1, last_synced = :timestamp, last_updated = :timestamp WHERE `key` = 'database_synced'")
    suspend fun markDatabaseAsSynced(timestamp: Long = System.currentTimeMillis())
}
