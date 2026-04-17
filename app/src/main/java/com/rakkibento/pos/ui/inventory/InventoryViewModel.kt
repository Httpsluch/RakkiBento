package com.rakkibento.pos.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rakkibento.pos.data.local.dao.AuditLogDao
import com.rakkibento.pos.data.local.dao.IngredientDao
import com.rakkibento.pos.data.local.dao.InventoryMovementDao
import com.rakkibento.pos.data.local.dao.UserSessionDao
import com.rakkibento.pos.data.local.entities.AuditLogEntity
import com.rakkibento.pos.data.local.entities.IngredientEntity
import com.rakkibento.pos.data.local.entities.InventoryMovementEntity
import com.rakkibento.pos.utils.FirebaseUUIDGenerator.generateFirestoreId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


class InventoryViewModel(
    private val ingredientDao: IngredientDao,
    private val inventoryMovementDao: InventoryMovementDao,
    private val auditLogDao: AuditLogDao,
    private val userSessionDao: UserSessionDao
) : ViewModel() {

    val ingredients: StateFlow<List<IngredientEntity>> =
        ingredientDao.getAllIngredientsFlow()
            .map { list ->
                list.sortedWith(compareByDescending<IngredientEntity> { it.isActive }.thenBy { it.name.lowercase() })
            }
            .flowOn(Dispatchers.Default)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    fun restockIngredient(firebaseId: String, quantity: Double) {
        if (quantity <= 0) return
        
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            ingredientDao.updateStock(firebaseId, quantity, now)
            val ingredient = ingredientDao.getIngredientByFirebaseId(firebaseId)
            ingredient?.let {
                // Record inventory movement
                val movementId = generateFirestoreId()
                val movement = InventoryMovementEntity(
                    movementId = movementId,
                    ingredientId = firebaseId,
                    movementType = "restock",
                    quantity = quantity,
                    referenceId = null,
                    reason = "Restock: ${it.name}",
                    createdAt = now,
                    lastUpdated = now
                )
                inventoryMovementDao.insertOrUpdate(movement)

                // Audit Log
                auditLogDao.insertOrUpdate(AuditLogEntity(
                    logId = generateFirestoreId(),
                    userId = userId,
                    action = "RESTOCK_INGREDIENT",
                    description = "Restocked ${it.name}: +$quantity ${it.unit}",
                    relatedTable = "ingredients",
                    relatedId = firebaseId,
                    lastUpdated = now
                ))
            }
        }
    }

    fun addIngredient(name: String, quantity: Double, reorder: Double, extraPrice: Double) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        if (quantity < 0) return
        if (reorder < 0) return

        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            val existingIngredient = ingredients.value.find { it.name.equals(trimmedName, ignoreCase = true) }
            if (existingIngredient != null) return@launch

            var newId: String
            while (true) {
                newId = generateFirestoreId()
                if (!ingredientDao.isIngredientIdTaken(newId)) break
            }
            
            val newIngredient = IngredientEntity(
                firebaseId = newId,
                name = trimmedName,
                unit = "pcs",
                stockQty = quantity,
                reorderLevel = reorder,
                extraPrice = extraPrice,
                isActive = 1,
                lastUpdated = now
            )
            ingredientDao.insertOrUpdate(newIngredient)

            // Record initial inventory movement if quantity > 0
            if (quantity > 0) {
                val movementId = generateFirestoreId()
                val movement = InventoryMovementEntity(
                    movementId = movementId,
                    ingredientId = newId,
                    movementType = "initial",
                    quantity = quantity,
                    referenceId = null,
                    reason = "Initial Stock: $trimmedName",
                    createdAt = now,
                    lastUpdated = now
                )
                inventoryMovementDao.insertOrUpdate(movement)
            }

            // Audit Log
            auditLogDao.insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "ADD_INGREDIENT",
                description = "Added new ingredient: $trimmedName with initial stock $quantity",
                relatedTable = "ingredients",
                relatedId = newId,
                lastUpdated = now
            ))
        }
    }

    fun updateIngredient(firebaseId: String, name: String, unit: String, quantity: Double, reorder: Double, extraPrice: Double) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            val existing = ingredientDao.getIngredientByFirebaseId(firebaseId) ?: return@launch
            
            val updated = existing.copy(
                name = name,
                unit = unit,
                stockQty = quantity,
                reorderLevel = reorder,
                extraPrice = extraPrice,
                lastUpdated = now
            )
            ingredientDao.updateIngredient(updated)

            // Audit Log
            auditLogDao.insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = "UPDATE_INGREDIENT",
                description = "Updated ingredient details for $name (Stock: $quantity)",
                relatedTable = "ingredients",
                relatedId = firebaseId,
                lastUpdated = now
            ))
        }
    }

    fun toggleIngredientStatus(firebaseId: String) {
        viewModelScope.launch {
            val existing = ingredientDao.getIngredientByFirebaseId(firebaseId) ?: return@launch
            val now = System.currentTimeMillis()
            val userId = userSessionDao.getActiveSessions().firstOrNull()?.firebaseUid ?: ""
            
            val newIsActive = if (existing.isActive == 1) 0 else 1
            val action = if (newIsActive == 1) "ACTIVATE_INGREDIENT" else "ARCHIVE_INGREDIENT"
            val desc = if (newIsActive == 1) "Activated ingredient: ${existing.name}" else "Archived ingredient: ${existing.name}"

            if (existing.isActive == 1) {
                ingredientDao.archiveIngredient(firebaseId, now)
            } else {
                ingredientDao.updateIngredient(existing.copy(isActive = 1, lastUpdated = now))
            }

            // Audit Log
            auditLogDao.insertOrUpdate(AuditLogEntity(
                logId = generateFirestoreId(),
                userId = userId,
                action = action,
                description = desc,
                relatedTable = "ingredients",
                relatedId = firebaseId,
                lastUpdated = now
            ))
        }
    }
}
