package com.dinnerrecipes.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dinnerrecipes.App
import com.dinnerrecipes.database.AppSettingsEntity
import com.dinnerrecipes.database.RecipeDatabase
import com.dinnerrecipes.work.DailyRecipeFetcherWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

data class AppSettings(
    val notificationsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
)

class SettingsViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = RecipeDatabase.get(app).recipeDao()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    init {
        viewModelScope.launch {
            val notifications = dao.getSetting("notifications_enabled")?.toBooleanStrictOrNull() ?: true
            val keepScreen = dao.getSetting("keep_screen_on")?.toBooleanStrictOrNull() ?: false
            _settings.value = AppSettings(notifications, keepScreen)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            dao.putSetting(AppSettingsEntity("notifications_enabled", enabled.toString()))
            _settings.value = _settings.value.copy(notificationsEnabled = enabled)
            val wm = WorkManager.getInstance(getApplication())
            if (enabled) {
                val request = PeriodicWorkRequestBuilder<DailyRecipeFetcherWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(App.initialDelayToMorning(), TimeUnit.MILLISECONDS)
                    .build()
                wm.enqueueUniquePeriodicWork(
                    App.WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    request,
                )
            } else {
                wm.cancelUniqueWork(App.WORK_NAME)
            }
        }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch {
            dao.putSetting(AppSettingsEntity("keep_screen_on", enabled.toString()))
            _settings.value = _settings.value.copy(keepScreenOn = enabled)
        }
    }
}