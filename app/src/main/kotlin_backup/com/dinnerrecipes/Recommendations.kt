// Simple fridge-based recommendation scoring
package com.dinnerrecipes.model

data class Recommendation(
    val recipe: Recipe,
    val matchedIngredients: List<String>,
    val score: Float,
)

/**
 * Ranks recipes by how many of their ingredients the user already has in the fridge.
 * Only recipes with at least one match are returned.
 */
fun recommendForFridge(
    recipes: List<Recipe>,
    fridge: List<FridgeIngredient>,
    limit: Int = 3,
): List<Recommendation> {
    if (fridge.isEmpty() || recipes.isEmpty()) return emptyList()

    val fridgeNames = fridge.map { it.name.lowercase().trim() }.filter { it.isNotBlank() }
    if (fridgeNames.isEmpty()) return emptyList()

    return recipes.mapNotNull { recipe ->
        val recipeNames = recipe.ingredients.map { it.name.lowercase().trim() }.filter { it.isNotBlank() }
        if (recipeNames.isEmpty()) return@mapNotNull null

        val matched = recipeNames.filter { recipeIngredient ->
            fridgeNames.any { fridgeItem ->
                fridgeItem.contains(recipeIngredient) || recipeIngredient.contains(fridgeItem)
            }
        }.distinct()

        if (matched.isEmpty()) {
            null
        } else {
            Recommendation(
                recipe = recipe,
                matchedIngredients = matched,
                score = matched.size.toFloat() / recipeNames.size,
            )
        }
    }
        .sortedWith(
            compareByDescending<Recommendation> { it.matchedIngredients.size }
                .thenByDescending { it.score }
        )
        .take(limit)
}
