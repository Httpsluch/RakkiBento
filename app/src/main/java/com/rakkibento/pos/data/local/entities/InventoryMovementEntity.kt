package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "inventory_movements",
    foreignKeys = [
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["firebase_id"],
            childColumns = ["ingredient_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["ingredient_id"])]
)
data class InventoryMovementEntity(
    @PrimaryKey
    @ColumnInfo(name = "movement_id") val movementId: String,
    @ColumnInfo(name = "ingredient_id") val ingredientId: String,
    @ColumnInfo(name = "movement_type") val movementType: String, // 'sale', 'stock_in', 'adjustment', 'waste'
    val quantity: Double,
    @ColumnInfo(name = "reference_id") val referenceId: String? = null,
    val reason: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
