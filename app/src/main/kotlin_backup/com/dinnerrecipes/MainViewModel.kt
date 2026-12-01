// ViewModel for recipes shown on the Today screen
package com.dinnerrecipes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.database.RecipeIngredientEntity
import com.dinnerrecipes.database.toEntity
import com.dinnerrecipes.database.toModel
import com.dinnerrecipes.data.RecipeImporter
import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.MealType
import com.dinnerrecipes.model.Recipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ImportState {
    data object Idle : ImportState
    data object Loading : ImportState
    data class Success(val title: String) : ImportState
    data class Error(val message: String) : ImportState
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val recipeDao = RecipeDatabase.get(application).recipeDao()

    val recipes: StateFlow<List<Recipe>> = combine(
        recipeDao.observeAll(),
        recipeDao.observeAllIngredients(),
    ) { entities, ingredients ->
        val grouped = ingredients.groupBy { it.recipeId }
        entities.map { entity -> entity.toModel(grouped[entity.id].orEmpty()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedRecipe = MutableStateFlow<Recipe?>(null)
    val selectedRecipe: StateFlow<Recipe?> = _selectedRecipe.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    init {
        viewModelScope.launch {
            if (recipeDao.count() == 0) {
                seedRecipes()
            }
        }
    }

    fun selectRecipe(recipe: Recipe) {
        _selectedRecipe.value = recipe
        viewModelScope.launch {
            recipeDao.markSelected(recipe.id, System.currentTimeMillis())
        }
    }

    fun clearSelection() {
        _selectedRecipe.value = null
    }

    fun toggleFavorite(recipe: Recipe) {
        viewModelScope.launch {
            recipeDao.setFavorite(recipe.id, !recipe.isFavorite)
        }
    }

    // Track approved/rejected (missed) meals for history view
    data class MealHistoryItem(
        val recipeId: String,
        val title: String,
        val action: "approved" or "rejected",
        val timestamp: Long,
    )

    private val _mealHistory = MutableStateFlow<List<MealHistoryItem>>(emptyList())
    val mealHistory: StateFlow<List<MealHistoryItem>> = _mealHistory.asStateFlow()

    fun recordApproved(recipeId: String) {
        viewModelScope.launch {
            val recipe = recipeDao.getById(recipeId)?.toModel() ?: return@launch
            val item = MealHistoryItem(
                recipeId = recipeId,
                title = recipe.title,
                action = "approved",
                timestamp = System.currentTimeMillis(),
            )
            _mealHistory.value += item
        }
    }

    fun recordRejected(recipeId: String) {
        viewModelScope.launch {
            val recipe = recipeDao.getById(recipeId)?.toModel() ?: return@launch
            val item = MealHistoryItem(
                recipeId = recipeId,
                title = recipe.title,
                action = "rejected",
                timestamp = System.currentTimeMillis(),
            )
            _mealHistory.value += item
        }
    }

    fun clearMealHistory() {
        viewModelScope.launch {
            _mealHistory.value = emptyList()
        }
    }

    fun importRecipe(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _importState.value = ImportState.Loading
            try {
                val recipe = RecipeImporter.importRecipe(trimmed)
                recipeDao.upsert(recipe.toEntity())
                recipeDao.upsertIngredients(
                    recipe.ingredients.map { ingredient ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            name = ingredient.name,
                            amount = ingredient.amount,
                            unit = ingredient.unit,
                        )
                    }
                )
                _importState.value = ImportState.Success(recipe.title)
            } catch (e: Exception) {
                _importState.value = ImportState.Error(e.message ?: "Import failed")
            }
        }
    }

    fun clearImportState() {
        _importState.value = ImportState.Idle
    }

    // "My Ideas" feature - record user ingredient/meal ideas to learn preferences
    data class UserIdea(
        val ingredients: List<String>,
        val mealType: String?,
        val notes: String,
    )

    fun addIdea(ingredients: List<String>, mealType: String? = null, notes: String = "") {
        viewModelScope.launch {
            // Store the idea in database for persistence
            recipeDao.put(UserPreferencesEntity("user_idea_${System.currentTimeMillis()}", 
                "${mealType ?: "any"}|${ingredients.joinToString("|")}|$notes"))
            
            val lastIdea = _lastUserIdea.value ?: UserIdea(emptyList(), null, "")
            val newLastIdea = UserIdea(ingredients, mealType, notes)
            _lastUserIdea.value = newLastIdea
        }
    }

    private var _lastUserIdea = MutableStateFlow<UserIdea?>(null)
    val lastUserIdea: StateFlow<UserIdea?> = _lastUserIdea.asStateFlow()

    private suspend fun seedRecipes() {
        sampleRecipes().forEach { recipe ->
            recipeDao.upsert(recipe.toEntity())
            recipeDao.upsertIngredients(
                recipe.ingredients.map { ingredient ->
                    RecipeIngredientEntity(
                        recipeId = recipe.id,
                        name = ingredient.name,
                        amount = ingredient.amount,
                        unit = ingredient.unit,
                    )
                }
            )
        }
    }

    private fun sampleRecipes(): List<Recipe> = listOf(
        Recipe(
            id = "sample-carbonara",
            title = "Spaghetti Carbonara",
            description = "A classic Roman pasta with eggs, pecorino and crispy pancetta.",
            prepTimeMinutes = 10,
            cookTimeMinutes = 20,
            servings = 4,
            difficulty = DifficultyLevel.EASY,
            mealType = MealType.PORK,
            ingredients = listOf(
                Ingredient("Spaghetti", "400", "g"),
                Ingredient("Pancetta", "150", "g"),
                Ingredient("Eggs", "4"),
                Ingredient("Pecorino Romano", "100", "g"),
                Ingredient("Black pepper", null, null),
            ),
            instructions = listOf(
                "Boil the spaghetti in salted water until al dente.",
                "Fry the pancetta until crisp.",
                "Whisk eggs with grated pecorino and pepper.",
                "Toss the hot pasta with pancetta, then stir in the egg mixture off the heat.",
            ),
        ),
        Recipe(
            id = "sample-tuscan-chicken",
            title = "Creamy Tuscan Chicken",
            description = "Tender chicken in a creamy sauce with spinach and sun-dried tomatoes.",
            prepTimeMinutes = 15,
            cookTimeMinutes = 20,
            servings = 4,
            difficulty = DifficultyLevel.MEDIUM,
            mealType = MealType.CHICKEN,
            ingredients = listOf(
                Ingredient("Chicken breasts", "4"),
                Ingredient("Heavy cream", "0.75", "cup"),
                Ingredient("Spinach", "2", "cups"),
                Ingredient("Sun-dried tomatoes", "0.5", "cup"),
                Ingredient("Garlic", "2", "cloves"),
            ),
            instructions = listOf(
                "Season and sear the chicken until golden, then set aside.",
                "Saute garlic and sun-dried tomatoes in the same pan.",
                "Add cream and simmer until slightly thickened.",
                "Stir in spinach, return the chicken and cook through.",
            ),
        ),
        Recipe(
            id = "sample-veggie-tart",
            title = "Roasted Vegetable Tart",
            description = "A Mediterranean-inspired tart with roasted vegetables and feta.",
            prepTimeMinutes = 20,
            cookTimeMinutes = 35,
            servings = 6,
            difficulty = DifficultyLevel.EASY,
            mealType = MealType.VEGETARIAN,
            ingredients = listOf(
                Ingredient("Puff pastry", "1", "sheet"),
                Ingredient("Mixed vegetables", "2", "cups"),
                Ingredient("Feta cheese", "1", "cup"),
                Ingredient("Olive oil", "3", "tbsp"),
                Ingredient("Fresh basil", "0.25", "cup"),
            ),
            instructions = listOf(
                "Preheat the oven to 200C.",
                "Toss the vegetables with olive oil, salt and pepper.",
                "Spread the vegetables over the pastry and top with feta.",
                "Bake for 25-30 minutes until golden.",
            ),
        ),
    )
}
