package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sales",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["firebase_uid"],
            childColumns = ["user_id"]
        )
    ],
    indices = [Index(value = ["user_id"])]
)
data class SaleEntity(
    @PrimaryKey
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "receipt_no") val receiptNo: String,
    @ColumnInfo(name = "order_number") val orderNumber: Int = 0,
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "payment_method") val paymentMethod: String, // 'cash', 'qr_code'
    @ColumnInfo(name = "status") val status: String, // 'paid', 'voided'
    @ColumnInfo(name = "fulfillment_status") val fulfillmentStatus: String = "processing", // 'processing', 'completed', 'canceled'
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
