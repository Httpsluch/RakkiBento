package com.rakkibento.pos.ui.inventory_log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.InventoryMovementDao
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import com.rakkibento.pos.ui.audit_log.AuditLogViewModel
import kotlinx.coroutines.flow.*
import java.util.*

class InventoryHistoryViewModel(
    private val inventoryMovementDao: InventoryMovementDao,
    private val ingredientDao: IngredientDao
) : ViewModel() {

    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate = _endDate.asStateFlow()

    private val _sortColumn = MutableStateFlow(InventoryColumn.DATE)
    val sortColumn = _sortColumn.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.DESC)
    val sortOrder = _sortOrder.asStateFlow()

    val inventoryHistory: StateFlow<List<MovementWithIngredientName>> = combine(
        inventoryMovementDao.getAllMovements(),
        ingredientDao.getAllIngredientsFlow(),
        combine(_startDate, _endDate, _sortColumn, _sortOrder) { s, e, c, o ->
            FilterParams(s, e, c, o)
        }
    ) { movements, ingredients, params ->
        if (movements.isEmpty()) return@combine emptyList<MovementWithIngredientName>()

        val ingredientMap = ingredients.associateBy({ it.firebaseId }, { it.name })

        var filtered = movements.map { mov ->
            MovementWithIngredientName(
                movement = mov,
                ingredientName = ingredientMap[mov.ingredientId] ?: "Unknown Item"
            )
        }

        if (params.startDate != null) {
            filtered = filtered.filter { it.movement.createdAt >= params.startDate }
            if (params.endDate != null) {
                val endOfDay = Calendar.getInstance().apply {
                    timeInMillis = params.endDate
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                filtered = filtered.filter { it.movement.createdAt <= endOfDay }
            }
        }

        if (params.sortOrder == SortOrder.NONE) {
            return@combine filtered.sortedByDescending { it.movement.createdAt }
        }

        val desc = params.sortOrder == SortOrder.DESC
        when (params.sortColumn) {
            InventoryColumn.ITEM -> if (desc) filtered.sortedByDescending { it.ingredientName } else filtered.sortedBy { it.ingredientName }
            InventoryColumn.TYPE -> if (desc) filtered.sortedByDescending { it.movement.movementType } else filtered.sortedBy { it.movement.movementType }
            InventoryColumn.QTY -> if (desc) filtered.sortedByDescending { it.movement.quantity } else filtered.sortedBy { it.movement.quantity }
            InventoryColumn.REASON -> if (desc) filtered.sortedByDescending { it.movement.reason ?: "" } else filtered.sortedBy { it.movement.reason ?: "" }
            InventoryColumn.DATE -> if (desc) filtered.sortedByDescending { it.movement.createdAt } else filtered.sortedBy { it.movement.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onDateRangeSelected(start: Long?, end: Long?) {
        _startDate.value = start
        _endDate.value = end
    }

    fun onSortChange(column: InventoryColumn) {
        if (_sortColumn.value == column) {
            _sortOrder.value = when (_sortOrder.value){
                SortOrder.NONE -> SortOrder.DESC
                SortOrder.DESC -> SortOrder.ASC
                SortOrder.ASC -> SortOrder.NONE
            }
        } else {
            _sortColumn.value = column
            _sortOrder.value = SortOrder.DESC
        }

    }

    fun resetFilters() {
        _startDate.value = null
        _endDate.value = null
        _sortColumn.value = InventoryColumn.DATE
        _sortOrder.value = SortOrder.DESC
    }

    enum class InventoryColumn {
        ITEM, TYPE, QTY, REASON, DATE
    }

    enum class SortOrder {
        NONE, DESC, ASC
    }

    private data class FilterParams(
        val startDate: Long?,
        val endDate: Long?,
        val sortColumn: InventoryColumn,
        val sortOrder: SortOrder
    )
}

data class MovementWithIngredientName(
    val movement: InventoryMovementEntity,
    val ingredientName: String
)
