package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activity_logs",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["firebase_uid"],
            childColumns = ["user_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["user_id"])]
)
data class ActivityLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "log_id") val logId: String,
    @ColumnInfo(name = "user_id") val userId: String,
    val action: String,
    @ColumnInfo(name = "related_table") val relatedTable: String? = null,
    @ColumnInfo(name = "related_id") val relatedId: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_updated") val lastUpdated: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
