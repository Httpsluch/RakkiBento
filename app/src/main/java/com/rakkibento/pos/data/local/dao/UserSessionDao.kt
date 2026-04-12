package com.rakkibento.pos.data.local.dao

import androidx.room.*
import com.rakkibento.pos.data.local.entities.UserSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserSessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(session: UserSessionEntity)

    @Update
    suspend fun updateSession(session: UserSessionEntity)

    @Query("UPDATE user_sessions SET logout_time = :timestamp, last_updated = :timestamp WHERE session_id = :sessionId")
    suspend fun endSession(sessionId: String, timestamp: Long)

    @Query("SELECT * FROM user_sessions WHERE firebase_uid = :firebaseUid ORDER BY login_time DESC LIMIT 1")
    suspend fun getLastSessionForUser(firebaseUid: String): UserSessionEntity?

    @Query("SELECT * FROM user_sessions WHERE logout_time IS NULL")
    suspend fun getActiveSessions(): List<UserSessionEntity>

    @Query("SELECT * FROM user_sessions WHERE logout_time IS NULL LIMIT 1")
    fun getActiveSessionFlow(): Flow<UserSessionEntity?>

    @Query("SELECT * FROM user_sessions")
    suspend fun getAllSessions(): List<UserSessionEntity>

    @Query("SELECT * FROM user_sessions WHERE last_synced IS NULL OR last_updated > last_synced")
    suspend fun getUnsyncedSessions(): List<UserSessionEntity>

    @Query("UPDATE user_sessions SET last_synced = :timestamp WHERE session_id = :sessionId")
    suspend fun updateLastSynced(sessionId: String, timestamp: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM user_sessions WHERE firebase_uid = :uid)")
    suspend fun isUidTaken(uid: String): Boolean

    @Query("UPDATE user_sessions SET last_updated = :timestamp WHERE logout_time IS NULL")
    suspend fun updateActiveSessionsActivity(timestamp: Long)
}
