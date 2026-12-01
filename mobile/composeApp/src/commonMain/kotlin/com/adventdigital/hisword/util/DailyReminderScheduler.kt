package com.adventdigital.hisword.util

/**
 * Local daily devotional & reading-plan reminder scheduler (AB.9):
 * - Android: WorkManager periodic worker + Android notification channel
 * - iOS: UNUserNotificationCenter daily calendar trigger
 */
expect class DailyReminderScheduler {
    fun scheduleDailyReminder(hour: Int, minute: Int, title: String, body: String)
    fun cancelDailyReminder()
    fun isReminderEnabled(): Boolean
}
