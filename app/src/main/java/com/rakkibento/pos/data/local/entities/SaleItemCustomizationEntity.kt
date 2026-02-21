package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sale_item_customizations",
    foreignKeys = [
        ForeignKey(
            entity = SaleItemEntity::class,
            parentColumns = ["sale_item_id"],
            childColumns = ["sale_item_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["firebase_id"],
            childColumns = ["ingredient_id"]
        )
    ],
    indices = [
        Index(value = ["sale_item_id"]),
        Index(value = ["ingredient_id"])
    ]
)
data class SaleItemCustomizationEntity(
    @PrimaryKey
    @ColumnInfo(name = "customization_id") val customizationId: String,
    @ColumnInfo(name = "sale_item_id") val saleItemId: String,
    @ColumnInfo(name = "ingredient_id") val ingredientId: String,
    val action: String, // 'add', 'remove', 'extra', 'less'
    val quantity: Double,
    @ColumnInfo(name = "price_change") val priceChange: Double = 0.0,
    val description: String? = null
)
