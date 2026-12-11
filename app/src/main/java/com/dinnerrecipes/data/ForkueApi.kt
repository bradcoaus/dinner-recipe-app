package com.dinnerrecipes.data

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.Gson

// Forkue API Models
data class ForkueRecipeCard(
    @SerializedName("name") val name: String,
    @SerializedName("url") val url: String,
    @SerializedName("cuisine") val cuisine: String?,
    @SerializedName("course") val course: String?,
    @SerializedName("minutes") val minutes: ForkueMinutes?,
    @SerializedName("thumbnail") val thumbnail: String?,
    @SerializedName("ingredients") val ingredients: List<ForkueIngredient>?,
    @SerializedName("method") val method: List<String>?,
    @SerializedName("diet") val diet: List<String>?,
    @SerializedName("nutrition") val nutrition: ForkueNutrition?,
    @SerializedName("attributionHtml") val attributionHtml: String?,
)

data class ForkueMinutes(
    @SerializedName("prep") val prep: Int?,
    @SerializedName("cook") val cook: Int?,
    @SerializedName("total") val total: Int?,
)

data class ForkueIngredient(
    @SerializedName("name") val name: String,
    @SerializedName("amount") val amount: Double?,
    @SerializedName("unit") val unit: String?,
)

data class ForkueNutrition(
    @SerializedName("calories") val calories: Double?,
    @SerializedName("protein_g") val proteinG: Double?,
    @SerializedName("fat_g") val fatG: Double?,
    @SerializedName("carbs_g") val carbsG: Double?,
)

data class ForkueCuisineResponse(
    @SerializedName("cuisine") val cuisine: String,
    @SerializedName("recipes") val recipes: List<ForkueRecipeCard>,
)

data class ForkueIndexResponse(
    @SerializedName("recipes") val recipes: List<ForkueRecipeCard>,
)

object ForkueApi {

    private val client = OkHttpClient()
    private val gson = Gson()
    private const val BASE_URL = "https://forkue.com"

    // Search recipes by query
    suspend fun searchRecipes(query: String): List<ForkueRecipeCard> = withContext(Dispatchers.IO) {
        val encodedQuery = java.net.URLEncoder.encode(query.trim(), "UTF-8")
        val url = "$BASE_URL/api/recipe.php?q=$encodedQuery&full=1"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, ForkueSearchResponse::class.java)
            result.recipes
        }
    }

    // Get all recipe cards (for browsing)
    suspend fun getAllRecipes(): List<ForkueRecipeCard> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/open/v1/index.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, ForkueIndexResponse::class.java)
            result.recipes
        }
    }

    // Get recipes by cuisine
    suspend fun getRecipesByCuisine(cuisine: String): List<ForkueRecipeCard> = withContext(Dispatchers.IO) {
        val encodedCuisine = java.net.URLEncoder.encode(cuisine.trim().lowercase(), "UTF-8")
        val url = "$BASE_URL/open/v1/cuisines/$encodedCuisine.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, ForkueCuisineResponse::class.java)
            result.recipes
        }
    }

    // Get recipe by slug from URL
    suspend fun getRecipeBySlug(slug: String): ForkueRecipeCard? = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/open/v1/recipes/$slug.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            gson.fromJson(body, ForkueRecipeCard::class.java)
        }
    }

    // Get random recipe of the day
    suspend fun getTodaysRecipe(): ForkueRecipeCard? = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/open/v1/today.json"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            val result = gson.fromJson(body, ForkueTodayResponse::class.java)
            result.recipe
        }
    }

    private data class ForkueSearchResponse(
        @SerializedName("recipes") val recipes: List<ForkueRecipeCard>,
    )

    private data class ForkueTodayResponse(
        @SerializedName("recipe") val recipe: ForkueRecipeCard?,
    )
}