// TheMealDB client — free test key "1", no signup, no daily cap.
// Used as a fallback when the Spoonacular quota is exhausted.
package com.dinnerrecipes.data

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

object MealDbApi {

    private val client = OkHttpClient()
    private val gson = Gson()
    private const val BASE = "https://www.themealdb.com/api/json/v1/1"

    private fun encode(value: String): String = java.net.URLEncoder.encode(value, "UTF-8")

    private fun <T> get(url: String, type: Class<T>): T? {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            val body = response.body?.string() ?: return null
            return gson.fromJson(body, type)
        }
    }

    suspend fun filterByCategory(category: String): List<MealDbSummary> = withContext(Dispatchers.IO) {
        get("$BASE/filter.php?c=${encode(category)}", MealDbListResponse::class.java)?.meals.orEmpty()
    }

    suspend fun filterByIngredient(ingredient: String): List<MealDbSummary> = withContext(Dispatchers.IO) {
        get("$BASE/filter.php?i=${encode(ingredient)}", MealDbListResponse::class.java)?.meals.orEmpty()
    }

    suspend fun random(): MealDbDetail? = withContext(Dispatchers.IO) {
        get("$BASE/random.php", MealDbDetailResponse::class.java)?.meals?.firstOrNull()
    }

    suspend fun lookup(id: String): MealDbDetail? = withContext(Dispatchers.IO) {
        get("$BASE/lookup.php?i=${encode(id)}", MealDbDetailResponse::class.java)?.meals?.firstOrNull()
    }
}