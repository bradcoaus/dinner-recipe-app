package com.dinnerrecipes.data

import com.dinnerrecipes.model.Recipe

/**
 * Extracts preference-relevant keywords from a recipe.
 * The output is a list of lowercase normalised tokens representing
 * what the dish is "about" — title words + main ingredient words.
 *
 * Deliberately simple: lowercase, split on non-letters, drop stop words.
 */
object PreferenceExtractor {

    // Common English words that don't reflect taste
    private val STOP_WORDS: Set<String> = setOf(
        "with", "and", "or", "the", "a", "an", "of", "for", "to",
        "in", "on", "at", "by", "from", "as", "is", "it", "its",
        "this", "that", "these", "those", "my", "your", "his", "her",
        "our", "their", "i", "you", "he", "she", "we", "they",
        "easy", "quick", "simple", "best", "classic", "homemade",
        "fresh", "large", "small", "medium", "boneless", "skinless",
        "chopped", "diced", "sliced", "minced", "ground", "whole",
        "raw", "cooked", "ripe", "dried", "canned", "frozen",
        "all", "purpose", "extra", "virgin", "optional", "to", "taste",
        "serving", "servings", "style", "recipe", "recipes",
        "new", "old", "good", "great", "one", "two", "three", "four",
        "five", "six", "seven", "eight", "nine", "ten",
        "ounce", "ounces", "pound", "pounds", "gram", "grams",
        "kilogram", "kilograms", "milliliter", "milliliters",
        "liter", "liters", "cup", "cups", "tablespoon", "tablespoons",
        "teaspoon", "teaspoons", "tbsp", "tsp", "ml", "kg", "lb", "oz",
        "piece", "pieces", "slice", "slices", "pinch", "pinches",
    )

    // Words shorter than this are ignored (e.g. "of", "a")
    private const val MIN_WORD_LENGTH = 3

    /**
     * Returns a list of keywords extracted from the recipe.
     * Title words get extra weight (appear twice) since the title is
     * the most descriptive signal about what the dish is.
     */
    fun extractKeywords(recipe: Recipe): List<String> {
        val keywords = mutableListOf<String>()

        // Title words — weighted x2 by inclusion twice
        val titleWords = tokenize(recipe.title)
        keywords.addAll(titleWords)
        keywords.addAll(titleWords)  // double weight

        // Ingredient names — one pass, but split "chicken thighs" into
        // "chicken" and "thighs" so each contributes independently
        recipe.ingredients.forEach { ingredient ->
            keywords.addAll(tokenize(ingredient.name))
        }

        return keywords
    }

    /**
     * Returns preference keywords from a bare title (used to rank search
     * results before their full details are fetched). Title words are
     * returned once here; ranking is relative so the x2 title weighting
     * used in [extractKeywords] would not change ordering.
     */
    fun keywordsFromTitle(title: String): List<String> = tokenize(title)

    private fun tokenize(text: String): List<String> {
        return text
            .lowercase()
            .split(Regex("[^a-z0-9]+"))
            .filter { it.length >= MIN_WORD_LENGTH }
            .filter { it !in STOP_WORDS }
            .filter { it.toIntOrNull() == null }  // drop pure numbers
    }
}

