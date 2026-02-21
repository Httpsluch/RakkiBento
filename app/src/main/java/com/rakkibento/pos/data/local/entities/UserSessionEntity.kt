package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "user_sessions",
    indices = [
        Index(value = ["session_id"], unique = true),
        Index(value = ["firebase_uid"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["firebase_uid"],
            childColumns = ["firebase_uid"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class UserSessionEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "session_id") val sessionId: String, // Firestore document ID
    @ColumnInfo(name = "firebase_uid") val firebaseUid: String,
    @ColumnInfo(name = "login_time") val loginTime: Long,
    @ColumnInfo(name = "logout_time") val logoutTime: Long? = null,
    @ColumnInfo(name = "device_id") val deviceId: String? = null,
    @ColumnInfo(name = "last_updated") val lastUpdated: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
