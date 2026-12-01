package com.adventdigital.hisword.util

import platform.Foundation.NSDateComponents
import platform.Foundation.NSUserDefaults
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNCalendarNotificationTrigger
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNUserNotificationCenter

private const val REMINDER_ID = "com.adventdigital.hisword.daily.reminder"

actual class DailyReminderScheduler {

    actual fun scheduleDailyReminder(hour: Int, minute: Int, title: String, body: String) {
        val center = UNUserNotificationCenter.currentNotificationCenter()
        center.requestAuthorizationWithOptions(UNAuthorizationOptionAlert or UNAuthorizationOptionSound) { granted, _ ->
            if (!granted) return@requestAuthorizationWithOptions
            val content = UNMutableNotificationContent().apply {
                setTitle(title)
                setBody(body)
            }
            val dateComponents = NSDateComponents().apply {
                setHour(hour.coerceIn(0, 23).toLong())
                setMinute(minute.coerceIn(0, 59).toLong())
            }
            val trigger = UNCalendarNotificationTrigger.triggerWithDateMatchingComponents(dateComponents, repeats = true)
            val request = UNNotificationRequest.requestWithIdentifier(REMINDER_ID, content, trigger)
            center.addNotificationRequest(request, withCompletionHandler = null)
        }
        NSUserDefaults.standardUserDefaults.setBool(true, forKey = "hisword_daily_reminder_enabled")
    }

    actual fun cancelDailyReminder() {
        UNUserNotificationCenter.currentNotificationCenter()
            .removePendingNotificationRequestsWithIdentifiers(listOf(REMINDER_ID))
        NSUserDefaults.standardUserDefaults.setBool(false, forKey = "hisword_daily_reminder_enabled")
    }

    actual fun isReminderEnabled(): Boolean {
        return NSUserDefaults.standardUserDefaults.boolForKey("hisword_daily_reminder_enabled")
    }
}
