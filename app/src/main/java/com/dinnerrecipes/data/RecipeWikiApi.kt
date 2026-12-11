package com.dinnerrecipes.data

import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import com.google.gson.Gson

// RecipeWiki API Models (schema.org Recipe)
data class RecipeWikiRecipe(
    @SerializedName("@context") val context: String?,
    @SerializedName("@type") val type: String?,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String?,
    @SerializedName("image") val image: List<String>?,
    @SerializedName("recipeIngredient") val recipeIngredient: List<String>?,
    @SerializedName("recipeInstructions") val recipeInstructions: List<RecipeWikiInstruction>?,
    @SerializedName("prepTime") val prepTime: String?, // ISO 8601 duration
    @SerializedName("cookTime") val cookTime: String?, // ISO 8601 duration
    @SerializedName("totalTime") val totalTime: String?, // ISO 8601 duration
    @SerializedName("recipeYield") val recipeYield: String?,
    @SerializedName("recipeCuisine") val recipeCuisine: String?,
    @SerializedName("recipeCategory") val recipeCategory: String?,
    @SerializedName("url") val url: String?,
    @SerializedName("recipeWiki") val recipeWiki: RecipeWikiExtra?,
)

data class RecipeWikiInstruction(
    @SerializedName("@type") val type: String?,
    @SerializedName("text") val text: String?,
)

data class RecipeWikiExtra(
    @SerializedName("slug") val slug: String?,
    @SerializedName("tags") val tags: List<String>?,
    @SerializedName("allergens") val allergens: List<String>?,
)

data class RecipeWikiSearchResponse(
    @SerializedName("recipes") val recipes: List<RecipeWikiRecipe>,
    @SerializedName("page") val page: Int?,
    @SerializedName("limit") val limit: Int?,
    @SerializedName("total") val total: Int?,
)

data class RecipeWikiTagsResponse(
    @SerializedName("tags") val tags: List<RecipeWikiTag>,
)

data class RecipeWikiTag(
    @SerializedName("name") val name: String,
    @SerializedName("count") val count: Int,
)

data class RecipeWikiAllergensResponse(
    @SerializedName("allergens") val allergens: List<String>,
)

object RecipeWikiApi {

    private val client = OkHttpClient()
    private val gson = Gson()
    private const val BASE_URL = "https://www.recipewiki.com"

    // Search recipes
    suspend fun searchRecipes(
        query: String,
        tags: List<String> = emptyList(),
        cuisine: String? = null,
        course: String? = null,
        sort: String = "newest", // newest, quickest, title
        page: Int = 1,
        limit: Int = 20,
    ): List<RecipeWikiRecipe> = withContext(Dispatchers.IO) {
        val sb = StringBuilder("$BASE_URL/api/v1/recipes?")
        if (query.isNotBlank()) {
            sb.append("q=${java.net.URLEncoder.encode(query, "UTF-8")}&")
        }
        tags.forEach { tag ->
            sb.append("tag=${java.net.URLEncoder.encode(tag, "UTF-8")}&")
        }
        cuisine?.let { sb.append("cuisine=${java.net.URLEncoder.encode(it, "UTF-8")}&") }
        course?.let { sb.append("course=${java.net.URLEncoder.encode(it, "UTF-8")}&") }
        sb.append("sort=${java.net.URLEncoder.encode(sort, "UTF-8")}&")
        sb.append("page=$page&")
        sb.append("limit=$limit")

        val url = sb.toString()
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, RecipeWikiSearchResponse::class.java)
            result.recipes
        }
    }

    // Get single recipe by slug
    suspend fun getRecipe(slug: String): RecipeWikiRecipe? = withContext(Dispatchers.IO) {
        val encodedSlug = java.net.URLEncoder.encode(slug, "UTF-8")
        val url = "$BASE_URL/api/v1/recipes/$encodedSlug"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            gson.fromJson(body, RecipeWikiRecipe::class.java)
        }
    }

    // Get all tags
    suspend fun getTags(group: String? = null): List<RecipeWikiTag> = withContext(Dispatchers.IO) {
        val sb = StringBuilder("$BASE_URL/api/v1/tags")
        group?.let { sb.append("?group=${java.net.URLEncoder.encode(it, "UTF-8")}") }
        val url = sb.toString()
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, RecipeWikiTagsResponse::class.java)
            result.tags
        }
    }

    // Get all allergens
    suspend fun getAllergens(): List<String> = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/api/v1/allergens"
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext emptyList()
            val body = response.body?.string() ?: return@withContext emptyList()
            val result = gson.fromJson(body, RecipeWikiAllergensResponse::class.java)
            result.allergens
        }
    }

    // Get random recipes (using search with sort by newest and random page)
    suspend fun getRandomRecipes(count: Int = 10): List<RecipeWikiRecipe> = withContext(Dispatchers.IO) {
        // Get total count first to pick random page
        val totalRecipes = searchRecipes(query = "", sort = "newest", limit = 1).let {
            if (it.isNotEmpty()) {
                // We can't easily get total, so just use first page
                searchRecipes(query = "", sort = "newest", limit = count)
            } else {
                emptyList()
            }
        }
        totalRecipes.shuffled().take(count)
    }
}