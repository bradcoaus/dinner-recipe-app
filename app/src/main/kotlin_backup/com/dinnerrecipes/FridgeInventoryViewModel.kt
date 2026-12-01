// ViewModel for the fridge inventory screen
package com.dinnerrecipes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinnerrecipes.database.FridgeInventoryEntity
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.model.FridgeIngredient
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FridgeInventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val fridgeDao = RecipeDatabase.get(application).fridgeInventoryDao()

    val inventory: StateFlow<List<FridgeIngredient>> = fridgeDao.observeAll()
        .map { entities ->
            entities.map { entity ->
                FridgeIngredient(
                    id = entity.id,
                    name = entity.name,
                    quantity = entity.quantity,
                    unit = entity.unit,
                    lastAddedDate = entity.lastAddedDate,
                    expirationDate = entity.expirationDate,
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addIngredient(name: String, quantity: String?, unit: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            fridgeDao.upsert(
                FridgeInventoryEntity(
                    name = trimmed,
                    quantity = quantity?.trim()?.takeIf { it.isNotEmpty() },
                    unit = unit?.trim()?.takeIf { it.isNotEmpty() },
                    lastAddedDate = System.currentTimeMillis(),
                    expirationDate = null,
                )
            )
        }
    }

    fun removeIngredient(ingredient: FridgeIngredient) {
        viewModelScope.launch {
            fridgeDao.deleteById(ingredient.id)
        }
    }

    fun clear() {
        viewModelScope.launch {
            fridgeDao.clear()
        }
    }
}
