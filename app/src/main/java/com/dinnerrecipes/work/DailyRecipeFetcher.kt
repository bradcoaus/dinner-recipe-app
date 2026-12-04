package com.dinnerrecipes.work

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.dinnerrecipes.App
import com.dinnerrecipes.MainActivity
import com.dinnerrecipes.data.MealDbApi
import com.dinnerrecipes.data.RecipeRepository
import com.dinnerrecipes.data.SpoonacularApi
import com.dinnerrecipes.database.DailyPickEntity
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.database.RecipeIngredientEntity
import com.dinnerrecipes.database.toEntity
import java.time.LocalDate

class DailyRecipeFetcherWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val dao = RecipeDatabase.get(applicationContext).recipeDao()
        val notificationsEnabled =
            dao.getSetting("notifications_enabled")?.toBooleanStrictOrNull() ?: true

        // Fetch fresh picks for today (so the Today tab is ready on open).
        runCatching {
            val today = LocalDate.now().toString()
            dao.deleteAllPicks()

            val results = runCatching { SpoonacularApi.searchRecipes("dinner", 5) }
                .getOrDefault(emptyList())
            val fromSpoonacular = results.take(3).mapNotNull { id ->
                SpoonacularApi.getRecipeDetails(id.id)?.let { RecipeRepository.mapToRecipe(it) }
            }

            val recipes = if (fromSpoonacular.isNotEmpty()) {
                fromSpoonacular
            } else {
                (1..3).mapNotNull { MealDbApi.random() }.map { RecipeRepository.mapMealDb(it) }
            }

            val ids = recipes.map { recipe ->
                dao.upsert(recipe.toEntity(status = "PICK"))
                dao.deleteIngredientsFor(recipe.id)
                dao.upsertIngredients(
                    recipe.ingredients.map { ing ->
                        RecipeIngredientEntity(
                            recipeId = recipe.id,
                            ingredientName = ing.name,
                            quantity = ing.amount?.toDoubleOrNull() ?: 0.0,
                            unit = ing.unit,
                            amountText = ing.amount,
                        )
                    }
                )
                recipe.id
            }
            if (ids.isNotEmpty()) {
                dao.upsertPick(
                    DailyPickEntity(
                        date = today,
                        recipeIds = ids.joinToString(","),
                        selectedRecipeId = null,
                        createdAt = System.currentTimeMillis(),
                        filter = "ALL",
                    )
                )
            }
        }

        if (notificationsEnabled) {
            showNotification()
        }
        return Result.success()
    }

    private fun showNotification() {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                App.CHANNEL_ID,
                "Daily Recipe Notifications",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Get fresh recipe suggestions every morning"
                setShowBadge(false)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, App.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Dinner Recipes")
            .setContentText("Your daily recipes are ready — tap to see today's picks.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Fresh recipe suggestions for dinner tonight are ready in the app."))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(System.currentTimeMillis().toInt(), notification)
    }
}