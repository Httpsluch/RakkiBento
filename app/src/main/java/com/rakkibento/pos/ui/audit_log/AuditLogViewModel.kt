package com.rakkibento.pos.ui.audit_log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.UserDao
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.data.local.entities.UserEntity
import kotlinx.coroutines.flow.*
import java.util.*

class AuditLogViewModel (
    private val auditLogDao: AuditLogDao,
    private val userDao: UserDao
) : ViewModel() {

    private val _startDate = MutableStateFlow<Long?>(null)
    val startDate = _startDate.asStateFlow()

    private val _endDate = MutableStateFlow<Long?>(null)
    val endDate = _endDate.asStateFlow()

    private val _sortColumn = MutableStateFlow(AuditLogColumn.DATE)
    val sortColumn = _sortColumn.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.DESC)
    val sortOrder = _sortOrder.asStateFlow()

    private val allStaff = userDao.getAllStaff()

    val auditLogs: StateFlow<List<AuditLogWithUsername>> = combine(
        auditLogDao.getAllLogs(),
        allStaff,
        combine(_startDate, _endDate, _sortColumn, _sortOrder) { s, e, c, o ->
            FilterParams(s,e,c,o)
        }
    ) { logs, users, params ->
        if (logs.isEmpty()) return@combine emptyList<AuditLogWithUsername>()

        val userMap = users.associateBy({ it.firebaseUid }, { it.username })

        var filteredLogs = logs.map { log ->
            AuditLogWithUsername(
                log = log,
                username = userMap[log.userId] ?: log.userId
            )
        }

        if (params.startDate != null) {
            filteredLogs = filteredLogs.filter { it.log.createdAt >= params.startDate }

            if (params.endDate != null) {
                val endOfDay = Calendar.getInstance().apply {
                    timeInMillis = params.endDate
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                filteredLogs = filteredLogs.filter { it.log.createdAt <= endOfDay }
            } else {
                val endOfStartDay = Calendar.getInstance().apply {
                    timeInMillis = params.startDate
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                filteredLogs = filteredLogs.filter { it.log.createdAt <= endOfStartDay }
            }
        }

        if (filteredLogs.isEmpty()) return@combine emptyList<AuditLogWithUsername>()

        if (params.sortOrder == SortOrder.NONE) return@combine filteredLogs.sortedByDescending { it.log.createdAt }

        val desc = params.sortOrder == SortOrder.DESC
        when (params.sortColumn) {
            AuditLogColumn.MODULE      -> if (desc) filteredLogs.sortedByDescending { it.log.relatedTable ?: "" } else filteredLogs.sortedBy { it.log.relatedTable ?: "" }
            AuditLogColumn.PERSON      -> if (desc) filteredLogs.sortedByDescending { it.username } else filteredLogs.sortedBy { it.username }
            AuditLogColumn.DESCRIPTION -> if (desc) filteredLogs.sortedByDescending { it.log.description ?: "" } else filteredLogs.sortedBy { it.log.description ?: "" }
            AuditLogColumn.ACTION      -> if (desc) filteredLogs.sortedByDescending { it.log.action } else filteredLogs.sortedBy { it.log.action }
            AuditLogColumn.DATE        -> if (desc) filteredLogs.sortedByDescending { it.log.createdAt } else filteredLogs.sortedBy { it.log.createdAt }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun onDateRangeSelected(start: Long?, end: Long?) {
        _startDate.value = start
        _endDate.value = end
    }

    fun onSortChange(column: AuditLogColumn) {
        if (_sortColumn.value == column) {
            _sortOrder.value = when (_sortOrder.value) {
                SortOrder.NONE -> SortOrder.DESC
                SortOrder.DESC  -> SortOrder.ASC
                SortOrder.ASC -> SortOrder.NONE
            }
        } else {
            _sortColumn.value = column
            _sortOrder.value = SortOrder.DESC
        }
    }

    enum class AuditLogColumn {
        MODULE, PERSON, DESCRIPTION, ACTION, DATE
    }

    fun resetFilters() {
        _startDate.value = null
        _endDate.value = null
        _sortColumn.value = AuditLogColumn.DATE
        _sortOrder.value = SortOrder.DESC
    }

    enum class SortOrder {
        NONE, DESC, ASC
    }

    private data class FilterParams(
        val startDate: Long?,
        val endDate: Long?,
        val sortColumn: AuditLogColumn,
        val sortOrder: SortOrder
    )
}

data class AuditLogWithUsername(
    val log: AuditLogEntity,
    val username: String
)
