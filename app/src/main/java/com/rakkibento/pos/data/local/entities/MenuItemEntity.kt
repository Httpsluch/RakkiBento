package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "menu_items",
    indices = [Index(value = ["firebase_id"], unique = true)]
)
data class MenuItemEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id") val id: Int = 0,
    @ColumnInfo(name = "firebase_id") val firebaseId: String,
    val name: String,
    val price: Double,
    val category: String?,
    @ColumnInfo(name = "image_url") val imageUrl: String?, // Cloudinary URL
    @ColumnInfo(name = "image_path") val imagePath: String?, // Local file path
    @ColumnInfo(name = "is_active") val isActive: Int = 1,
    @ColumnInfo(name = "sort_order") val sortOrder: Int? = null,
    @ColumnInfo(name = "last_updated") val lastUpdated: Long,
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null,
    @ColumnInfo(name = "image_last_synced") val imageLastSynced: Long? = null
) {
    @Ignore
    var stockStatus: StockStatus = StockStatus.IN_STOCK
    
    @Ignore
    var availableQuantity: Int = 0
}

enum class StockStatus {
    IN_STOCK,
    LOW_STOCK,
    NO_STOCK
}
