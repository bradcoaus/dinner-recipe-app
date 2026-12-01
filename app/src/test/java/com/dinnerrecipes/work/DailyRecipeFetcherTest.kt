// Unit tests for the recipe model helpers
package com.dinnerrecipes.work

import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.Recipe
import org.junit.Assert.assertEquals
import org.junit.Test

class DailyRecipeFetcherTest {

    @Test
    fun totalTimeIsPrepPlusCook() {
        val recipe = Recipe(
            id = "test",
            title = "Test Recipe",
            prepTimeMinutes = 10,
            cookTimeMinutes = 25,
            difficulty = DifficultyLevel.EASY,
        )
        assertEquals(35, recipe.totalTimeMinutes)
    }

    @Test
    fun defaultsAreSensible() {
        val recipe = Recipe(id = "test", title = "Test Recipe")
        assertEquals(4, recipe.servings)
        assertEquals(DifficultyLevel.EASY, recipe.difficulty)
        assertEquals(false, recipe.isFavorite)
        assertEquals(0, recipe.totalTimeMinutes)
    }
}
