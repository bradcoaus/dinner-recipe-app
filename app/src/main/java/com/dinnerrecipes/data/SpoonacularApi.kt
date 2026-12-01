package com.dinnerrecipes.data

import com.dinnerrecipes.BuildConfig
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class QuotaExceededException(message: String) : Exception(message)
class InvalidApiKeyException(message: String) : Exception(message)

object SpoonacularApi {

    private val client = OkHttpClient()
    private val gson = Gson()
    private const val BASE_URL = "https://api.spoonacular.com"

    suspend fun searchRecipes(
        query: String,
        number: Int = 5,
        type: String? = null,
        includeIngredients: String? = null,
    ): List<SpoonacularSearchResult> {
        return withContext(Dispatchers.IO) {
            val sb = StringBuilder()
            sb.append("$BASE_URL/recipes/complexSearch")
            sb.append("?apiKey=${BuildConfig.SPOONACULAR_API_KEY}")
            if (query.isNotBlank()) {
                sb.append("&query=${java.net.URLEncoder.encode(query, "UTF-8")}")
            }
            sb.append("&number=$number")
            if (type != null) sb.append("&type=${java.net.URLEncoder.encode(type, "UTF-8")}")
            if (!includeIngredients.isNullOrBlank()) {
                sb.append("&includeIngredients=${java.net.URLEncoder.encode(includeIngredients, "UTF-8")}")
            }

            val request = Request.Builder().url(sb.toString()).build()
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 402 -> throw QuotaExceededException(
                        "Daily Spoonacular quota reached. Resets at midnight UTC."
                    )
                    response.code == 401 -> throw InvalidApiKeyException(
                        "Spoonacular API key rejected. Check local.properties."
                    )
                    !response.isSuccessful -> throw Exception("Spoonacular search failed: ${response.code}")
                }
                val body = response.body?.string() ?: return@withContext emptyList()
                gson.fromJson(body, SpoonacularSearchResponse::class.java).results
            }
        }
    }

    suspend fun getRecipeDetails(id: Int): SpoonacularRecipeDetail? {
        return withContext(Dispatchers.IO) {
            val url = "$BASE_URL/recipes/$id/information?apiKey=${BuildConfig.SPOONACULAR_API_KEY}"
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 402 -> throw QuotaExceededException(
                        "Daily Spoonacular quota reached."
                    )
                    response.code == 401 -> throw InvalidApiKeyException(
                        "Spoonacular API key rejected."
                    )
                    !response.isSuccessful -> return@withContext null
                }
                val body = response.body?.string() ?: return@withContext null
                gson.fromJson(body, SpoonacularRecipeDetail::class.java)
            }
        }
    }
}