package com.rakkibento.pos.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sales",
    indices = [Index(value = ["user_id"])]
)
data class SaleEntity(
    @PrimaryKey
    @ColumnInfo(name = "sale_id") val saleId: String,
    @ColumnInfo(name = "receipt_no") val receiptNo: String,
    @ColumnInfo(name = "order_number") val orderNumber: Int = 0,
    @ColumnInfo(name = "total_amount") val totalAmount: Double,
    @ColumnInfo(name = "payment_method") val paymentMethod: String, 
    @ColumnInfo(name = "service_type") val serviceType: String = "dine_in",
    @ColumnInfo(name = "status") val status: String, 
    @ColumnInfo(name = "fulfillment_status") val fulfillmentStatus: String = "processing",
    @ColumnInfo(name = "cancel_reason") val cancelReason: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "finished_at") val finishedAt: Long? = null,
    @ColumnInfo(name = "user_id") val userId: String,
    @ColumnInfo(name = "last_updated") val lastUpdated: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "last_synced") val lastSynced: Long? = null
)
