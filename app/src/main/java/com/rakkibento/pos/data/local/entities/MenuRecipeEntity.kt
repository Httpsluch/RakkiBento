package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "menu_recipes",
    foreignKeys = [
        ForeignKey(
            entity = MenuItemEntity::class,
            parentColumns = ["firebase_id"],
            childColumns = ["item_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IngredientEntity::class,
            parentColumns = ["firebase_id"],
            childColumns = ["ingredient_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["item_id"]),
        Index(value = ["ingredient_id"])
    ]
)
data class MenuRecipeEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "firebase_id") val firebaseId: String, // Firestore document ID
    @ColumnInfo(name = "item_id") val itemId: String, // firebaseId of the MenuItemEntity
    @ColumnInfo(name = "ingredient_id") val ingredientId: String, // firebaseId of the IngredientEntity
    @ColumnInfo(name = "quantity_required") val quantityRequired: Double
)
