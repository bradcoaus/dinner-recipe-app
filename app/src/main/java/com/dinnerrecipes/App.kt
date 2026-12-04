// Application class - notification setup and background work scheduling
package com.dinnerrecipes

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.dinnerrecipes.work.DailyRecipeFetcherWorker
import java.util.concurrent.TimeUnit

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        scheduleDailyWork()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Daily Recipe Notifications",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Get fresh recipe suggestions every morning"
            setShowBadge(false)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun scheduleDailyWork() {
        val request = PeriodicWorkRequestBuilder<DailyRecipeFetcherWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(initialDelayToMorning(), TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        const val CHANNEL_ID = "daily_recipes"
        const val WORK_NAME = "daily_recipe_fetch"

        // Milliseconds until the next 08:00 local time.
        fun initialDelayToMorning(): Long {
            val now = java.util.Calendar.getInstance()
            val next = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 8)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            if (next.before(now)) next.add(java.util.Calendar.DAY_OF_MONTH, 1)
            return next.timeInMillis - now.timeInMillis
        }
    }
}
