// Today screen - shows the 3 picks for the day, fridge suggestions, and explore list
package com.dinnerrecipes.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.dinnerrecipes.model.Recipe
import com.dinnerrecipes.model.Recommendation
import com.dinnerrecipes.ui.ImportState
import com.dinnerrecipes.ui.MealFilter
import com.dinnerrecipes.ui.TodayPicks

@Composable
fun TodayScreen(
    recipes: List<Recipe>,
    recommendations: List<Recommendation>,
    importState: ImportState,
    todayPicks: TodayPicks,
    fridgePicks: TodayPicks,
    ingredientPicks: TodayPicks,
    currentFilter: MealFilter,
    onMealSelected: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onImportRecipe: (String) -> Unit,
    onClearImportState: () -> Unit,
    onPickRecipe: (String) -> Unit,
    onRejectPick: (String) -> Unit,
    onPickFridgeRecipe: (Recipe) -> Unit,
    onRetryFridge: () -> Unit,
    onSearchIngredients: (List<String>) -> Unit,
    onPickIngredientRecipe: (Recipe) -> Unit,
    onRetryIngredients: () -> Unit,
    onRejectFridge: (String) -> Unit,
    onRejectIngredient: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onFilterSelected: (MealFilter) -> Unit,
    onRetryPicks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showImportDialog by remember { mutableStateOf(false) }
    var showIngredientSearch by rememberSaveable { mutableStateOf(false) }

    val pickIds: Set<String> = when (todayPicks) {
        is TodayPicks.Loaded -> todayPicks.recipes.map { it.id }.toSet()
        else -> emptySet()
    }
    val otherRecipes = recipes.filter { it.id !in pickIds }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // ---- Header ----
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Today's Meals",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = "Pick one for tonight",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            TextButton(onClick = { showImportDialog = true }) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Import", color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { onRetryPicks() }) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh recipes",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = "Settings",
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        // ---- Filter pills: 2 rows x 4, evenly sized, no scroll ----
        item(key = "filter_rows") {
            val filters = MealFilter.entries.toList()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filters.take(4).forEach { filter ->
                        FilterChip(
                            selected = filter == currentFilter,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(filter.displayName, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    filters.drop(4).forEach { filter ->
                        FilterChip(
                            selected = filter == currentFilter,
                            onClick = { onFilterSelected(filter) },
                            label = { Text(filter.displayName, maxLines = 1) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(50),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                    FilterChip(
                        selected = showIngredientSearch,
                        onClick = { showIngredientSearch = !showIngredientSearch },
                        label = { Text("Add", maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }
        }

        if (showIngredientSearch) {
            item(key = "ingredient_search") {
                IngredientSearchCard(
                    picks = ingredientPicks,
                    onSearch = onSearchIngredients,
                    onPickRecipe = onPickIngredientRecipe,
                    onToggleFavorite = { onToggleFavorite(it) },
                    onReject = onRejectIngredient,
                    onRetry = onRetryIngredients,
                    onClose = { showIngredientSearch = false },
                )
            }
        }

        // ---- Today's picks header ----
        item(key = "picks_header") {
            SectionHeader("Today's 3 picks")
        }

        when (val picks = todayPicks) {
            TodayPicks.Loading -> {
                item(key = "picks_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Finding ${currentFilter.displayName.lowercase()} recipes…",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            is TodayPicks.Loaded -> {
                items(picks.recipes, key = { "pick-${it.id}" }) { recipe ->
                    TodayPickCard(
                        recipe = recipe,
                        isPicked = recipe.id == picks.selectedId,
                        onClick = { onMealSelected(recipe) },
                        onPick = { onPickRecipe(recipe.id) },
                        onReject = { onRejectPick(recipe.id) },
                    )
                }
            }

            is TodayPicks.Error -> {
                item(key = "picks_error") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Couldn't load today's picks",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = picks.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (picks.canRetry) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(onClick = onRetryPicks) {
                                    Text("Try again")
                                }
                            }
                        }
                    }
                }
            }
        }

        // ---- Fridge suggestions ----
        if (recommendations.isNotEmpty()) {
            item(key = "fridge_header") {
                SectionHeader("From your fridge")
            }
            items(recommendations, key = { "rec-${it.recipe.id}" }) { recommendation ->
                RecommendationCard(
                    recommendation = recommendation,
                    onClick = { onMealSelected(recommendation.recipe) },
                )
            }
        }

        // ---- Fresh-from-API fridge matches ----
        when (val fp = fridgePicks) {
            is TodayPicks.Loading -> {
                item(key = "fridge_api_loading") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Searching for meals from your fridge…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is TodayPicks.Loaded -> {
                if (fp.recipes.isNotEmpty()) {
                    item(key = "fridge_api_header") { SectionHeader("Fresh from your fridge") }
                    items(fp.recipes.distinctBy { it.id }, key = { "fridgeapi-${it.id}" }) { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            onClick = { onPickFridgeRecipe(recipe) },
                            onToggleFavorite = { onToggleFavorite(recipe) },
                            onDelete = { onRejectFridge(recipe.id) },
                        )
                    }
                }
            }
            is TodayPicks.Error -> {
                item(key = "fridge_api_error") {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Text(fp.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        if (fp.canRetry) {
                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(onClick = onRetryFridge) { Text("Retry") }
                        }
                    }
                }
            }
        }

        // ---- Explore (other recipes in DB that aren't picks) ----
        if (otherRecipes.isNotEmpty()) {
            item(key = "explore_header") {
                SectionHeader("Explore")
            }
            items(otherRecipes, key = { "other-${it.id}" }) { recipe ->
                RecipeCard(
                    recipe = recipe,
                    onClick = { onMealSelected(recipe) },
                    onToggleFavorite = { onToggleFavorite(recipe) },
                )
            }
        }
    }

    if (showImportDialog) {
        ImportRecipeDialog(
            importState = importState,
            onImport = onImportRecipe,
            onDismiss = {
                showImportDialog = false
                onClearImportState()
            },
        )
    }
}

@Composable
private fun IngredientSearchCard(
    picks: TodayPicks,
    onSearch: (List<String>) -> Unit,
    onPickRecipe: (Recipe) -> Unit,
    onToggleFavorite: (Recipe) -> Unit,
    onReject: (String) -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var text by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(listOf<String>()) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Cook with ingredients",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.Close else Icons.Filled.Add,
                        contentDescription = if (expanded) "Collapse" else "Add ingredients",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(onClick = onClose) { Text("Close") }
            }

            if (expanded) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("e.g. salmon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        IconButton(onClick = {
                            val v = text.trim()
                            if (v.isNotEmpty()) {
                                selected = (selected + v).distinct()
                                text = ""
                            }
                        }) {
                            Icon(Icons.Filled.Add, contentDescription = "Add")
                        }
                    },
                )
                if (selected.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selected, key = { it }) { item ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                ) {
                                    Text(item, style = MaterialTheme.typography.labelLarge)
                                    IconButton(onClick = { selected = selected - item }) {
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove $item",
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSearch(selected) },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                ) { Text("Find recipes") }
            }

            when (picks) {
                is TodayPicks.Loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Searching…", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is TodayPicks.Loaded -> {
                    if (picks.recipes.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Ideas for tonight",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.dp))
                        picks.recipes.distinctBy { it.id }.forEach { recipe ->
                            RecipeCard(
                                recipe = recipe,
                                onClick = { onPickRecipe(recipe) },
                                onToggleFavorite = { onToggleFavorite(recipe) },
                                onDelete = { onReject(recipe.id) },
                            )
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                is TodayPicks.Error -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        picks.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (picks.canRetry) {
                        TextButton(onClick = { if (selected.isNotEmpty()) onSearch(selected) else onRetry() }) { Text("Retry") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 12.dp, bottom = 2.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun TodayPickCard(
    recipe: Recipe,
    isPicked: Boolean,
    onClick: () -> Unit,
    onPick: () -> Unit,
    onReject: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isPicked)
                MaterialTheme.colorScheme.primaryContainer
            else
                MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPicked) 6.dp else 3.dp),
    ) {
        Column {
            if (!recipe.imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = recipe.imageUrl,
                    contentDescription = recipe.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Restaurant,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(64.dp),
                    )
                }
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (!recipe.description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = recipe.description,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetaPill("${recipe.totalTimeMinutes} min")
                    MetaPill(recipe.difficulty.displayName)
                    MetaPill("${recipe.servings} servings")
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (isPicked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Picked for today",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPick,
                            modifier = Modifier
                                .weight(1f)
                                .height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        ) { Text("Pick this for today", style = MaterialTheme.typography.labelLarge) }
                        OutlinedButton(
                            onClick = onReject,
                            modifier = Modifier.height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Remove",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}


        @Composable
private fun MetaPill(text: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RecommendationCard(
            recommendation: Recommendation,
            onClick: () -> Unit,
        ) {
            Card(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = recommendation.recipe.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Uses: " + recommendation.matchedIngredients.joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        @Composable
private fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
            Card(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!recipe.imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = recipe.imageUrl,
                            contentDescription = recipe.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restaurant,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = recipe.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!recipe.description.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = recipe.description,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "${recipe.totalTimeMinutes} min",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Text(
                                text = recipe.difficulty.displayName,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }

                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (recipe.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (recipe.isFavorite) "Remove from favorites" else "Add to favorites",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (onDelete != null) {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = "Remove",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }

        @Composable
        private fun ImportRecipeDialog(
            importState: ImportState,
            onImport: (String) -> Unit,
            onDismiss: () -> Unit,
        ) {
            var url by remember { mutableStateOf("") }
            val loading = importState is ImportState.Loading

            AlertDialog(
                onDismissRequest = { if (!loading) onDismiss() },
                title = { Text("Import Recipe URL") },
                text = {
                    Column {
                        OutlinedTextField(
                            value = url,
                            onValueChange = { url = it },
                            label = { Text("https://example.com/recipe") },
                            singleLine = true,
                            enabled = !loading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        when (importState) {
                            is ImportState.Loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Importing recipe…")
                            }

                            is ImportState.Success -> Text(
                                text = "Imported: ${importState.title}",
                                color = MaterialTheme.colorScheme.primary,
                            )

                            is ImportState.Error -> Text(
                                text = importState.message,
                                color = MaterialTheme.colorScheme.error,
                            )

                            ImportState.Idle -> Unit
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = { onImport(url) },
                        enabled = url.isNotBlank() && !loading,
                    ) {
                        Text("Import")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss, enabled = !loading) {
                        Text("Close")
                    }
                },
            )
        }