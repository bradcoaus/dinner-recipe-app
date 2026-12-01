package com.dinnerrecipes.ui

enum class MealFilter(
    val displayName: String,
    val query: String?,
    val spoonacularType: String?,
    val mealDbCategory: String?,
) {
    ALL("All", "dinner", null, null),
    CHICKEN("Chicken", "chicken", null, "Chicken"),
    BEEF("Beef", "beef", null, "Beef"),
    PORK("Pork", "pork", null, "Pork"),
    VEGETARIAN("Vegetarian", "vegetarian", null, "Vegetarian"),
    PASTA("Pasta", "pasta", null, "Pasta"),
    SEAFOOD("Seafood", "seafood", null, "Seafood"),
}