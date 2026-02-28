
package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.SettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings WHERE `key` = :key")
    suspend fun getSetting(key: String): SettingEntity?

    @Query("SELECT * FROM settings WHERE `key` = :key")
    fun observeSetting(key: String): Flow<SettingEntity?>

    @Query("SELECT * FROM settings")
    fun getAllSettings(): Flow<List<SettingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSetting(setting: SettingEntity)

    @Query("SELECT * FROM settings WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedSettings(): List<SettingEntity>

    @Query("UPDATE settings SET last_synced = :timestamp WHERE `key` = :key")
    suspend fun updateLastSynced(key: String, timestamp: Long)

    @Transaction
    suspend fun prepareForSync(timestamp: Long = System.currentTimeMillis()) {
        val existing = getSetting("database_synced")
        if (existing == null) {
            saveSetting(SettingEntity("database_synced", timestamp.toString(), lastUpdated = timestamp, lastSynced = null))
        } else {
            updateSettingValueAndTimestamp("database_synced", timestamp.toString(), timestamp)
        }
    }

    @Query("UPDATE settings SET value = :value, last_updated = :timestamp WHERE `key` = :key")
    suspend fun updateSettingValueAndTimestamp(key: String, value: String, timestamp: Long)

    @Query("UPDATE settings SET last_synced = :timestamp, last_updated = :timestamp WHERE `key` = 'database_synced'")
    suspend fun markDatabaseAsSynced(timestamp: Long = System.currentTimeMillis())
}
