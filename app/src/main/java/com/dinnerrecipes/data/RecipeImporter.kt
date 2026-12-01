// Imports a recipe from a URL by reading schema.org JSON-LD (with an HTML fallback)
package com.dinnerrecipes.data

import com.dinnerrecipes.model.DifficultyLevel
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.MealType
import com.dinnerrecipes.model.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

object RecipeImporter {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun importRecipe(url: String): Recipe = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                    "(KHTML, like Gecko) Chrome/120.0 Safari/537.36",
            )
            .header("Accept", "text/html,application/xhtml+xml")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code} while fetching the page")
            }
            val html = response.body?.string().orEmpty()
            if (html.isBlank()) throw IOException("The page returned no content")
            parse(url, html)
        }
    }

    fun parse(url: String, html: String): Recipe {
        val document = Jsoup.parse(html, url)
        val recipeJson = findRecipeJson(document)
        return if (recipeJson != null) {
            fromJsonLd(url, document, recipeJson)
        } else {
            fromHtml(url, document)
        }
    }

    private fun findRecipeJson(document: Document): JSONObject? {
        for (script in document.select("script[type=application/ld+json]")) {
            val raw = script.data().trim()
            if (raw.isEmpty()) continue
            val node: Any? = runCatching { JSONObject(raw) }.getOrNull()
                ?: runCatching { JSONArray(raw) }.getOrNull()
                ?: continue
            findRecipeNode(node)?.let { return it }
        }
        return null
    }

    private fun findRecipeNode(value: Any?): JSONObject? = when (value) {
        is JSONObject -> {
            val type = value.opt("@type")
            val isRecipe = when (type) {
                is String -> type.contains("Recipe", ignoreCase = true)
                is JSONArray -> (0 until type.length()).any {
                    type.optString(it).contains("Recipe", ignoreCase = true)
                }
                else -> false
            }
            if (isRecipe) {
                value
            } else {
                value.optJSONObject("@graph")?.let { graph ->
                    findRecipeNode(graph)?.let { return it }
                }
                value.keys().asSequence()
                    .mapNotNull { key -> findRecipeNode(value.opt(key)) }
                    .firstOrNull()
            }
        }

        is JSONArray -> (0 until value.length()).asSequence()
            .mapNotNull { index -> findRecipeNode(value.opt(index)) }
            .firstOrNull()

        else -> null
    }

    private fun fromJsonLd(url: String, document: Document, json: JSONObject): Recipe {
        val title = json.optString("name").ifBlank {
            document.title().ifBlank { "Imported Recipe" }
        }
        val description = json.optString("description").takeIf { it.isNotBlank() }
        val imageUrl = extractImage(json.opt("image"))
            ?: document.selectFirst("meta[property=og:image]")?.attr("content")?.takeIf { it.isNotBlank() }

        val prepMinutes = parseIsoDuration(json.optString("prepTime"))
        val totalMinutes = parseIsoDuration(json.optString("totalTime"))
        var cookMinutes = parseIsoDuration(json.optString("cookTime"))
        if (cookMinutes == 0 && totalMinutes > prepMinutes) {
            cookMinutes = totalMinutes - prepMinutes
        }

        val ingredients = extractIngredients(json.opt("recipeIngredient"))
        val instructions = extractInstructions(json.opt("recipeInstructions"))
        val servings = parseServings(json.opt("recipeYield"))

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            description = description,
            imageUrl = imageUrl,
            prepTimeMinutes = prepMinutes,
            cookTimeMinutes = cookMinutes,
            servings = servings,
            difficulty = guessDifficulty(prepMinutes + cookMinutes),
            mealType = guessMealType(title, ingredients),
            ingredients = ingredients,
            instructions = instructions,
            sourceUrl = url,
        )
    }

    private fun fromHtml(url: String, document: Document): Recipe {
        val title = document.selectFirst("h1")?.text()?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: document.title().ifBlank { "Imported Recipe" }
        val description = document.selectFirst("meta[name=description]")?.attr("content")
            ?.takeIf { it.isNotBlank() }
        val imageUrl = document.selectFirst("meta[property=og:image]")?.attr("content")
            ?.takeIf { it.isNotBlank() }

        val ingredientSelectors = listOf(
            "ul.recipe-ingredients li",
            "div.recipe-ingredients li",
            "[class*=ingredient] li",
            "ul.ingredients li",
        )
        val ingredientTexts = ingredientSelectors.asSequence()
            .map { selector -> document.select(selector).map { it.text().trim() } }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        val instructionSelectors = listOf(
            "ol.recipe-instructions li",
            "div.recipe-instructions li",
            "[class*=instruction] li",
            "[class*=method] li",
        )
        val instructionTexts = instructionSelectors.asSequence()
            .map { selector -> document.select(selector).map { it.text().trim() } }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()

        val ingredients = ingredientTexts
            .filter { it.isNotBlank() }
            .map { parseIngredient(it) }

        return Recipe(
            id = UUID.randomUUID().toString(),
            title = title,
            description = description,
            imageUrl = imageUrl,
            ingredients = ingredients,
            instructions = instructionTexts.filter { it.isNotBlank() },
            sourceUrl = url,
        )
    }

    private fun extractImage(value: Any?): String? = when (value) {
        is String -> value.takeIf { it.isNotBlank() }
        is JSONArray -> (0 until value.length())
            .mapNotNull { extractImage(value.opt(it)) }
            .firstOrNull()

        is JSONObject -> value.optString("url").takeIf { it.isNotBlank() }
            ?: extractImage(value.opt("image"))

        else -> null
    }

    private fun extractIngredients(value: Any?): List<Ingredient> = when (value) {
        is JSONArray -> (0 until value.length())
            .mapNotNull { index -> value.opt(index)?.toString() }
            .map { Jsoup.parse(it).text().trim() }
            .filter { it.isNotBlank() }
            .map { parseIngredient(it) }

        is String -> value.split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { parseIngredient(it) }

        else -> emptyList()
    }

    private fun extractInstructions(value: Any?): List<String> = when (value) {
        is JSONArray -> (0 until value.length())
            .flatMap { index -> extractInstructions(value.opt(index)) }

        is JSONObject -> {
            val text = value.optString("text")
            if (text.isNotBlank()) {
                listOf(Jsoup.parse(text).text().trim())
            } else {
                extractInstructions(value.opt("itemListElement"))
            }
        }

        is String -> value.split("\n")
            .map { Jsoup.parse(it).text().trim() }
            .filter { it.isNotBlank() }

        else -> emptyList()
    }

    private fun parseIngredient(text: String): Ingredient {
        val cleaned = text.trim().removePrefix("-").trim()
        val amountMatch = Regex("^([0-9]+(?:[.,/][0-9]+)?(?:\\s+[0-9]+/[0-9]+)?)\\s*(.*)$")
            .find(cleaned)
        if (amountMatch == null) return Ingredient(name = cleaned)

        val amount = amountMatch.groupValues[1]
        val rest = amountMatch.groupValues[2].trim()
        val unitMatch = Regex("^(cups?|g|kg|ml|l|tbsp|tsp|oz|lb|cloves?|cans?|slices?|pieces?)\\b\\s*(.*)$", RegexOption.IGNORE_CASE)
            .find(rest)
        return if (unitMatch != null) {
            Ingredient(
                name = unitMatch.groupValues[2].ifBlank { rest },
                amount = amount,
                unit = unitMatch.groupValues[1],
            )
        } else {
            Ingredient(name = rest.ifBlank { cleaned }, amount = amount)
        }
    }

    private fun parseIsoDuration(value: String?): Int {
        if (value.isNullOrBlank()) return 0
        val match = Regex("P(?:(\\d+)D)?T?(?:(\\d+)H)?(?:(\\d+)M)?").find(value) ?: return 0
        val days = match.groupValues[1].toIntOrNull() ?: 0
        val hours = match.groupValues[2].toIntOrNull() ?: 0
        val minutes = match.groupValues[3].toIntOrNull() ?: 0
        return days * 24 * 60 + hours * 60 + minutes
    }

    private fun parseServings(value: Any?): Int {
        val text = when (value) {
            is Number -> return value.toInt()
            is JSONArray -> value.opt(0)?.toString().orEmpty()
            else -> value?.toString().orEmpty()
        }
        return Regex("\\d+").find(text)?.value?.toIntOrNull() ?: 4
    }

    private fun guessDifficulty(totalMinutes: Int): DifficultyLevel = when {
        totalMinutes <= 30 -> DifficultyLevel.EASY
        totalMinutes <= 60 -> DifficultyLevel.MEDIUM
        else -> DifficultyLevel.HARD
    }

    private fun guessMealType(title: String, ingredients: List<Ingredient>): MealType {
        val haystack = (title + " " + ingredients.joinToString(" ") { it.name }).lowercase()
        return when {
            haystack.contains("breakfast") || haystack.contains("pancake") -> MealType.BREAKFAST
            haystack.contains("dessert") || haystack.contains("cake") || haystack.contains("cookie") -> MealType.DESSERT
            haystack.contains("chicken") -> MealType.CHICKEN
            haystack.contains("beef") || haystack.contains("steak") -> MealType.BEEF
            haystack.contains("pork") || haystack.contains("bacon") -> MealType.PORK
            haystack.contains("fish") || haystack.contains("salmon") || haystack.contains("shrimp") -> MealType.SEAFOOD
            haystack.contains("vegan") -> MealType.VEGAN
            haystack.contains("vegetarian") || haystack.contains("veggie") -> MealType.VEGETARIAN
            else -> MealType.DEFAULT
        }
    }
}
