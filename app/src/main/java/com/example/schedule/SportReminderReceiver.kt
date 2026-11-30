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
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("sport_reminder_enabled", true)
        if (!isEnabled) return

        val dm = DataManager(context)
        val effectiveGroup = prefs.getString("effective_group", null) 
            ?: prefs.getString("login_group", "114001") ?: "114001"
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
            isLessonActiveOnDate(it.dateLesson, it.startLessonDate, it.endLessonDate, todayStr) &&
            (it.title.contains("физ", ignoreCase = true) ||
             it.lessonType.contains("физ", ignoreCase = true) ||
             it.subjectFullName.contains("физ", ignoreCase = true))
        }

        if (hasSportToday) {
            sendNotification(context)
        }

        // Перепланируем на следующее утро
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
                description = "Утреннее напоминание взять форму и сменку, если сегодня физкультура"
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
            .setContentTitle("Сегодня физкультура! 👟")
            .setContentText("Не забудь взять спортивную форму и сменную обувь")
            .setStyle(NotificationCompat.BigTextStyle().bigText("В твоём расписании на сегодня стоит занятие по физкультуре. Не забудь взять спортивную форму и сменку!"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        notificationManager.notify(77001, notification)
    }
}

object SportReminderScheduler {
    fun scheduleDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SportReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            77001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        // Планируем на 7:30 утра
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 30)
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
            // Если нет разрешения на точный будильник
            alarmManager.set(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pendingIntent)
        }
    }

    /**
     * Быстрая проверка при открытии приложения утром (если будильник был пропущен из-за спящего режима телефона)
     */
    fun checkAndNotifyIfMorning(context: Context, hasSportToday: Boolean) {
        val prefs = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("sport_reminder_enabled", true)
        if (!isEnabled || !hasSportToday) return

        val cal = Calendar.getInstance()
        val todayStr = "%02d.%02d.%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )

        val lastNotifiedDate = prefs.getString("last_sport_notif_date", null)
        if (lastNotifiedDate == todayStr) return // Уже присылали сегодня

        // Шлём один раз в день, когда открыли приложение или сработал таймер
        val channelId = "sport_uniform_reminder"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Напоминание о спортивной форме",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Утреннее напоминание взять форму и сменку, если сегодня физкультура"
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
            .setContentTitle("Сегодня физкультура! 👟")
            .setContentText("Не забудь взять спортивную форму и сменную обувь")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        notificationManager.notify(77001, notification)
        prefs.edit().putString("last_sport_notif_date", todayStr).apply()
    }
}
