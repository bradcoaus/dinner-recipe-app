package com.dinnerrecipes.data

import com.google.gson.annotations.SerializedName

data class SpoonacularSearchResponse(
    @SerializedName("results") val results: List<SpoonacularSearchResult>
)

data class SpoonacularSearchResult(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("image") val image: String?,
)

data class SpoonacularRecipeDetail(
    @SerializedName("id") val id: Int,
    @SerializedName("title") val title: String,
    @SerializedName("image") val image: String?,
    @SerializedName("readyInMinutes") val readyInMinutes: Int?,
    @SerializedName("servings") val servings: Int?,
    @SerializedName("sourceUrl") val sourceUrl: String?,
    @SerializedName("extendedIngredients") val extendedIngredients: List<SpoonacularIngredient>?,
    @SerializedName("analyzedInstructions") val analyzedInstructions: List<SpoonacularInstructionGroup>?
)

data class SpoonacularIngredient(
    @SerializedName("name") val name: String,
    @SerializedName("amount") val amount: Double?,
    @SerializedName("unit") val unit: String?,
    @SerializedName("original") val original: String?,
    @SerializedName("originalName") val originalName: String?,
    @SerializedName("originalString") val originalString: String?,
    @SerializedName("meta") val meta: List<String>?,
    @SerializedName("measures") val measures: SpoonacularMeasures?,
)

data class SpoonacularMeasures(
    @SerializedName("metric") val metric: SpoonacularMetricMeasure?,
)

data class SpoonacularMetricMeasure(
    @SerializedName("amount") val amount: Double?,
    @SerializedName("unitShort") val unitShort: String?,
    @SerializedName("unitLong") val unitLong: String?,
)

data class SpoonacularInstructionGroup(
    @SerializedName("steps") val steps: List<SpoonacularStep>?
)

data class SpoonacularStep(
    @SerializedName("step") val step: String
)