package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.UserEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): UserEntity?

    @Query("SELECT * FROM users WHERE firebase_uid = :firebaseUid LIMIT 1")
    suspend fun getUserByFirebaseId(firebaseUid: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Transaction
    suspend fun loginUser(firebaseUid: String, timestamp: Long) {
        updateLastLogin(firebaseUid, timestamp)
        markDatabaseAsUnsynced()
    }

    @Query("UPDATE users SET last_login = :timestamp, last_updated = :timestamp WHERE firebase_uid = :firebaseUid")
    suspend fun updateLastLogin(firebaseUid: String, timestamp: Long)

    @Query("UPDATE settings SET last_updated = :timestamp WHERE `key` = 'database_synced'")
    suspend fun markDatabaseAsUnsynced(timestamp: Long = System.currentTimeMillis())

    @Query("SELECT * FROM users WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedUsers(): List<UserEntity>
    
    @Query("UPDATE users SET last_synced = :timestamp WHERE firebase_uid = :firebaseUid")
    suspend fun updateLastSynced(firebaseUid: String, timestamp: Long)

    @Query("SELECT * FROM users WHERE role IN ('staff', 'manager', 'admin')")
    fun getAllStaff(): Flow<List<UserEntity>>

    @Query("SELECT COUNT(*) FROM users WHERE username = :username AND firebase_uid != :excludeUid")
    suspend fun countUsersWithUsername(username: String, excludeUid: String): Int
}
