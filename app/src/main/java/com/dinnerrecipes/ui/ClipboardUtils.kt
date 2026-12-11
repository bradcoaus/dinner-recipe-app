package com.dinnerrecipes.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.Recipe

object ClipboardUtils {
    fun copyToClipboard(context: Context, text: String, label: String = "text", message: String? = null) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, message ?: "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, text: String, subject: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        context.startActivity(Intent.createChooser(intent, "Share via"))
    }

    fun shareImage(context: Context, imageUrl: String, subject: String? = null) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(imageUrl))
            subject?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Share image via"))
        } catch (e: android.content.ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share image", Toast.LENGTH_SHORT).show()
        }
    }

    fun openUrl(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
        }
    }
}

data class RecipeShareContent(
    val title: String,
    val description: String?,
    val imageUrl: String?,
    val sourceUrl: String?,
    val ingredients: List<String>,
    val instructions: List<String>,
    val totalTimeMinutes: Int,
    val servings: Int,
    val difficulty: String
)

fun formatRecipeForSharing(content: RecipeShareContent): String {
    val builder = StringBuilder()
    builder.append(content.title).append("\n\n")

    content.description?.let { builder.append(it).append("\n\n") }

    builder.append("Time: ${content.totalTimeMinutes} min | Servings: ${content.servings} | Difficulty: ${content.difficulty}\n\n")

    if (content.ingredients.isNotEmpty()) {
        builder.append("INGREDIENTS:\n")
        content.ingredients.forEach { builder.append("• $it\n") }
        builder.append("\n")
    }

    if (content.instructions.isNotEmpty()) {
        builder.append("INSTRUCTIONS:\n")
        content.instructions.forEachIndexed { index, step ->
            builder.append("${index + 1}. $step\n")
        }
        builder.append("\n")
    }

    content.sourceUrl?.let { builder.append("Source: $it\n") }
    content.imageUrl?.let { builder.append("Image: $it\n") }

    return builder.toString()
}

fun Recipe.toShareContent(): RecipeShareContent {
    return RecipeShareContent(
        title = this.title,
        description = this.description,
        imageUrl = this.imageUrl,
        sourceUrl = this.sourceUrl,
        ingredients = this.ingredients.map { formatIngredient(it, 1.0) },
        instructions = this.instructions,
        totalTimeMinutes = this.totalTimeMinutes,
        servings = this.servings,
        difficulty = this.difficulty.displayName
    )
}

private fun formatIngredient(ingredient: Ingredient, scale: Double): String {
    val scaledAmount = scaleAmount(ingredient.amount, scale)

    return listOfNotNull(
        scaledAmount?.takeIf { it.isNotBlank() },
        ingredient.unit?.takeIf { it.isNotBlank() },
        ingredient.name,
    ).joinToString(" ")
}

private fun scaleAmount(amount: String?, scale: Double): String? {
    if (amount == null) return null
    if (scale == 1.0) return amount

    val numeric = amount.trim().toDoubleOrNull() ?: return amount
    val scaled = numeric * scale

    return if (scaled == scaled.toLong().toDouble()) {
        scaled.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", scaled)
            .trimEnd('0')
            .trimEnd('.')
    }
}