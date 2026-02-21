package com.rakkibento.pos.data.local.relations

import androidx.room.Embedded
import androidx.room.Relation
import com.rakkibento.pos.data.local.entities.SaleEntity
import com.rakkibento.pos.data.local.entities.SaleItemEntity

data class SaleWithItems(
    @Embedded val sale: SaleEntity,
    @Relation(
        parentColumn = "sale_id",
        entityColumn = "sale_id"
    )
    val items: List<SaleItemEntity>
)
