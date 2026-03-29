package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ingredients",
    indices = [Index(value = ["firebase_id"], unique = true)]
)
data class IngredientEntity(
    @PrimaryKey
    @ColumnInfo(name = "firebase_id") val firebaseId: String,
    val name: String,
    val unit: String,
    @ColumnInfo(name = "stock_qty") val stockQty: Double = 0.0,
    @ColumnInfo(name = "reorder_level") val reorderLevel: Double = 0.0,
    @ColumnInfo(name = "extra_price") val extraPrice: Double = 0.0,
    @ColumnInfo(name = "is_active") val isActive: Int = 1,
    @ColumnInfo(name = "last_updated") val lastUpdated: Long,
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
