// Main activity - hosts the Compose UI
package com.dinnerrecipes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.dinnerrecipes.ui.DinnerRecipesApp
import com.dinnerrecipes.ui.theme.DinnerRecipesTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DinnerRecipesTheme {
                val navController = rememberNavController()
                DinnerRecipesApp(navController)
            }
        }
    }
}
