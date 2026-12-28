package com.example.schedule

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

class SportReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settingsPrefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val isEnabled = settingsPrefs.getBoolean("sport_reminder_enabled", true)
        if (!isEnabled) return

        val appPrefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val groupPrefs = context.getSharedPreferences("group_prefs", Context.MODE_PRIVATE)
        val subgroup = groupPrefs.getInt("subgroup", 0)
        val effectiveGroup = appPrefs.getString("selectedGroup", null)
            ?.takeIf { it.isNotBlank() && it != "114001" }
            ?: appPrefs.getString("login_group", null)?.takeIf { it.isNotBlank() && it != "114001" }
            ?: "310101"

        val dm = DataManager(context)
        val lessons = dm.getLessonsForTarget(effectiveGroup).ifEmpty { dm.getLessons() }

        val todayInfo = getBsuirWeekForCalendarDay(7) // 7 = сегодня
        val todayDow = todayInfo.first
        val todayWeek = todayInfo.second
        val cal = Calendar.getInstance()
        val todayStr = "%02d.%02d.%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )

        val hasSportToday = lessons.any {
            it.dayOfWeek == todayDow &&
            (it.weeks.isEmpty() || it.weeks.contains(todayWeek)) &&
            (subgroup == 0 || it.subgroup == 0 || it.subgroup == subgroup) &&
            isLessonActiveOnDate(it.dateLesson, it.startLessonDate, it.endLessonDate, todayStr) &&
            (it.title.contains("физ", ignoreCase = true) ||
             it.lessonType.contains("физ", ignoreCase = true) ||
             it.subjectFullName.contains("физ", ignoreCase = true))
        }

        if (hasSportToday) {
            sendNotification(context)
        }

        // Перепланируем на следующий день на выбранное время
        SportReminderScheduler.scheduleDailyReminder(context)
    }

    private fun sendNotification(context: Context) {
        val channelId = "sport_uniform_reminder"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Напоминание о спортивной форме",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Напоминание взять форму и сменку, если сегодня физкультура"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.bsuir_logo)
            .setContentTitle("Сегодня физкультура")
            .setContentText("Не забудь взять спортивную форму и сменную обувь")
            .setStyle(NotificationCompat.BigTextStyle().bigText("В расписании на сегодня стоит занятие по физкультуре. Не забудь взять спортивную форму и сменную обувь."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            notificationManager.notify(77001, notification)
        } catch (_: SecurityException) {
        }
    }
}

object SportReminderScheduler {
    const val PREFS_KEY_ENABLED = "sport_reminder_enabled"
    const val PREFS_KEY_HOUR = "sport_reminder_hour"
    const val PREFS_KEY_MINUTE = "sport_reminder_minute"

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean(PREFS_KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREFS_KEY_ENABLED, enabled)
            .apply()
        if (enabled) {
            scheduleDailyReminder(context)
        } else {
            cancelReminder(context)
        }
    }

    fun getReminderTime(context: Context): Pair<Int, Int> {
        val sp = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val h = sp.getInt(PREFS_KEY_HOUR, 7)
        val m = sp.getInt(PREFS_KEY_MINUTE, 30)
        return h to m
    }

    fun setReminderTime(context: Context, hour: Int, minute: Int) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putInt(PREFS_KEY_HOUR, hour)
            .putInt(PREFS_KEY_MINUTE, minute)
            .apply()
        scheduleDailyReminder(context)
    }

    fun scheduleDailyReminder(context: Context) {
        if (!isEnabled(context)) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SportReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            77001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val (h, m) = getReminderTime(context)

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h)
            set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
        }
    }

    fun cancelReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SportReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            77001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        alarmManager.cancel(pendingIntent)
    }

    fun checkAndNotifyIfMorning(context: Context, hasSportToday: Boolean) {
        if (!isEnabled(context) || !hasSportToday) return

        val (targetH, targetM) = getReminderTime(context)
        val cal = Calendar.getInstance()
        val currentH = cal.get(Calendar.HOUR_OF_DAY)
        val currentM = cal.get(Calendar.MINUTE)

        // Шлём только если уже наступило выбранное время напоминания
        if (currentH < targetH || (currentH == targetH && currentM < targetM)) return

        val todayStr = "%02d.%02d.%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )

        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val lastNotifiedDate = prefs.getString("last_sport_notif_date", null)
        if (lastNotifiedDate == todayStr) return // Уже присылали сегодня

        val channelId = "sport_uniform_reminder"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Напоминание о спортивной форме",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Напоминание взять форму и сменку, если сегодня физкультура"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.bsuir_logo)
            .setContentTitle("Сегодня физкультура")
            .setContentText("Не забудь взять спортивную форму и сменную обувь")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        try {
            notificationManager.notify(77001, notification)
        } catch (_: SecurityException) {
        }
        prefs.edit().putString("last_sport_notif_date", todayStr).apply()
    }
}
