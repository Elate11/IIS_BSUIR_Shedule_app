package com.example.schedule

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

object LiveClassNotificationManager {
    private const val CHANNEL_ID = "live_class_status"
    private const val NOTIFICATION_ID = 10042
    private const val PREFS_KEY_ENABLED = "live_class_notification_enabled"

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean(PREFS_KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREFS_KEY_ENABLED, enabled)
            .apply()

        if (!enabled) {
            cancelNotification(context)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Текущая пара (Live Activity)",
                NotificationManager.IMPORTANCE_LOW // Не звенит каждую минуту при обновлении прогресса
            ).apply {
                description = "Показывает статус текущей пары, время до звонка и следующий кабинет"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun updateLiveNotification(context: Context, todayLessons: List<Lesson>) {
        if (!isEnabled(context)) {
            cancelNotification(context)
            return
        }

        if (todayLessons.isEmpty()) {
            cancelNotification(context)
            return
        }

        val now = Calendar.getInstance()
        val nowSec = (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) * 60 + now.get(Calendar.SECOND)

        data class LessonTime(val lesson: Lesson, val startSec: Int, val endSec: Int)

        val parsed = todayLessons.mapNotNull { l ->
            try {
                val s = l.startTime.split(":").map { it.trim().toInt() }
                val e = l.endTime.split(":").map { it.trim().toInt() }
                LessonTime(l, (s[0] * 60 + s[1]) * 60, (e[0] * 60 + e[1]) * 60)
            } catch (_: Exception) {
                null
            }
        }.sortedBy { it.startSec }

        val active = parsed.firstOrNull { nowSec in it.startSec until it.endSec }
        val next = parsed.firstOrNull { it.startSec > nowSec }

        val hasSportToday = todayLessons.any {
            it.title.contains("физ", ignoreCase = true) ||
            it.lessonType.contains("физ", ignoreCase = true) ||
            it.subjectFullName.contains("физ", ignoreCase = true)
        }
        val sportSuffix = if (hasSportToday) " • Возьми форму! 👟" else ""

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context)

        // Нажатие открывает приложение
        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        )

        if (active != null) {
            val totalDur = (active.endSec - active.startSec).coerceAtLeast(60)
            val elapsed = nowSec - active.startSec
            val progressPercent = ((elapsed.toFloat() / totalDur.toFloat()) * 100).toInt().coerceIn(0, 100)
            val minutesLeft = ((active.endSec - nowSec) / 60).coerceAtLeast(1)

            val title = "Идёт пара: ${active.lesson.title} (${active.lesson.lessonType.ifBlank { "Пара" }})"
            val nextDesc = if (next != null) {
                "Далее: ${next.lesson.startTime} • ${next.lesson.title} (${next.lesson.auditory.ifBlank { "—" }})"
            } else {
                "Последняя пара на сегодня 🎉"
            }
            val audStr = if (active.lesson.auditory.isNotBlank()) " • Ауд. ${active.lesson.auditory}" else ""
            val contentText = "Осталось $minutesLeft мин$audStr$sportSuffix | $nextDesc"

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.bsuir_logo)
                .setContentTitle(title)
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText("$contentText\nПрогресс: $progressPercent%"))
                .setProgress(100, progressPercent, false)
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

            notificationManager.notify(NOTIFICATION_ID, notif)
        } else if (next != null) {
            val minUntil = ((next.startSec - nowSec) / 60).coerceAtLeast(1)
            val isBreak = minUntil <= 30

            val title = if (isBreak) "Перемена • До пары $minUntil мин ⏳" else "Следующая пара через $minUntil мин"
            val audStr = if (next.lesson.auditory.isNotBlank()) " • Ауд. ${next.lesson.auditory}" else ""
            val contentText = "${next.lesson.startTime} • ${next.lesson.title} (${next.lesson.lessonType.ifBlank { "Пара" }})$audStr"

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.bsuir_logo)
                .setContentTitle(title)
                .setContentText(contentText)
                .setContentIntent(contentIntent)
                .setOngoing(isBreak) // во время перемены фиксируем в шторке
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

            notificationManager.notify(NOTIFICATION_ID, notif)
        } else {
            // Пар больше нет или все закончились
            cancelNotification(context)
        }
    }

    fun cancelNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
