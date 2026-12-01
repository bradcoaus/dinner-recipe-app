// Root composable - bottom navigation between Today and Fridge screens
package com.dinnerrecipes.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dinnerrecipes.model.recommendForFridge
import com.dinnerrecipes.ui.screens.FridgeInventoryScreen
import com.dinnerrecipes.ui.screens.RecipeDetailScreen
import com.dinnerrecipes.ui.screens.TodayScreen

@Composable
fun DinnerRecipesApp(navController: NavHostController) {
    val mainViewModel: MainViewModel = viewModel()
    val fridgeViewModel: FridgeInventoryViewModel = viewModel()

    val recipes by mainViewModel.recipes.collectAsState()
    val inventory by fridgeViewModel.inventory.collectAsState()
    val selectedRecipe by mainViewModel.selectedRecipe.collectAsState()
    val importState by mainViewModel.importState.collectAsState()

    val recommendations = remember(recipes, inventory) {
        recommendForFridge(recipes, inventory)
    }

    val detail = selectedRecipe?.let { selected ->
        recipes.firstOrNull { it.id == selected.id } ?: selected
    }
    if (detail != null) {
        RecipeDetailScreen(
            recipe = detail,
            onBack = { navController.popBackStack() },
            onToggleFavorite = { mainViewModel.toggleFavorite(detail) },
        )
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text("Today") },
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Filled.ShoppingCart, contentDescription = null) },
                    label = { Text("Fridge") },
                )
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "today",
            modifier = Modifier.padding(innerPadding),
        ) {
            composable("today") {
                TodayScreen(
                    recipes = recipes,
                    recommendations = recommendations,
                    importState = importState,
                    onMealSelected = { mainViewModel.selectRecipe(it) },
                    onToggleFavorite = { mainViewModel.toggleFavorite(it) },
                    onImportRecipe = { mainViewModel.importRecipe(it) },
                    onClearImportState = { mainViewModel.clearImportState() },
                )
            }
            composable("fridge") {
                FridgeInventoryScreen(
                    ingredients = inventory,
                    onAddIngredient = { name, quantity, unit ->
                        fridgeViewModel.addIngredient(name, quantity, unit)
                    },
                    onDeleteIngredient = { fridgeViewModel.removeIngredient(it) },
                )
            }
        }
    }
}
