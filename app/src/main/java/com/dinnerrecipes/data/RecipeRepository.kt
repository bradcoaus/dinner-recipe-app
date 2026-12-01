package com.dinnerrecipes.data

import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.MealType
import com.dinnerrecipes.model.Recipe

object RecipeRepository {

    suspend fun fetchRecipes(
        query: String,
        count: Int = 5,
        type: String? = null,
    ): List<Recipe> {
        val searchResults = SpoonacularApi.searchRecipes(query, number = count, type = type)
        if (searchResults.isEmpty()) return emptyList()

        return searchResults.mapNotNull { result ->
            val detail = SpoonacularApi.getRecipeDetails(result.id) ?: return@mapNotNull null
            mapToRecipe(detail)
        }
    }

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
                // Prefer the source's original name (has the cut), append prep meta ("quartered")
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
            lastSelectedDate = null
        )
    }

    // Maps a TheMealDB detail into the app's Recipe model.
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

    private fun mealTypeFromCategory(category: String): MealType = when (category.lowercase()) {
        "beef" -> MealType.BEEF
        "chicken" -> MealType.CHICKEN
        "pork" -> MealType.PORK
        "seafood" -> MealType.SEAFOOD
        "vegetarian" -> MealType.VEGETARIAN
        "vegan" -> MealType.VEGAN
        "dessert" -> MealType.DESSERT
        "breakfast" -> MealType.BREAKFAST
        else -> MealType.DEFAULT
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