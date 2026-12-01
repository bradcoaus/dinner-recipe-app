// Recipe model - represents a single recipe in the app
package com.dinnerrecipes.model

data class Recipe(
    val id: String,
    val title: String,
    val description: String? = null,
    val imageUrl: String? = null,
    val prepTimeMinutes: Int = 0,
    val cookTimeMinutes: Int = 0,
    val servings: Int = 4,
    val difficulty: DifficultyLevel = DifficultyLevel.EASY,
    val mealType: MealType = MealType.DEFAULT,
    val ingredients: List<Ingredient> = emptyList(),
    val instructions: List<String> = emptyList(),
    val sourceUrl: String? = null,
    val isFavorite: Boolean = false,
    val timesSelected: Int = 0,
    val lastSelectedDate: Long? = null,
) {
    val totalTimeMinutes: Int
        get() = prepTimeMinutes + cookTimeMinutes
}

enum class DifficultyLevel(val displayName: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
    EXPERT("Expert"),
}

enum class MealType(val displayName: String) {
    DEFAULT("Any"),
    VEGETARIAN("Vegetarian"),
    VEGAN("Vegan"),
    SEAFOOD("Seafood"),
    CHICKEN("Chicken"),
    BEEF("Beef"),
    PORK("Pork"),
    DESSERT("Dessert"),
    BREAKFAST("Breakfast"),
}

// Ingredient data class - stores what's needed for a recipe
data class Ingredient(
    val name: String,
    val amount: String? = null,
    val unit: String? = null,
)
