package com.dinnerrecipes.data

import com.google.gson.annotations.SerializedName

data class MealDbListResponse(
    @SerializedName("meals") val meals: List<MealDbSummary>?,
)

data class MealDbSummary(
    @SerializedName("idMeal") val id: String,
    @SerializedName("strMeal") val title: String,
    @SerializedName("strMealThumb") val thumb: String?,
)

data class MealDbDetailResponse(
    @SerializedName("meals") val meals: List<MealDbDetail>?,
)

data class MealDbDetail(
    @SerializedName("idMeal") val id: String,
    @SerializedName("strMeal") val title: String,
    @SerializedName("strMealThumb") val thumb: String?,
    @SerializedName("strCategory") val category: String?,
    @SerializedName("strArea") val area: String?,
    @SerializedName("strInstructions") val instructions: String?,
    @SerializedName("strTags") val tags: String?,
    @SerializedName("strYoutube") val youtube: String?,
    @SerializedName("strSource") val source: String?,
    @SerializedName("strIngredient1") val i1: String?,
    @SerializedName("strIngredient2") val i2: String?,
    @SerializedName("strIngredient3") val i3: String?,
    @SerializedName("strIngredient4") val i4: String?,
    @SerializedName("strIngredient5") val i5: String?,
    @SerializedName("strIngredient6") val i6: String?,
    @SerializedName("strIngredient7") val i7: String?,
    @SerializedName("strIngredient8") val i8: String?,
    @SerializedName("strIngredient9") val i9: String?,
    @SerializedName("strIngredient10") val i10: String?,
    @SerializedName("strIngredient11") val i11: String?,
    @SerializedName("strIngredient12") val i12: String?,
    @SerializedName("strIngredient13") val i13: String?,
    @SerializedName("strIngredient14") val i14: String?,
    @SerializedName("strIngredient15") val i15: String?,
    @SerializedName("strIngredient16") val i16: String?,
    @SerializedName("strIngredient17") val i17: String?,
    @SerializedName("strIngredient18") val i18: String?,
    @SerializedName("strIngredient19") val i19: String?,
    @SerializedName("strIngredient20") val i20: String?,
    @SerializedName("strMeasure1") val m1: String?,
    @SerializedName("strMeasure2") val m2: String?,
    @SerializedName("strMeasure3") val m3: String?,
    @SerializedName("strMeasure4") val m4: String?,
    @SerializedName("strMeasure5") val m5: String?,
    @SerializedName("strMeasure6") val m6: String?,
    @SerializedName("strMeasure7") val m7: String?,
    @SerializedName("strMeasure8") val m8: String?,
    @SerializedName("strMeasure9") val m9: String?,
    @SerializedName("strMeasure10") val m10: String?,
    @SerializedName("strMeasure11") val m11: String?,
    @SerializedName("strMeasure12") val m12: String?,
    @SerializedName("strMeasure13") val m13: String?,
    @SerializedName("strMeasure14") val m14: String?,
    @SerializedName("strMeasure15") val m15: String?,
    @SerializedName("strMeasure16") val m16: String?,
    @SerializedName("strMeasure17") val m17: String?,
    @SerializedName("strMeasure18") val m18: String?,
    @SerializedName("strMeasure19") val m19: String?,
    @SerializedName("strMeasure20") val m20: String?,
)