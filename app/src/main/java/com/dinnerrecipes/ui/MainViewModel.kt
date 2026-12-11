// ViewModel for recipes shown on the Today screen
package com.dinnerrecipes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dinnerrecipes.data.InvalidApiKeyException
import com.dinnerrecipes.data.MealDbApi
import com.dinnerrecipes.data.MealDbDetail
import com.dinnerrecipes.data.PreferenceExtractor
import com.dinnerrecipes.data.QuotaExceededException
import com.dinnerrecipes.data.RecipeImporter
import com.dinnerrecipes.data.RecipeRepository
import com.dinnerrecipes.data.SpoonacularApi
import com.dinnerrecipes.data.SpoonacularSearchResult
import com.dinnerrecipes.database.AppSettingsEntity
import com.dinnerrecipes.database.DailyPickEntity
import com.dinnerrecipes.database.MealHistoryEntity
import com.dinnerrecipes.database.PreferenceWeightEntity
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.database.RecipeIngredientEntity
import com.dinnerrecipes.database.toEntity
import com.dinnerrecipes.database.toModel
import com.dinnerrecipes.model.Recipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val MAX_WEIGHT = 50
private const val ING_PREFIX = "ing:"

sealed interface ImportState {
    data object Idle : ImportState
    data object Loading : ImportState
    data class Success(val title: String) : ImportState
    data class Error(val message: String) : ImportState
}

sealed interface TodayPicks {
    data object Loading : TodayPicks
    data class Loaded(
        val recipes: List<Recipe>,
        val selectedId: String?,
    ) : TodayPicks
    data class Error(val message: String, val canRetry: Boolean) : TodayPicks
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val recipeDao = RecipeDatabase.get(application).recipeDao()

    private val todayDate: String = java.time.LocalDate.now().toString()
    private val filterKey = "meal_filter"

    private val _currentFilter = MutableStateFlow(MealFilter.ALL)
    val currentFilter: StateFlow<MealFilter> = _currentFilter.asStateFlow()

