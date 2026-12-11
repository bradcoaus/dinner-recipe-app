// Room database for storing recipes, favorites, and fridge inventory
package com.dinnerrecipes.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String?,
    val imageUrl: String?,
    val prepTimeMinutes: Int,
    val cookTimeMinutes: Int,
    val servings: Int,
    val difficulty: String,
    val mealType: String,
    val instructions: String,
    val sourceUrl: String?,
    val isFavorite: Boolean,
    val timesSelected: Int,
    val lastSelectedDate: Long?,
    val status: String = "PICK",
)

@Entity(tableName = "recipe_ingredients")
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recipeId: String,
    val ingredientName: String,
    val quantity: Double,
    val unit: String?,
    val amountText: String? = null,
)

@Entity(tableName = "fridge_inventory")
data class FridgeInventoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val quantity: Double,
    val unit: String?
)

@Entity(tableName = "daily_picks")
data class DailyPickEntity(
    @PrimaryKey val date: String,
    val recipeIds: String,
    val selectedRecipeId: String?,
    val createdAt: Long,
    val filter: String = "all",
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val key: String,
    val value: String,
)

@Entity(tableName = "preference_weights")
data class PreferenceWeightEntity(
    @PrimaryKey val word: String,
    val score: Int,
)

// NEW: persistent history of approved/rejected meals
@Entity(tableName = "meal_history")
data class MealHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val recipeId: String,
    val recipeTitle: String,
    val recipeImageUrl: String?,
    val action: String,            // "approved" | "rejected"
    val timestamp: Long,
    val note: String? = null,
)

@Database(
    entities = [
        RecipeEntity::class,
        RecipeIngredientEntity::class,
        FridgeInventoryEntity::class,
        DailyPickEntity::class,
        AppSettingsEntity::class,
        PreferenceWeightEntity::class,
        MealHistoryEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class RecipeDatabase : RoomDatabase() {

    abstract fun recipeDao(): RecipeDao
    abstract fun fridgeInventoryDao(): FridgeInventoryDao

    companion object {
        @Volatile
        private var INSTANCE: RecipeDatabase? = null

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE recipe_ingredients ADD COLUMN amountText TEXT"
                )
            }
        }

        fun get(context: Context): RecipeDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RecipeDatabase::class.java,
                    "dinner_recipes.db",
                )
                    .addMigrations(MIGRATION_6_7)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

@Dao
interface RecipeDao {

    // --- Recipes ---

    @Query("SELECT * FROM recipes")
    fun observeAll(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE status = 'PICK'")
    fun observePicks(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipes WHERE status = 'APPROVED' OR status = 'IMPORTED' OR isFavorite = 1 ORDER BY lastSelectedDate DESC, title ASC")
    fun observeSaved(): Flow<List<RecipeEntity>>

    @Query("SELECT * FROM recipe_ingredients")
    fun observeAllIngredients(): Flow<List<RecipeIngredientEntity>>

    @Query("SELECT COUNT(*) FROM recipes")
    suspend fun count(): Int

    @Query("SELECT * FROM recipes WHERE id = :id")
    suspend fun getById(id: String): RecipeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(recipe: RecipeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(recipes: List<RecipeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertIngredients(ingredients: List<RecipeIngredientEntity>)

    @Query("UPDATE recipes SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun setFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE recipes SET status = :status WHERE id = :id")
    suspend fun setStatus(id: String, status: String)

    @Query("UPDATE recipes SET timesSelected = timesSelected + 1, lastSelectedDate = :timestamp, status = 'APPROVED' WHERE id = :id")
    suspend fun markApproved(id: String, timestamp: Long)

    @Query("DELETE FROM recipes WHERE status = 'PICK'")
    suspend fun deleteAllPicks()

    @Query("DELETE FROM recipes WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recipes")
    suspend fun clearAllRecipes()

    @Query("DELETE FROM recipe_ingredients")
    suspend fun clearAllIngredients()

    @Query("DELETE FROM recipe_ingredients WHERE recipeId = :recipeId")
    suspend fun deleteIngredientsFor(recipeId: String)

    // --- Daily picks ---

    @Query("SELECT * FROM daily_picks WHERE date = :date")
    fun observeForDate(date: String): Flow<DailyPickEntity?>

    @Query("SELECT * FROM daily_picks WHERE date = :date")
    suspend fun getForDate(date: String): DailyPickEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPick(pick: DailyPickEntity)

    @Query("UPDATE daily_picks SET selectedRecipeId = :recipeId WHERE date = :date")
    suspend fun setSelectedPick(date: String, recipeId: String?)

    @Query("DELETE FROM daily_picks WHERE date = :date")
    suspend fun deletePickForDate(date: String)

    // --- App settings ---

    @Query("SELECT value FROM app_settings WHERE key = :key")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putSetting(settings: AppSettingsEntity)

    // --- Preference weights ---

    @Query("SELECT score FROM preference_weights WHERE word = :word")
    suspend fun getWeight(word: String): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putWeight(weights: PreferenceWeightEntity)

    @Query("SELECT * FROM preference_weights ORDER BY score DESC LIMIT :limit")
    fun observeTopWeights(limit: Int = 30): Flow<List<PreferenceWeightEntity>>

    @Query("SELECT * FROM preference_weights")
    suspend fun getAllWeights(): List<PreferenceWeightEntity>

    @Query("DELETE FROM preference_weights")
    suspend fun clearWeights()

    // --- Meal history (NEW) ---

    @Insert
    suspend fun insertHistory(history: MealHistoryEntity)

    @Query("SELECT * FROM meal_history ORDER BY timestamp DESC")
    fun observeHistory(): Flow<List<MealHistoryEntity>>

    @Query("SELECT DISTINCT recipeId FROM meal_history WHERE action = 'rejected'")
    suspend fun getRejectedRecipeIds(): List<String>

    @Query("DELETE FROM meal_history WHERE id = :id")
    suspend fun deleteHistoryEntry(id: Long)

    @Query("DELETE FROM meal_history")
    suspend fun clearHistory()
}

@Dao
interface FridgeInventoryDao {

    @Query("SELECT * FROM fridge_inventory")
    fun observeAll(): Flow<List<FridgeInventoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FridgeInventoryEntity)

    @Query("DELETE FROM fridge_inventory WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM fridge_inventory")
    suspend fun clear()
}