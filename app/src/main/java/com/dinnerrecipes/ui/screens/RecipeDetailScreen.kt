// Recipe detail screen - shows ingredients and cooking steps
package com.dinnerrecipes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.dinnerrecipes.model.Ingredient
import com.dinnerrecipes.model.Recipe
import com.dinnerrecipes.ui.ClipboardUtils
import com.dinnerrecipes.ui.formatRecipeForSharing
import com.dinnerrecipes.ui.toShareContent

@Composable
fun RecipeDetailScreen(
    recipe: Recipe,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    keepScreenOn: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (keepScreenOn) {
        val view = LocalView.current
        DisposableEffect(Unit) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
    }
    // Live serving count — starts at the recipe's base, resets on each open
    var currentServings by remember(recipe.id) { mutableIntStateOf(recipe.servings.coerceAtLeast(1)) }
    val scale: Double = currentServings.toDouble() / recipe.servings.coerceAtLeast(1)

    val uriHandler = LocalUriHandler.current

    var showContextMenu by remember { mutableStateOf(false) }
    var contextMenuType by remember { mutableStateOf<ContextMenuType?>(null) }

    LazyColumn(modifier = modifier.fillMaxSize()) {

        // ---- 1. Hero image ----
        item(key = "hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onLongPress = {
                                if (!recipe.imageUrl.isNullOrBlank()) {
                                    contextMenuType = ContextMenuType.Image(recipe.imageUrl!!)
                                    showContextMenu = true
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (!recipe.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = recipe.imageUrl,
                        contentDescription = recipe.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Restaurant,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopStart)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .size(40.dp)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape),
                    ) {
                        Icon(
                            imageVector = if (recipe.isFavorite) {
                                Icons.Filled.Favorite
                            } else {
                                Icons.Filled.FavoriteBorder
                            },
                            contentDescription = if (recipe.isFavorite) {
                                "Remove from favorites"
                            } else {
                                "Add to favorites"
                            },
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // ---- 2. Title / metadata ----
        item(key = "meta") {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )

                if (!recipe.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = recipe.description,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        contextMenuType = ContextMenuType.Link(recipe.description!!)
                                        showContextMenu = true
                                    }
                                )
                            },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${recipe.totalTimeMinutes} min",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = recipe.difficulty.displayName,
                        style = MaterialTheme.typography.labelLarge,
                    )

                    // Serving stepper lives inline with the metadata
                    ServingStepper(
                        current = currentServings,
                        onDecrement = {
                            if (currentServings > 1) currentServings -= 1
                        },
                        onIncrement = { currentServings += 1 },
                    )
                }

                if (!recipe.sourceUrl.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    val url = recipe.sourceUrl
                    Text(
                        text = url,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onTap = { runCatching { uriHandler.openUri(url) } },
                                    onLongPress = {
                                        contextMenuType = ContextMenuType.Link(url)
                                        showContextMenu = true
                                    }
                                )
                            },
                    )
                }
            }
        }

        // ---- 3. Ingredients ----
        if (recipe.ingredients.isNotEmpty()) {
            item(key = "ingredients_header") {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        contextMenuType = ContextMenuType.Ingredients(
                                            recipe.ingredients.map { formatIngredient(it, scale) }
                                        )
                                        showContextMenu = true
                                    }
                                )
                            },
                    ) {
                        Text(
                            text = "Ingredients",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        if (scale != 1.0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "($currentServings servings)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (scale != 1.0) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Scaled to $currentServings servings",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            itemsIndexed(
                items = recipe.ingredients,
                key = { index, _ -> "ingredient_$index" },
            ) { _, ingredient ->
                val formatted = formatIngredient(ingredient, scale)
                Text(
                    text = "\u2022 $formatted",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    contextMenuType = ContextMenuType.Ingredients(listOf(formatted))
                                    showContextMenu = true
                                }
                            )
                        },
                )
            }
        }

        // ---- 4. Instructions ----
        if (recipe.instructions.isNotEmpty()) {
            item(key = "instructions_header") {
                Column(modifier = Modifier.padding(16.dp)) {
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onLongPress = {
                                        contextMenuType = ContextMenuType.Instructions(recipe.instructions)
                                        showContextMenu = true
                                    }
                                )
                            },
                    ) {
                        Text(
                            text = "Instructions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            itemsIndexed(
                items = recipe.instructions,
                key = { index, _ -> "step_$index" },
            ) { index, step ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onLongPress = {
                                    contextMenuType = ContextMenuType.SingleInstruction(step, index + 1)
                                    showContextMenu = true
                                }
                            )
                        },
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                    Spacer(modifier = Modifier.size(12.dp))
                    Text(
                        text = step,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        item(key = "footer_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Context menu dialog
    if (showContextMenu && contextMenuType != null) {
        ContextMenuDialog(
            type = contextMenuType!!,
            onDismiss = { showContextMenu = false; contextMenuType = null },
            recipe = recipe,
        )
    }
}

sealed class ContextMenuType {
    data class Image(val imageUrl: String) : ContextMenuType()
    data class Link(val url: String) : ContextMenuType()
    data class Ingredients(val ingredients: List<String>) : ContextMenuType()
    data class Instructions(val instructions: List<String>) : ContextMenuType()
    data class SingleInstruction(val instruction: String, val stepNumber: Int) : ContextMenuType()
}

@Composable
private fun ContextMenuDialog(
    type: ContextMenuType,
    onDismiss: () -> Unit,
    recipe: Recipe,
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = when (type) {
                    is ContextMenuType.Image -> "Image Options"
                    is ContextMenuType.Link -> "Link Options"
                    is ContextMenuType.Ingredients -> "Ingredients Options"
                    is ContextMenuType.Instructions -> "Instructions Options"
                    is ContextMenuType.SingleInstruction -> "Step ${type.stepNumber} Options"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                when (type) {
                    is ContextMenuType.Image -> {
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = "Copy Image URL",
                            onClick = {
                                ClipboardUtils.copyToClipboard(context, type.imageUrl, "image_url", "Image URL copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = "Share Image",
                            onClick = {
                                ClipboardUtils.shareImage(context, type.imageUrl, recipe.title)
                                onDismiss()
                            },
                        )
                    }
                    is ContextMenuType.Link -> {
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = "Copy Link",
                            onClick = {
                                ClipboardUtils.copyToClipboard(context, type.url, "url", "Link copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = "Share Link",
                            onClick = {
                                ClipboardUtils.shareText(context, type.url, recipe.title)
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Link,
                            text = "Open in Browser",
                            onClick = {
                                ClipboardUtils.openUrl(context, type.url)
                                onDismiss()
                            },
                        )
                    }
                    is ContextMenuType.Ingredients -> {
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = if (type.ingredients.size == 1) "Copy This Ingredient" else "Copy All Ingredients",
                            onClick = {
                                val text = type.ingredients.joinToString("\n") { "• $it" }
                                ClipboardUtils.copyToClipboard(context, text, "ingredients", "Ingredients copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = if (type.ingredients.size == 1) "Share This Ingredient" else "Share Ingredients",
                            onClick = {
                                val text = "Ingredients for ${recipe.title}:\n\n${type.ingredients.joinToString("\n") { "• $it" }}"
                                ClipboardUtils.shareText(context, text, recipe.title)
                                onDismiss()
                            },
                        )
                    }
                    is ContextMenuType.Instructions -> {
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = "Copy All Instructions",
                            onClick = {
                                val text = type.instructions.joinToString("\n") { "${type.instructions.indexOf(it) + 1}. $it" }
                                ClipboardUtils.copyToClipboard(context, text, "instructions", "Instructions copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = "Share Instructions",
                            onClick = {
                                val text = "Instructions for ${recipe.title}:\n\n${type.instructions.joinToString("\n") { "${type.instructions.indexOf(it) + 1}. $it" }}"
                                ClipboardUtils.shareText(context, text, recipe.title)
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = "Copy Full Recipe",
                            onClick = {
                                val shareContent = recipe.toShareContent()
                                val text = formatRecipeForSharing(shareContent)
                                ClipboardUtils.copyToClipboard(context, text, "recipe", "Full recipe copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = "Share Full Recipe",
                            onClick = {
                                val shareContent = recipe.toShareContent()
                                val text = formatRecipeForSharing(shareContent)
                                ClipboardUtils.shareText(context, text, recipe.title)
                                onDismiss()
                            },
                        )
                    }
                    is ContextMenuType.SingleInstruction -> {
                        MenuDialogButton(
                            icon = Icons.Filled.ContentCopy,
                            text = "Copy This Step",
                            onClick = {
                                ClipboardUtils.copyToClipboard(context, type.instruction, "instruction", "Step copied")
                                onDismiss()
                            },
                        )
                        MenuDialogButton(
                            icon = Icons.Filled.Share,
                            text = "Share This Step",
                            onClick = {
                                ClipboardUtils.shareText(context, "Step ${type.stepNumber}: ${type.instruction}", recipe.title)
                                onDismiss()
                            },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                MenuDialogButton(
                    icon = Icons.Filled.Close,
                    text = "Cancel",
                    onClick = onDismiss,
                )
            }
        },
        confirmButton = {},
        dismissButton = {},
    )
}

@Composable
private fun MenuDialogButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun ServingStepper(
    current: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        IconButton(
            onClick = onDecrement,
            enabled = current > 1,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Remove,
                contentDescription = "Fewer servings",
                tint = if (current > 1) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = "$current servings",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
        )
        IconButton(
            onClick = onIncrement,
            modifier = Modifier.size(32.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "More servings",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * Formats an ingredient line, applying a serving-scale multiplier
 * to the amount when it's a parseable number. Non-numeric amounts
 * (e.g. "a pinch", null) pass through unchanged.
 */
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

    // Handle simple "1", "1.5", "0.75" etc.
    val numeric = amount.trim().toDoubleOrNull() ?: return amount
    val scaled = numeric * scale

    // Whole numbers → "2", others → up to 2 decimals, trailing zeros stripped
    return if (scaled == scaled.toLong().toDouble()) {
        scaled.toLong().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", scaled)
            .trimEnd('0')
            .trimEnd('.')
    }
}