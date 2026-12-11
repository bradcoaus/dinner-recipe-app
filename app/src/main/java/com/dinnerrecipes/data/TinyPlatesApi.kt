package com.dinnerrecipes.data

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.Gson

// Tiny Plates API Models
data class TinyPlatesRecipe(
    @SerializedName("id") val id: String,
    @SerializedName("title") val title: String,
    @SerializedName("description") val description: String?,
    @SerializedName("image_url") val imageUrl: String?,
    @SerializedName("source_url") val sourceUrl: String?,
    @SerializedName("prep_time_minutes") val prepTimeMinutes: Int?,
    @SerializedName("cook_time_minutes") val cookTimeMinutes: Int?,
    @SerializedName("total_time_minutes") val totalTimeMinutes: Int?,
    @SerializedName("servings") val servings: Int?,
    @SerializedName("ingredients") val ingredients: List<TinyPlatesIngredient>,
    @SerializedName("steps") val steps: List<String>,
    @SerializedName("diets") val diets: List<String>?,
    @SerializedName("allergens") val allergens: TinyPlatesAllergens?,
    @SerializedName("nutrition") val nutrition: TinyPlatesNutrition?,
)

data class TinyPlatesIngredient(
    @SerializedName("name") val name: String,
    @SerializedName("quantity") val quantity: Double?,
    @SerializedName("unit") val unit: String?,
    @SerializedName("original_text") val originalText: String?,
)

data class TinyPlatesAllergens(
    @SerializedName("contains") val contains: List<String>?,
    @SerializedName("may_contain") val mayContain: List<String>?,
)

data class TinyPlatesNutrition(
    @SerializedName("calories") val calories: Double?,
    @SerializedName("protein_g") val proteinG: Double?,
    @SerializedName("fat_g") val fatG: Double?,
    @SerializedName("carbs_g") val carbsG: Double?,
    @SerializedName("fiber_g") val fiberG: Double?,
    @SerializedName("sugar_g") val sugarG: Double?,
    @SerializedName("sodium_mg") val sodiumMg: Double?,
)

data class TinyPlatesSearchResponse(
    @SerializedName("recipes") val recipes: List<TinyPlatesRecipe>,
    @SerializedName("page") val page: Int?,
    @SerializedName("limit") val limit: Int?,
    @SerializedName("total") val total: Int?,
)

object TinyPlatesApi {

    private val client = OkHttpClient()
    private val gson = Gson()
    private const val BASE_URL = "https://api.tinyplates.dev"

    // API key should be stored in local.properties
    private val apiKey: String
        get() = try {
            val props = java.util.Properties()
            val file = java.io.File("local.properties")
            if (file.exists()) {
                file.inputStream().use { props.load(it) }
            }
            props.getProperty("TINYPLATES_API_KEY") ?: ""
        } catch (e: Exception) {
            ""
        }

    private val hasValidKey: Boolean
        get() = apiKey.isNotBlank()

    suspend fun searchRecipes(
        query: String,
        filters: Map<String, String> = emptyMap(),
        page: Int = 1,
        limit: Int = 20,
    ): List<TinyPlatesRecipe> = withContext(Dispatchers.IO) {
        if (!hasValidKey) return@withContext emptyList()

        val sb = StringBuilder("$BASE_URL/v1/recipes?")
        if (query.isNotBlank()) {
            sb.append("q=${java.net.URLEncoder.encode(query, "UTF-8")}&")
        }
        filters.forEach { (key, value) ->
            sb.append("$key=${java.net.URLEncoder.encode(value, "UTF-8")}&")
        }
        sb.append("page=$page&")
        sb.append("limit=$limit")

        val url = sb.toString()
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, TinyPlatesSearchResponse::class.java)
            result.recipes
        }
    }

    suspend fun getRecipe(id: String): TinyPlatesRecipe? = withContext(Dispatchers.IO) {
        if (!hasValidKey) return@withContext null

        val url = "$BASE_URL/v1/recipes/$id"
        val request = Request.Builder()
            .url(url)
            .addHeader("Authorization", "Bearer $apiKey")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            gson.fromJson(body, TinyPlatesRecipe::class.java)
        }
    }

    // Enrich an existing recipe with nutrition/allergen data
    suspend fun enrichRecipe(recipeId: String): TinyPlatesRecipe? = withContext(Dispatchers.IO) {
        if (!hasValidKey) return@withContext null
        // Try to find by title search first
        val results = searchRecipes(query = recipeId, limit = 1)
        results.firstOrNull()
    }
}