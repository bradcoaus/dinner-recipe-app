package com.dinnerrecipes.data

import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.MealType
import com.dinnerrecipes.model.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object RecipeRepository {

    // Primary sources (free, no API key required)
    private val PRIMARY_SOURCES = listOf(
        RecipeSource.FORKUE,
        RecipeSource.RECIPE_WIKI,
    )

    // Fallback sources (require API key)
    private val FALLBACK_SOURCES = listOf(
        RecipeSource.SPOONACULAR,
        RecipeSource.MEAL_DB,
    )

    enum class RecipeSource {
        FORKUE, RECIPE_WIKI, SPOONACULAR, MEAL_DB
    }

    // Main search function - tries primary sources first, then fallbacks
    suspend fun fetchRecipes(
        query: String,
        count: Int = 5,
        type: String? = null,
    ): List<Recipe> {
        // Try primary sources first (free, no key)
        for (source in PRIMARY_SOURCES) {
            val recipes = when (source) {
                RecipeSource.FORKUE -> searchForkue(query, count)
                RecipeSource.RECIPE_WIKI -> searchRecipeWiki(query, count)
                else -> emptyList()
            }
            if (recipes.isNotEmpty()) {
                return recipes.take(count)
            }
        }

        // Fallback to API-key sources
        for (source in FALLBACK_SOURCES) {
            val recipes = when (source) {
                RecipeSource.SPOONACULAR -> searchSpoonacular(query, count, type)
                RecipeSource.MEAL_DB -> searchMealDb(query, count)
                else -> emptyList()
            }
            if (recipes.isNotEmpty()) {
                return recipes.take(count)
            }
        }

        return emptyList()
    }

    // Search Forkue (primary free source)
    private suspend fun searchForkue(query: String, count: Int): List<Recipe> {
        return try {
            val results = ForkueApi.searchRecipes(query)
            results.mapNotNull { mapForkueToRecipe(it) }.take(count)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Search RecipeWiki (primary free source)
    private suspend fun searchRecipeWiki(query: String, count: Int): List<Recipe> {
        return try {
            val results = RecipeWikiApi.searchRecipes(query, limit = count * 2)
            results.mapNotNull { mapRecipeWikiToRecipe(it) }.take(count)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Search Spoonacular (fallback, requires API key)
    private suspend fun searchSpoonacular(query: String, count: Int, type: String?): List<Recipe> {
        return try {
            val searchResults = SpoonacularApi.searchRecipes(query, number = count * 2, type = type)
            if (searchResults.isEmpty()) return emptyList()

            searchResults.mapNotNull { result ->
                val detail = SpoonacularApi.getRecipeDetails(result.id) ?: return@mapNotNull null
                mapToRecipe(detail)
            }.take(count)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Search MealDB (fallback, free test key)
    private suspend fun searchMealDb(query: String, count: Int): List<Recipe> {
        return try {
            // MealDB doesn't have great search, try by ingredient/category
            val results = MealDbApi.filterByIngredient(query)
            if (results.isEmpty()) return emptyList()

            results.mapNotNull { summary ->
                MealDbApi.lookup(summary.id)?.let { mapMealDb(it) }
            }.take(count)
        } catch (e: Exception) {
            emptyList()
        }
    }

    // Get random recipes for daily picks (uses primary sources)
    suspend fun fetchRandomRecipes(count: Int = 10): List<Recipe> {
        val recipes = mutableListOf<Recipe>()

        // Try Forkue random/today recipes
        try {
            val forkueToday = ForkueApi.getTodaysRecipe()?.let { mapForkueToRecipe(it) }
            forkueToday?.let { recipes.add(it) }

            val forkueAll = ForkueApi.getAllRecipes()
            recipes.addAll(forkueAll.shuffled().take(count - recipes.size).mapNotNull { mapForkueToRecipe(it) })
        } catch (e: Exception) {
            // Ignore
        }

        // Try RecipeWiki random
        if (recipes.size < count) {
            try {
                val wikiRandom = RecipeWikiApi.getRandomRecipes(count - recipes.size)
                recipes.addAll(wikiRandom.mapNotNull { mapRecipeWikiToRecipe(it) })
            } catch (e: Exception) {
                // Ignore
            }
        }

        // Fallback to MealDB random
        if (recipes.size < count) {
            try {
                repeat(count - recipes.size) {
                    MealDbApi.random()?.let { recipes.add(mapMealDb(it)) }
                }
            } catch (e: Exception) {
                // Ignore
            }
        }

        return recipes.distinctBy { it.id }.take(count)
    }

    // Enrich recipe with nutrition/allergen data from TinyPlates (optional)
    suspend fun enrichWithNutrition(recipe: Recipe): Recipe {
        if (recipe.sourceUrl == null) return recipe

        return try {
            val enriched = TinyPlatesApi.enrichRecipe(recipe.title)
            enriched?.let { tpRecipe ->
                recipe.copy(
                    ingredients = tpRecipe.ingredients.map { tpIng ->
                        Ingredient(
                            name = tpIng.name,
                            amount = tpIng.quantity?.let { formatAmount(it) } ?: tpIng.unit,
                            unit = tpIng.unit,
                        )
                    },
                    // Nutrition and allergens would need Recipe model updates to store
                )
            } ?: recipe
        } catch (e: Exception) {
            recipe
        }
    }

    // Forkue -> Recipe
    private fun mapForkueToRecipe(card: ForkueRecipeCard): Recipe? {
        return try {
            val slug = card.url.substringAfterLast("/").removeSuffix(".json")
            Recipe(
                id = "forkue_$slug",
                title = card.name,
                description = listOf(
                    card.cuisine,
                    card.course,
                    card.minutes?.total?.let { "${it} min total" }
                ).filterNotNull().joinToString(" • "),
                imageUrl = card.thumbnail,
                prepTimeMinutes = card.minutes?.prep ?: 0,
                cookTimeMinutes = card.minutes?.cook ?: 0,
                servings = 4, // Forkue doesn't specify servings
                difficulty = DifficultyLevel.EASY,
                mealType = mealTypeFromCuisineCourse(card.cuisine, card.course),
                ingredients = card.ingredients?.map { ing ->
                    Ingredient(
                        name = ing.name,
                        amount = ing.amount?.let { formatAmount(it) },
                        unit = ing.unit,
                    )
                } ?: emptyList(),
                instructions = card.method?.takeIf { it.isNotEmpty() }
                    ?: listOf("Instructions available at source."),
                sourceUrl = card.url,
                isFavorite = false,
                timesSelected = 0,
                lastSelectedDate = null,
            )
        } catch (e: Exception) {
            null
        }
    }

    // RecipeWiki -> Recipe
    private fun mapRecipeWikiToRecipe(recipe: RecipeWikiRecipe): Recipe? {
        return try {
            val slug = recipe.recipeWiki?.slug ?: recipe.url?.substringAfterLast("/") ?: recipe.name.lowercase().replace(" ", "-")
            val imageUrl = recipe.image?.firstOrNull()
            val prepMinutes = parseIsoDuration(recipe.prepTime)
            val cookMinutes = parseIsoDuration(recipe.cookTime)
            val totalMinutes = parseIsoDuration(recipe.totalTime) ?: (prepMinutes + cookMinutes)

            Recipe(
                id = "wiki_$slug",
                title = recipe.name,
                description = recipe.description,
                imageUrl = imageUrl,
                prepTimeMinutes = prepMinutes,
                cookTimeMinutes = cookMinutes,
                servings = recipe.recipeYield?.toIntOrNull() ?: 4,
                difficulty = DifficultyLevel.EASY,
                mealType = mealTypeFromCategory(recipe.recipeCategory),
                ingredients = recipe.recipeIngredient?.map { ingredientText ->
                    parseIngredientText(ingredientText)
                } ?: emptyList(),
                instructions = recipe.recipeInstructions?.mapNotNull { it.text }?.takeIf { it.isNotEmpty() }
                    ?: listOf("Instructions available at source."),
                sourceUrl = recipe.url,
                isFavorite = false,
                timesSelected = 0,
                lastSelectedDate = null,
            )
        } catch (e: Exception) {
            null
        }
    }

    // Spoonacular -> Recipe (existing)
    fun mapToRecipe(detail: SpoonacularRecipeDetail): Recipe {
        return Recipe(
            id = "spoonacular_${detail.id}",
            title = detail.title,
            description = "From Spoonacular • ${detail.readyInMinutes ?: "?"} min total",
            imageUrl = detail.image,
            prepTimeMinutes = detail.readyInMinutes ?: 0,
            cookTimeMinutes = 0,
            servings = detail.servings ?: 2,
            difficulty = DifficultyLevel.EASY,
            mealType = MealType.DEFAULT,
            ingredients = detail.extendedIngredients?.map { ing ->
                val metric = ing.measures?.metric
                val displayName = buildString {
                    append(ing.originalName?.takeIf { it.isNotBlank() } ?: ing.name)
                    if (!ing.meta.isNullOrEmpty()) {
                        append(", ")
                        append(ing.meta.joinToString(", "))
                    }
                }
                Ingredient(
                    name = displayName,
                    amount = (metric?.amount ?: ing.amount)?.let { formatAmount(it) },
                    unit = metric?.unitShort ?: ing.unit,
                )
            } ?: emptyList(),
            instructions = detail.analyzedInstructions
                ?.flatMap { it.steps ?: emptyList() }
                ?.map { it.step }
                ?.takeIf { it.isNotEmpty() }
                ?: listOf("Instructions available at source."),
            sourceUrl = detail.sourceUrl,
            isFavorite = false,
            timesSelected = 0,
            lastSelectedDate = null,
        )
    }

    // MealDB -> Recipe (existing)
    fun mapMealDb(detail: MealDbDetail): Recipe {
        val ingredients = mutableListOf<Ingredient>()
        val names = listOfNotNull(
            detail.i1, detail.i2, detail.i3, detail.i4, detail.i5,
            detail.i6, detail.i7, detail.i8, detail.i9, detail.i10,
            detail.i11, detail.i12, detail.i13, detail.i14, detail.i15,
            detail.i16, detail.i17, detail.i18, detail.i19, detail.i20,
        )
        val measures = listOfNotNull(
            detail.m1, detail.m2, detail.m3, detail.m4, detail.m5,
            detail.m6, detail.m7, detail.m8, detail.m9, detail.m10,
            detail.m11, detail.m12, detail.m13, detail.m14, detail.m15,
            detail.m16, detail.m17, detail.m18, detail.m19, detail.m20,
        )
        for (index in names.indices) {
            val name = names[index].trim()
            if (name.isBlank()) continue
            val measure = measures.getOrNull(index)?.trim()?.takeIf { it.isNotBlank() }
            ingredients.add(Ingredient(name = name, amount = measure, unit = null))
        }

        val steps = detail.instructions
            ?.split(Regex("\\r?\\n+"))
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()

        val category = detail.category?.trim().orEmpty()
        val area = detail.area?.trim().orEmpty()
        val description = listOf("From TheMealDB", category, area)
            .filter { it.isNotBlank() }
            .joinToString(" • ")

        return Recipe(
            id = "mealdb_${detail.id}",
            title = detail.title,
            description = description,
            imageUrl = detail.thumb,
            prepTimeMinutes = 0,
            cookTimeMinutes = 0,
            servings = 1,
            difficulty = DifficultyLevel.EASY,
            mealType = mealTypeFromCategory(category),
            ingredients = ingredients,
            instructions = steps.ifEmpty { listOf("Instructions available at source.") },
            sourceUrl = detail.source?.takeIf { it.isNotBlank() },
        )
    }

    // Helper functions
    private fun mealTypeFromCuisineCourse(cuisine: String?, course: String?): MealType {
        val text = "${cuisine ?: ""} ${course ?: ""}".lowercase()
        return when {
            text.contains("breakfast") -> MealType.BREAKFAST
            text.contains("dessert") -> MealType.DESSERT
            text.contains("vegetarian") || text.contains("vegan") -> MealType.VEGETARIAN
            text.contains("seafood") || text.contains("fish") -> MealType.SEAFOOD
            text.contains("chicken") || text.contains("poultry") -> MealType.CHICKEN
            text.contains("beef") -> MealType.BEEF
            text.contains("pork") -> MealType.PORK
            text.contains("pasta") -> MealType.DEFAULT  // Map pasta to DEFAULT since no PASTA in MealType
            else -> MealType.DEFAULT
        }
    }

    private fun mealTypeFromCategory(category: String?): MealType = when (category?.lowercase()) {
        "beef" -> MealType.BEEF
        "chicken" -> MealType.CHICKEN
        "pork" -> MealType.PORK
        "seafood" -> MealType.SEAFOOD
        "vegetarian" -> MealType.VEGETARIAN
        "vegan" -> MealType.VEGAN
        "dessert" -> MealType.DESSERT
        "breakfast" -> MealType.BREAKFAST
        "pasta" -> MealType.DEFAULT
        else -> MealType.DEFAULT
    }

    private fun parseIsoDuration(iso: String?): Int {
        if (iso == null) return 0
        // Parse ISO 8601 duration like "PT30M" or "PT1H30M"
        val matcher = Regex("PT(?:(\\d+)H)?(?:(\\d+)M)?").matchEntire(iso)
        if (matcher != null) {
            val hours = matcher.groupValues[1]?.toIntOrNull() ?: 0
            val minutes = matcher.groupValues[2]?.toIntOrNull() ?: 0
            return hours * 60 + minutes
        }
        return 0
    }

    private fun parseIngredientText(text: String): Ingredient {
        // Try to parse "2 cups flour" or "1 lb chicken breast"
        val matcher = Regex("^([\\d./]+)\\s*(\\S+)?\\s+(.+)$").matchEntire(text.trim())
        if (matcher != null) {
            val amount = matcher.groupValues[1]
            val unit = matcher.groupValues[2]?.takeIf { it.isNotBlank() }
            val name = matcher.groupValues[3]
            return Ingredient(name = name, amount = amount, unit = unit)
        }
        return Ingredient(name = text, amount = null, unit = null)
    }

    // Nicely formats doubles: 1.0 -> "1", 1.5 -> "1.5", 0.75 -> "0.75"
    private fun formatAmount(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}