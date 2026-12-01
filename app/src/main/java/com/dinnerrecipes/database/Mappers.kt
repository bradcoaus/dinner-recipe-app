// Mapping helpers between Room entities and domain models
package com.dinnerrecipes.database

import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.FridgeIngredient
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.MealType
import com.dinnerrecipes.model.Recipe

private const val INSTRUCTION_SEPARATOR = "\n"

fun RecipeEntity.toModel(ingredients: List<RecipeIngredientEntity> = emptyList()): Recipe = Recipe(
    id = id,
    title = title,
    description = description,
    imageUrl = imageUrl,
    prepTimeMinutes = prepTimeMinutes,
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    difficulty = runCatching { DifficultyLevel.valueOf(difficulty) }.getOrDefault(DifficultyLevel.EASY),
    mealType = runCatching { MealType.valueOf(mealType) }.getOrDefault(MealType.DEFAULT),
    ingredients = ingredients.map { it.toModel() },
    instructions = instructions.split(INSTRUCTION_SEPARATOR).filter { it.isNotBlank() },
    sourceUrl = sourceUrl,
    isFavorite = isFavorite,
    timesSelected = timesSelected,
    lastSelectedDate = lastSelectedDate,
)

fun Recipe.toEntity(status: String = "PICK"): RecipeEntity = RecipeEntity(
    id = id,
    title = title,
    description = description,
    imageUrl = imageUrl,
    prepTimeMinutes = prepTimeMinutes,
    cookTimeMinutes = cookTimeMinutes,
    servings = servings,
    difficulty = difficulty.name,
    mealType = mealType.name,
    instructions = instructions.joinToString(INSTRUCTION_SEPARATOR),
    sourceUrl = sourceUrl,
    isFavorite = isFavorite,
    timesSelected = timesSelected,
    lastSelectedDate = lastSelectedDate,
    status = status,
)

fun RecipeIngredientEntity.toModel(): Ingredient = Ingredient(
    name = ingredientName,
    amount = amountText ?: quantity.toString(),
    unit = unit,
)

fun Ingredient.toEntity(recipeId: String): RecipeIngredientEntity = RecipeIngredientEntity(
    recipeId = recipeId,
    ingredientName = name,
    quantity = amount?.toDoubleOrNull() ?: 0.0,
    unit = unit,
    amountText = amount,
)

fun FridgeInventoryEntity.toModel(): FridgeIngredient = FridgeIngredient(
    id = id,
    name = name,
    quantity = quantity.toString(),
    unit = unit,
)

fun FridgeIngredient.toEntity(): FridgeInventoryEntity = FridgeInventoryEntity(
    id = id,
    name = name,
    quantity = quantity?.toDoubleOrNull() ?: 0.0,
    unit = unit,
)