    val recipes: StateFlow<List<Recipe>> = combine(
        recipeDao.observePicks(),
        recipeDao.observeAllIngredients(),
    ) { entities, ingredients ->
        val grouped = ingredients.groupBy { it.recipeId }
        entities.map { entity -> entity.toModel(grouped[entity.id].orEmpty()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val savedRecipes: StateFlow<List<Recipe>> = combine(
        recipeDao.observeSaved(),
        recipeDao.observeAllIngredients(),
    ) { entities, ingredients ->
        val grouped = ingredients.groupBy { it.recipeId }
        entities.map { entity -> entity.toModel(grouped[entity.id].orEmpty()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // NEW: persistent meal history from DB
    val mealHistory: StateFlow<List<MealHistoryEntity>> =
        recipeDao.observeHistory()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _todayPicksState = MutableStateFlow<TodayPicks>(TodayPicks.Loading)
    val todayPicks: StateFlow<TodayPicks> = _todayPicksState.asStateFlow()

    // Fresh-from-API picks matched against the user's fridge inventory
    private val _fridgePicks = MutableStateFlow<TodayPicks>(TodayPicks.Loading)
    val fridgePicks: StateFlow<TodayPicks> = _fridgePicks.asStateFlow()

    // Ad-hoc "cook with these ingredients tonight" search (not persisted)
    private val _ingredientPicks = MutableStateFlow<TodayPicks>(TodayPicks.Loaded(emptyList(), null))
    val ingredientPicks: StateFlow<TodayPicks> = _ingredientPicks.asStateFlow()

    val topPreferences: StateFlow<List<Pair<String, Int>>> =
        recipeDao.observeTopWeights(60)
            .map { entities ->
                entities
                    .filter { !it.word.startsWith(ING_PREFIX) }
                    .take(30)
                    .map { it.word to it.score }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedRecipe = MutableStateFlow<Recipe?>(null)
    val selectedRecipe: StateFlow<Recipe?> = _selectedRecipe.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = recipeDao.getSetting(filterKey)
            if (saved != null) {
                _currentFilter.value = runCatching { MealFilter.valueOf(saved) }
                    .getOrDefault(MealFilter.ALL)
            }
            refreshTodaysPicks()
        }

        viewModelScope.launch {
            combine(
                recipeDao.observeForDate(todayDate),
                recipes,
            ) { pick, allRecipes ->
                if (pick == null) return@combine null
                val ids = pick.recipeIds.split(",").filter { it.isNotBlank() }
                val picked = ids.mapNotNull { id -> allRecipes.firstOrNull { it.id == id } }
                if (picked.isEmpty()) null
                else TodayPicks.Loaded(picked, pick.selectedRecipeId)
            }.collect { loaded ->
                if (loaded != null) {
                    _todayPicksState.value = loaded
                } else if (_todayPicksState.value !is TodayPicks.Error) {
                    _todayPicksState.value = TodayPicks.Loading
                }
            }
        }
    }

    fun setFilter(filter: MealFilter) {
        if (_currentFilter.value == filter) return
        _currentFilter.value = filter
        viewModelScope.launch {
            recipeDao.putSetting(AppSettingsEntity(filterKey, filter.name))
            recipeDao.deletePickForDate(todayDate)
            refreshTodaysPicks()
        }
    }

    fun selectRecipe(recipe: Recipe) {
        _selectedRecipe.value = recipe
    }

    fun clearSelection() {
        _selectedRecipe.value = null
    }

    fun toggleFavorite(recipe: Recipe) {
        viewModelScope.launch {
            val existing = recipeDao.getById(recipe.id)
            val newValue = existing?.isFavorite != true
            if (newValue && existing == null) {
                recipeDao.upsert(recipe.toEntity(status = "APPROVED"))
                recipeDao.deleteIngredientsFor(recipe.id)
                recipeDao.upsertIngredients(
                    recipe.ingredients.map { ing ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            ingredientName = ing.name,
                            quantity = ing.amount?.toDoubleOrNull() ?: 0.0,
                            unit = ing.unit,
                            amountText = ing.amount,
                        )
                    }
                )
            }
            recipeDao.setFavorite(recipe.id, newValue)
            if (newValue) {
                recipeDao.setStatus(recipe.id, "APPROVED")
                recordPreferenceSignal(recipe, weight = 1)
                recordIngredientSignal(recipe, delta = 1)
                recordApproved(recipe)
            } else {
                val entity = recipeDao.getById(recipe.id)
                if (entity != null && entity.status == "APPROVED" && entity.timesSelected == 0) {
                    recipeDao.setStatus(recipe.id, "PICK")
                }
            }
        }
    }

    fun retryTodaysPicks() {
        _todayPicksState.value = TodayPicks.Loading
        refreshTodaysPicks()
    }

    fun refreshTodaysPicks() {
        viewModelScope.launch {
            try {
                val filter = _currentFilter.value
                val existing = recipeDao.getForDate(todayDate)
                val pickIds = mutableListOf<String>()
                if (existing != null) {
                    pickIds.addAll(existing.recipeIds.split(",").filter { it.isNotBlank() })
                }
                val activePicks = pickIds.mapNotNull { id -> recipeDao.getById(id) }.filter { it?.status == "PICK" }
                if (activePicks.size >= 3) {
                    val chosenEntities = activePicks.take(3)
                    val chosen = chosenEntities.map { it.toModel() }
                    val chosenIds = chosen.map { it.id }
                    recipeDao.upsertPick(
                        DailyPickEntity(
                            date = todayDate,
                            recipeIds = chosenIds.joinToString(","),
                            selectedRecipeId = null,
                            createdAt = System.currentTimeMillis(),
                            filter = filter.name,
                        )
                    )
                    _todayPicksState.value = TodayPicks.Loaded(chosen, null)
                    return@launch
                }

                // Get rejected recipe IDs to filter them out
                val rejectedIds = recipeDao.getRejectedRecipeIds().toSet()

                // Use varied search queries to get more diverse results
                val searchQueries = getVariedSearchQueries(filter)
                val allResults = mutableListOf<SpoonacularSearchResult>()

                for (query in searchQueries) {
                    val results = SpoonacularApi.searchRecipes(
                        query = query,
                        number = 10,
                        type = filter.spoonacularType,
                    )
                    // Filter out already rejected recipes
                    val filtered: List<SpoonacularSearchResult> = results.filterNot { rejectedIds.contains(it.id.toString()) }
                    allResults.addAll(filtered)
                }

                // Deduplicate by ID
                val uniqueResults = allResults.distinctBy { it.id }

                if (uniqueResults.size < 3) {
                    _todayPicksState.value = TodayPicks.Error(
                        message = "Couldn't find enough recipes. Try a different filter.",
                        canRetry = true,
                    )
                    return@launch
                }

                recipeDao.deleteAllPicks()

                // Pass 2: rank search results by learned preference weights.
                // Search results only carry title, so we score on title keywords
                // (no extra API calls), keep the top 8, then fetch details for 3.
                // Ingredient-level stats (ing:<token>) are folded into the same map.
                val raw = recipeDao.getAllWeights()
                val weights = raw
                    .filter { !it.word.startsWith(ING_PREFIX) }
                    .associate { it.word to it.score }
                    .toMutableMap()
                raw.filter { it.word.startsWith(ING_PREFIX) }.forEach { stat ->
                    val token = stat.word.removePrefix(ING_PREFIX)
                    weights[token] = (weights[token] ?: 0) + stat.score
                }
                val ranked = rankByPreferences(uniqueResults, weights)
                // Take top 8, shuffle, then take 3 for more variety
                val chosen = ranked.take(8).shuffled().take(3)
                val chosenIds = mutableListOf<String>()

                for (result in chosen) {
                    val detail = SpoonacularApi.getRecipeDetails(result.id) ?: continue
                    val recipe = RecipeRepository.mapToRecipe(detail)
                    chosenIds.add(recipe.id)
                    recipeDao.upsert(recipe.toEntity(status = "PICK"))
                    recipeDao.deleteIngredientsFor(recipe.id)
                    recipeDao.upsertIngredients(
                        recipe.ingredients.map { ing ->
                            RecipeIngredientEntity(
                                recipeId = recipe.id,
                                ingredientName = ing.name,
                                quantity = ing.amount?.toDoubleOrNull() ?: 0.0,
                                unit = ing.unit,
                                amountText = ing.amount,
                            )
                        }
                    )
                }

                if (chosenIds.size < 3) {
                    _todayPicksState.value = TodayPicks.Error(
                        message = "Couldn't load full recipes. Try again.",
                        canRetry = true,
                    )
                    return@launch
                }

                recipeDao.upsertPick(
                    DailyPickEntity(
                        date = todayDate,
                        recipeIds = chosenIds.joinToString(","),
                        selectedRecipeId = null,
                        createdAt = System.currentTimeMillis(),
                        filter = filter.name,
                    )
                )
            } catch (e: QuotaExceededException) {
                // Spoonacular quota reached — fall back to TheMealDB (free, no daily cap)
                loadTodaysPicksFromMealDb(_currentFilter.value)
            } catch (e: InvalidApiKeyException) {
                _todayPicksState.value = TodayPicks.Error(
                    message = "API key rejected. Check your Spoonacular key in local.properties.",
                    canRetry = false,
                )
            } catch (e: Exception) {
                e.printStackTrace()
                // Try RecipeRepository as final fallback (uses Forkue/RecipeWiki)
                try {
                    val fallbackRecipes = RecipeRepository.fetchRandomRecipes(3)
                    if (fallbackRecipes.isNotEmpty()) {
                        val chosenIds = fallbackRecipes.map { recipe ->
                            recipeDao.upsert(recipe.toEntity(status = "PICK"))
                            recipeDao.deleteIngredientsFor(recipe.id)
                            recipeDao.upsertIngredients(
                                recipe.ingredients.map { ing ->
                                    RecipeIngredientEntity(
                                        recipeId = recipe.id,
                                        ingredientName = ing.name,
                                        quantity = ing.amount?.toDoubleOrNull() ?: 0.0,
                                        unit = ing.unit,
                                        amountText = ing.amount,
                                    )
                                }
                            )
                            recipe.id
                        }
                        recipeDao.upsertPick(
                            DailyPickEntity(
                                date = todayDate,
                                recipeIds = chosenIds.joinToString(","),
                                selectedRecipeId = null,
                                createdAt = System.currentTimeMillis(),
                                filter = _currentFilter.value.name,
                            )
                        )
                        _todayPicksState.value = TodayPicks.Loaded(fallbackRecipes, null)
                        return@launch
                    }
                } catch (fallbackError: Exception) {
                    // Ignore
                }
                _todayPicksState.value = TodayPicks.Error(
                    message = "Couldn't load recipes: ${e.message ?: "unknown error"}. Check your connection.",
                    canRetry = true,
                )
            }
        }
    }

    // Fallback: load today's picks from TheMealDB when Spoonacular is out of quota.
    private suspend fun loadTodaysPicksFromMealDb(filter: MealFilter) {
        try {
            recipeDao.deleteAllPicks()
            val details = mutableListOf<MealDbDetail>()

            if (filter.mealDbCategory != null) {
                val summaries = MealDbApi.filterByCategory(filter.mealDbCategory).shuffled().take(3)
                for (summary in summaries) {
                    MealDbApi.lookup(summary.id)?.let { details.add(it) }
                }
            } else {
                var attempts = 0
                while (details.size < 3 && attempts < 8) {
                    attempts++
                    val detail = MealDbApi.random() ?: continue
                    if (details.none { it.id == detail.id }) details.add(detail)
                }
            }

            if (details.size < 3) {
                _todayPicksState.value = TodayPicks.Error(
                    message = "Couldn't load recipes right now. Please try again.",
                    canRetry = true,
                )
                return
            }

            val chosenIds = mutableListOf<String>()
            for (detail in details.take(3)) {
                val recipe = RecipeRepository.mapMealDb(detail)
                chosenIds.add(recipe.id)
                recipeDao.upsert(recipe.toEntity(status = "PICK"))
                recipeDao.deleteIngredientsFor(recipe.id)
                recipeDao.upsertIngredients(
                    recipe.ingredients.map { ing ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            ingredientName = ing.name,
                            quantity = ing.amount?.toDoubleOrNull() ?: 0.0,
                            unit = ing.unit,
                            amountText = ing.amount,
                        )
                    }
                )
            }

            recipeDao.upsertPick(
                DailyPickEntity(
                    date = todayDate,
                    recipeIds = chosenIds.joinToString(","),
                    selectedRecipeId = null,
                    createdAt = System.currentTimeMillis(),
                    filter = filter.name,
                )
            )
        } catch (e: Exception) {
            _todayPicksState.value = TodayPicks.Error(
                message = e.message ?: "Couldn't load recipes.",
                canRetry = true,
            )
        }
    }

    // Query Spoonacular for recipes matching the user's fridge ingredients.
    fun refreshFridgePicks(ingredients: List<String>) {
        viewModelScope.launch {
            val names = ingredients.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (names.isEmpty()) {
                _fridgePicks.value = TodayPicks.Loaded(emptyList(), null)
                return@launch
            }
            _fridgePicks.value = TodayPicks.Loading
            try {
                // Use RecipeRepository with primary free sources
                val query = names.joinToString(", ")
                val recipes = RecipeRepository.fetchRecipes(query, count = 3)
                if (recipes.isNotEmpty()) {
                    _fridgePicks.value = TodayPicks.Loaded(recipes, null)
                    return@launch
                }
                
                // Fallback to Spoonacular if primary sources fail
                val results = SpoonacularApi.searchRecipes(
                    query = "",
                    number = 6,
                    includeIngredients = names.joinToString(","),
                )
                if (results.isEmpty()) {
                    _fridgePicks.value = TodayPicks.Loaded(emptyList(), null)
                    return@launch
                }
                val loaded = mutableListOf<Recipe>()
                for (result in results.take(3)) {
                    val detail = SpoonacularApi.getRecipeDetails(result.id) ?: continue
                    loaded.add(RecipeRepository.mapToRecipe(detail))
                }
                _fridgePicks.value = TodayPicks.Loaded(loaded, null)
            } catch (e: QuotaExceededException) {
                loadFridgePicksFromMealDb(names)
            } catch (e: Exception) {
                _fridgePicks.value = TodayPicks.Error(
                    message = e.message ?: "Couldn't search fridge recipes.",
                    canRetry = true,
                )
            }
        }
    }

    // Fallback: matches from TheMealDB (single-ingredient filter).
    private suspend fun loadFridgePicksFromMealDb(names: List<String>) {
        try {
            _fridgePicks.value = TodayPicks.Loaded(fetchMealDbByIngredients(names), null)
        } catch (e: Exception) {
            _fridgePicks.value = TodayPicks.Error(
                message = e.message ?: "Couldn't search fridge recipes.",
                canRetry = true,
            )
        }
    }

    // Ad-hoc ingredient search for "what can I make tonight with these?"
    fun searchByIngredients(items: List<String>) {
        viewModelScope.launch {
            val names = items.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            if (names.isEmpty()) {
                _ingredientPicks.value = TodayPicks.Loaded(emptyList(), null)
                return@launch
            }
            _ingredientPicks.value = TodayPicks.Loading
            try {
                // Use RecipeRepository with primary free sources
                val query = names.joinToString(", ")
                val recipes = RecipeRepository.fetchRecipes(query, count = 3)
                if (recipes.isNotEmpty()) {
                    _ingredientPicks.value = TodayPicks.Loaded(recipes, null)
                    return@launch
                }

                // Fallback to Spoonacular if primary sources fail
                val results = SpoonacularApi.searchRecipes(
                    query = "",
                    number = 10,
                    includeIngredients = names.joinToString(","),
                )
                if (results.isEmpty()) {
                    _ingredientPicks.value = TodayPicks.Loaded(emptyList(), null)
                    return@launch
                }
                val loaded = mutableListOf<Recipe>()
                for (result in results.take(3)) {
                    val detail = SpoonacularApi.getRecipeDetails(result.id) ?: continue
                    loaded.add(RecipeRepository.mapToRecipe(detail))
                }
                _ingredientPicks.value = TodayPicks.Loaded(loaded, null)
            } catch (e: QuotaExceededException) {
                try {
                    _ingredientPicks.value = TodayPicks.Loaded(fetchMealDbByIngredients(names), null)
                } catch (e2: Exception) {
                    _ingredientPicks.value = TodayPicks.Error(
                        message = e2.message ?: "Couldn't search recipes.",
                        canRetry = true,
                    )
                }
            } catch (e: Exception) {
                _ingredientPicks.value = TodayPicks.Error(
                    message = e.message ?: "Couldn't search recipes.",
                    canRetry = true,
                )
            }
        }
    }

    private suspend fun fetchMealDbByIngredients(names: List<String>): List<Recipe> {
        val summaries = names
            .take(3)
            .flatMap { MealDbApi.filterByIngredient(it) }
            .distinctBy { it.id }
        val loaded = mutableListOf<Recipe>()
        for (summary in summaries.take(3)) {
            MealDbApi.lookup(summary.id)?.let { loaded.add(RecipeRepository.mapMealDb(it)) }
        }
        return loaded
    }

    // Reject a fridge suggestion: record it and remove it from the in-memory list.
    fun rejectFridgeRecipe(recipeId: String) {
        viewModelScope.launch {
            val current = _fridgePicks.value
            if (current is TodayPicks.Loaded) {
                current.recipes.firstOrNull { it.id == recipeId }?.let { recipe ->
                    recordRejected(recipe)
                    recordPreferenceSignal(recipe, weight = -1)
                    recordIngredientSignal(recipe, delta = -1)
                }
                _fridgePicks.value = TodayPicks.Loaded(
                    current.recipes.filterNot { it.id == recipeId },
                    current.selectedId,
                )
            }
        }
    }

    // Reject an ingredient-search result: record it and remove it from the list.
    fun rejectIngredientRecipe(recipeId: String) {
        viewModelScope.launch {
            val current = _ingredientPicks.value
            if (current is TodayPicks.Loaded) {
                current.recipes.firstOrNull { it.id == recipeId }?.let { recipe ->
                    recordRejected(recipe)
                    recordPreferenceSignal(recipe, weight = -1)
                    recordIngredientSignal(recipe, delta = -1)
                }
                _ingredientPicks.value = TodayPicks.Loaded(
                    current.recipes.filterNot { it.id == recipeId },
                    current.selectedId,
                )
            }
        }
    }

    fun selectTodaysPick(recipeId: String) {
        viewModelScope.launch {
            recipeDao.markApproved(recipeId, System.currentTimeMillis())
            recipeDao.setSelectedPick(todayDate, recipeId)
            val entity = recipeDao.getById(recipeId)
            if (entity != null) {
                val recipe = entity.toModel()
                recordPreferenceSignal(recipe, weight = 1)
                recordIngredientSignal(recipe, delta = 1)
                recordApproved(recipe)
            }
        }
    }

    // NEW: explicit reject — user says "not this one"
    fun rejectPick(recipeId: String) {
        viewModelScope.launch {
            val entity = recipeDao.getById(recipeId) ?: return@launch
            val recipe = entity.toModel()
            recordRejected(recipe)
            recordPreferenceSignal(recipe, weight = -1)
            recordIngredientSignal(recipe, delta = -1)
            // Remove from today's picks so it doesn't show again
            val pick = recipeDao.getForDate(todayDate) ?: return@launch
            val remaining = pick.recipeIds.split(",").filter { it.isNotBlank() && it != recipeId }
            if (remaining.isEmpty()) {
                // All 3 rejected — refetch
                recipeDao.deletePickForDate(todayDate)
                _todayPicksState.value = TodayPicks.Loading
                refreshTodaysPicks()
            } else {
                recipeDao.upsertPick(pick.copy(recipeIds = remaining.joinToString(",")))
            }
            // Also downgrade status back to PICK so cleanup can happen
            if (entity.status == "PICK") {
                recipeDao.setStatus(recipeId, "PICK")
            }
        }
    }

    fun deleteSavedRecipe(recipeId: String) {
        viewModelScope.launch {
            val entity = recipeDao.getById(recipeId)
            if (entity != null) {
                val recipe = entity.toModel()
                recordRejected(recipe)
                recordPreferenceSignal(recipe, weight = -1)
                recordIngredientSignal(recipe, delta = -1)
            }
            recipeDao.deleteIngredientsFor(recipeId)
            recipeDao.deleteById(recipeId)
        }
    }

    fun deleteHistoryEntry(id: Long) {
        viewModelScope.launch { recipeDao.deleteHistoryEntry(id) }
    }

    fun clearMealHistory() {
        viewModelScope.launch { recipeDao.clearHistory() }
    }

    // Helper that writes an "approved" record to the DB
    private suspend fun recordApproved(recipe: Recipe) {
        recipeDao.insertHistory(
            MealHistoryEntity(
                recipeId = recipe.id,
                recipeTitle = recipe.title,
                recipeImageUrl = recipe.imageUrl,
                action = "approved",
                timestamp = System.currentTimeMillis(),
            )
        )
    }

    // Helper that writes a "rejected" record to the DB
    private suspend fun recordRejected(recipe: Recipe) {
        recipeDao.insertHistory(
            MealHistoryEntity(
                recipeId = recipe.id,
                recipeTitle = recipe.title,
                recipeImageUrl = recipe.imageUrl,
                action = "rejected",
                timestamp = System.currentTimeMillis(),
            )
        )
    }

    // Generate varied search queries to get more diverse daily recipes
    private fun getVariedSearchQueries(filter: MealFilter): List<String> {
        val baseQuery = filter.query ?: "dinner"
        val queries = mutableListOf<String>()

        // Always include the base query
        queries.add(baseQuery)

        // Add meal-type specific queries for variety
        when (filter) {
            MealFilter.ALL -> {
                queries.addAll(listOf("chicken", "pasta", "beef", "salmon", "vegetarian", "soup", "stir fry", "casserole", "tacos", "curry"))
            }
            MealFilter.CHICKEN -> {
                queries.addAll(listOf("chicken breast", "chicken thighs", "chicken curry", "grilled chicken", "chicken soup", "chicken stir fry", "chicken parmesan"))
            }
            MealFilter.BEEF -> {
                queries.addAll(listOf("ground beef", "steak", "beef stew", "meatballs", "beef tacos", "beef stir fry", "beef bourguignon"))
            }
            MealFilter.PORK -> {
                queries.addAll(listOf("pork chops", "pulled pork", "pork tenderloin", "pork stir fry", "pork belly", "carnitas"))
            }
            MealFilter.VEGETARIAN -> {
                queries.addAll(listOf("vegetarian pasta", "veggie burger", "tofu", "lentil", "chickpea", "vegetable curry", "vegetarian chili", "stuffed peppers"))
            }
            MealFilter.PASTA -> {
                queries.addAll(listOf("spaghetti", "lasagna", "fettuccine", "penne", "ravioli", "mac and cheese", "pasta bake", "carbonara"))
            }
            MealFilter.SEAFOOD -> {
                queries.addAll(listOf("salmon", "shrimp", "fish tacos", "seafood pasta", "cod", "scallops", "fish curry", "grilled fish"))
            }
        }

        // Shuffle and take a subset for variety (max 5 queries to avoid too many API calls)
        return queries.shuffled().take(5)
    }

    // Pass 2: rank search results by learned preference weights, with randomness to ensure variety.
    // Results are shuffled first, then weighted scoring ensures variety while preventing
    // complete stagnation from prior preferences.
    private fun rankByPreferences(
        results: List<SpoonacularSearchResult>,
        weights: Map<String, Int>,
    ): List<SpoonacularSearchResult> {
        // Shuffle first to ensure randomness, then apply weight bias
        val shuffled = results.shuffled()
        return shuffled.sortedByDescending { result ->
            val baseScore = PreferenceExtractor.keywordsFromTitle(result.title)
                .sumOf { weights[it] ?: 0 }
            // Add small random factor to prevent complete stagnation
            baseScore + (Math.random().toInt() % 5)
        }
    }

    private suspend fun recordPreferenceSignal(recipe: Recipe, weight: Int) {
        val keywords = PreferenceExtractor.extractKeywords(recipe)
        if (keywords.isEmpty()) return
        val counted = keywords.groupingBy { it }.eachCount()
            .mapValues { (_, count) -> minOf(count, 3) }
        for ((word, occurrences) in counted) {
            val current = recipeDao.getWeight(word) ?: 0
            val updated = (current + weight * occurrences).coerceIn(-MAX_WEIGHT, MAX_WEIGHT)
            recipeDao.putWeight(PreferenceWeightEntity(word = word, score = updated))
        }
    }

    // Per-ingredient approve/reject stats, stored as "ing:<token>" keys.
    private suspend fun recordIngredientSignal(recipe: Recipe, delta: Int) {
        val tokens = recipe.ingredients
            .flatMap { PreferenceExtractor.keywordsFromTitle(it.name) }
            .distinct()
        for (token in tokens) {
            val key = ING_PREFIX + token
            val current = recipeDao.getWeight(key) ?: 0
            val updated = (current + delta).coerceIn(-MAX_WEIGHT, MAX_WEIGHT)
            recipeDao.putWeight(PreferenceWeightEntity(word = key, score = updated))
        }
    }

    fun importRecipe(url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            _importState.value = ImportState.Loading
            try {
                val recipe = RecipeImporter.importRecipe(trimmed)
                recipeDao.upsert(recipe.toEntity(status = "IMPORTED"))
                recipeDao.deleteIngredientsFor(recipe.id)
                recipeDao.upsertIngredients(
                    recipe.ingredients.map { ingredient ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            ingredientName = ingredient.name,
                            quantity = ingredient.amount?.toDoubleOrNull() ?: 0.0,
                            unit = ingredient.unit,
                            amountText = ingredient.amount,
                        )
                    }
                )
                _importState.value = ImportState.Success(recipe.title)
                recordPreferenceSignal(recipe, weight = 1)
                recordIngredientSignal(recipe, delta = 1)
                recordApproved(recipe)
            } catch (e: Exception) {
                _importState.value = ImportState.Error(e.message ?: "Import failed")
            }
        }
    }

    fun clearImportState() {
        _importState.value = ImportState.Idle
    }

    // Import a URL (from search results) and report the saved recipe id.
    fun importRecipeForResult(url: String, onImported: (String?) -> Unit) {
        viewModelScope.launch {
            _importState.value = ImportState.Loading
            try {
                val recipe = RecipeImporter.importRecipe(url)
                if (recipe == null) {
                    _importState.value = ImportState.Error("Couldn't read that page.")
                    onImported(null)
                    return@launch
                }
                recipeDao.upsert(recipe.toEntity(status = "IMPORTED"))
                recipeDao.deleteIngredientsFor(recipe.id)
                recipeDao.upsertIngredients(
                    recipe.ingredients.map { ingredient ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            ingredientName = ingredient.name,
                            quantity = ingredient.amount?.toDoubleOrNull() ?: 0.0,
                            unit = ingredient.unit,
                            amountText = ingredient.amount,
                        )
                    }
                )
                _importState.value = ImportState.Success(recipe.title)
                recordPreferenceSignal(recipe, weight = 1)
                recordIngredientSignal(recipe, delta = 1)
                recordApproved(recipe)
                onImported(recipe.id)
            } catch (e: Exception) {
                _importState.value = ImportState.Error(e.message ?: "Import failed.")
                onImported(null)
            }
        }
    }

    data class UserIdea(
        val ingredients: List<String>,
        val mealType: String?,
        val notes: String,
    )

    fun addIdea(ingredients: List<String>, mealType: String? = null, notes: String = "") {
        _lastUserIdea.value = UserIdea(ingredients, mealType, notes)
    }

    private var _lastUserIdea = MutableStateFlow<UserIdea?>(null)
    val lastUserIdea: StateFlow<UserIdea?> = _lastUserIdea.asStateFlow()
}