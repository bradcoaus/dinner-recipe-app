// Root composable - bottom navigation + real nav destinations
package com.dinnerrecipes.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dinnerrecipes.model.recommendForFridge
import com.dinnerrecipes.ui.screens.FridgeInventoryScreen
import com.dinnerrecipes.ui.screens.MealHistoryScreen
import com.dinnerrecipes.ui.screens.RecipeDetailScreen
import com.dinnerrecipes.ui.screens.SavedScreen
import com.dinnerrecipes.ui.screens.SearchScreen
import com.dinnerrecipes.ui.screens.SettingsScreen
import com.dinnerrecipes.ui.screens.TodayScreen
import com.dinnerrecipes.ui.theme.RoundedTypography

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val TABS = listOf(
    Tab("today", "Today", Icons.Filled.Home),
    Tab("saved", "Saved", Icons.Filled.Favorite),
    Tab("fridge", "Fridge", Icons.Filled.ShoppingCart),
    Tab("search", "Search", Icons.Filled.Search),
)

@Composable
fun DinnerRecipesApp(navController: NavHostController = rememberNavController()) {
    val mainViewModel: MainViewModel = viewModel()
    val fridgeViewModel: FridgeInventoryViewModel = viewModel()
    val searchViewModel: SearchViewModel = viewModel()
    val settingsViewModel: SettingsViewModel = viewModel()

    val recipes by mainViewModel.recipes.collectAsState()
    val savedRecipes by mainViewModel.savedRecipes.collectAsState()
    val inventory by fridgeViewModel.inventory.collectAsState()
    val importState by mainViewModel.importState.collectAsState()
    val todayPicks by mainViewModel.todayPicks.collectAsState()
    val fridgePicks by mainViewModel.fridgePicks.collectAsState()
    val ingredientPicks by mainViewModel.ingredientPicks.collectAsState()
    val currentFilter by mainViewModel.currentFilter.collectAsState()
    val mealHistory by mainViewModel.mealHistory.collectAsState()
    val searchState by searchViewModel.state.collectAsState()
    val searchMode by searchViewModel.mode.collectAsState()
    val appSettings by settingsViewModel.settings.collectAsState()

    val recommendations = remember(recipes, inventory) {
        recommendForFridge(recipes, inventory)
    }

    val uniqueRecipes = remember(recipes) { recipes.distinctBy { it.id } }
    val uniqueSaved = remember(savedRecipes) { savedRecipes.distinctBy { it.id } }

    androidx.compose.runtime.LaunchedEffect(inventory) {
        mainViewModel.refreshFridgePicks(inventory.map { it.name })
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val onDetail = currentRoute?.startsWith("recipe/") == true

    Scaffold(
        bottomBar = {
            if (!onDetail) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    launchSingleTop = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("today") {
                MaterialTheme(typography = RoundedTypography) {
                    TodayScreen(
                    recipes = uniqueRecipes,
                    recommendations = recommendations,
                    importState = importState,
                    todayPicks = todayPicks,
                    fridgePicks = fridgePicks,
                    ingredientPicks = ingredientPicks,
                    currentFilter = currentFilter,
                    onMealSelected = { navController.navigate("recipe/${it.id}") },
                    onToggleFavorite = { mainViewModel.toggleFavorite(it) },
                    onImportRecipe = { mainViewModel.importRecipe(it) },
                    onClearImportState = { mainViewModel.clearImportState() },
                    onPickRecipe = { mainViewModel.selectTodaysPick(it) },
                    onRejectPick = { mainViewModel.rejectPick(it) },
                    onPickFridgeRecipe = { navController.navigate("recipe/${it.id}") },
                    onRetryFridge = { mainViewModel.refreshFridgePicks(inventory.map { it.name }) },
                    onSearchIngredients = { mainViewModel.searchByIngredients(it) },
                    onPickIngredientRecipe = { navController.navigate("recipe/${it.id}") },
                    onRetryIngredients = { mainViewModel.searchByIngredients(emptyList()) },
                    onRejectFridge = { mainViewModel.rejectFridgeRecipe(it) },
                    onRejectIngredient = { mainViewModel.rejectIngredientRecipe(it) },
                    onOpenSettings = { navController.navigate("settings") },
                    onFilterSelected = { mainViewModel.setFilter(it) },
                    onRetryPicks = { mainViewModel.retryTodaysPicks() },
                    )
                }
            }
            composable("history") {
                MealHistoryScreen(
                    history = mealHistory,
                    onEntryClick = { entry -> navController.navigate("recipe/${entry.recipeId}") },
                    onDeleteEntry = { mainViewModel.deleteHistoryEntry(it) },
                    onClearAll = { mainViewModel.clearMealHistory() },
                )
            }
            composable("saved") {
                SavedScreen(
                    recipes = uniqueSaved,
                    onRecipeClick = { navController.navigate("recipe/${it.id}") },
                    onDelete = { mainViewModel.deleteSavedRecipe(it.id) },
                )
            }
            composable("fridge") {
                FridgeInventoryScreen(
                    ingredients = inventory,
                    onAddIngredient = { name, quantity, unit ->
                        fridgeViewModel.addIngredient(name, quantity, unit)
                    },
                    onDeleteIngredient = { fridgeViewModel.removeIngredient(it) },
                    onSuggestMeals = {
                        mainViewModel.refreshFridgePicks(inventory.map { it.name })
                        navController.navigate("today")
                    },
                )
            }
            composable("search") {
                SearchScreen(
                    state = searchState,
                    mode = searchMode,
                    onModeChange = { searchViewModel.setMode(it) },
                    onSearch = { searchViewModel.search(it) },
                    onRetry = { searchViewModel.retry() },
                    onOpen = { url ->
                        mainViewModel.importRecipeForResult(url) { id ->
                            if (id != null) navController.navigate("recipe/$id")
                        }
                    },
                )
            }
            composable("settings") {
                SettingsScreen(
                    settings = appSettings,
                    onNotificationsChange = { settingsViewModel.setNotificationsEnabled(it) },
                    onKeepScreenOnChange = { settingsViewModel.setKeepScreenOn(it) },
                    onOpenHistory = { navController.navigate("history") },
                )
            }
            composable("recipe/{recipeId}") { entry ->
                val recipeId = entry.arguments?.getString("recipeId")
                val extra = buildList {
                    (fridgePicks as? TodayPicks.Loaded)?.recipes?.let { addAll(it) }
                    (ingredientPicks as? TodayPicks.Loaded)?.recipes?.let { addAll(it) }
                }
                val recipe = (recipes + savedRecipes + extra).firstOrNull { it.id == recipeId }
                if (recipe != null) {
                    RecipeDetailScreen(
                        recipe = recipe,
                        onBack = { navController.popBackStack() },
                        onToggleFavorite = { mainViewModel.toggleFavorite(recipe) },
                        keepScreenOn = appSettings.keepScreenOn,
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "Recipe no longer available.",
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}