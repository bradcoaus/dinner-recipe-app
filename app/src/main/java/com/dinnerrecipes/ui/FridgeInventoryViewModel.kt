// ViewModel for the fridge inventory screen
package com.dinnerrecipes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinnerrecipes.database.FridgeInventoryEntity
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.database.toModel
import com.dinnerrecipes.model.FridgeIngredient
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FridgeInventoryViewModel(application: Application) : AndroidViewModel(application) {

    private val fridgeDao = RecipeDatabase.get(application).fridgeInventoryDao()

    val inventory: StateFlow<List<FridgeIngredient>> = fridgeDao.observeAll()
        .map { entities -> entities.map { it.toModel() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addIngredient(name: String, quantity: String?, unit: String?) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            fridgeDao.upsert(
                FridgeInventoryEntity(
                    name = trimmed,
                    quantity = quantity?.trim()?.toDoubleOrNull() ?: 0.0,
                    unit = unit?.trim()?.takeIf { it.isNotEmpty() },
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