// Fridge inventory - tracks ingredients currently available
package com.dinnerrecipes.model

data class FridgeIngredient(
    val id: Long = 0L,
    val name: String,
    val quantity: String? = null,
    val unit: String? = null,
    val lastAddedDate: Long = System.currentTimeMillis(),
    val expirationDate: Long? = null,
) {
    val isExpired: Boolean
        get() = expirationDate != null && expirationDate < System.currentTimeMillis()
}

// User's current fridge contents
data class FridgeInventory(
    val ingredients: List<FridgeIngredient> = emptyList(),
) {
    val totalIngredients: Int
        get() = ingredients.size

    val isEmpty: Boolean
        get() = ingredients.isEmpty()
}
