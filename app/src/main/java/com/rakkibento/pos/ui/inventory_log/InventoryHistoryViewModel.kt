package com.rakkibento.pos.ui.inventory_log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.*
import com.rakkibento.pos.data.local.dao.InventoryMovementDao
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.withContext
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

    private val allIngredients = ingredientDao.getAllIngredientsFlow()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val inventoryHistory: Flow<PagingData<MovementWithIngredientName>> = combine(
        _startDate, _endDate, _sortColumn, _sortOrder
    ) { s, e, c, o ->
        FilterParams(s, e, c, o)
    }.flatMapLatest { params ->
        val endOfDay = withContext(Dispatchers.Default) {
            params.endDate?.let {
                Calendar.getInstance().apply {
                    timeInMillis = it
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
            } ?: params.startDate?.let {
                Calendar.getInstance().apply {
                    timeInMillis = it
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
            }
        }

        Pager(
            config = PagingConfig(pageSize = 20, enablePlaceholders = false, initialLoadSize = 40),
            pagingSourceFactory = {
                inventoryMovementDao.getFilteredMovements(
                    startDate = params.startDate,
                    endDate = endOfDay,
                    sortColumn = params.sortColumn.name,
                    isDesc = if (params.sortOrder == SortOrder.DESC) 1 else 0
                )
            }
        ).flow.map { pagingData ->
            val ingredientMap = allIngredients.value.associateBy({ it.firebaseId }, { it.name })
            pagingData.map { mov ->
                MovementWithIngredientName(
                    movement = mov,
                    ingredientName = ingredientMap[mov.ingredientId] ?: "Unknown Item"
                )
            }
        }.flowOn(Dispatchers.Default)
    }.cachedIn(viewModelScope)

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
