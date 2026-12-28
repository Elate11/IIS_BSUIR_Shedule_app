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

/**
 * Background AlarmManager receiver that keeps Live Activity notification (and home widget!)
 * updated even when the app is completely closed.
 */
class LiveClassUpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!LiveClassNotificationManager.isEnabled(context)) {
            LiveClassNotificationManager.cancelNotification(context)
            return
        }
        val todayLessons = LiveClassNotificationManager.loadTodayLessonsFromCache(context)
        LiveClassNotificationManager.updateLiveNotification(context, todayLessons)
        // Also refresh home widget so active class countdown stays fresh
        ScheduleWidgetProvider.updateAllWidgets(context)
    }
}

object LiveClassNotificationManager {
    private const val CHANNEL_ID = "live_class_status"
    private const val NOTIFICATION_ID = 10042
    private const val ALARM_REQ_CODE = 10042
    private const val PREFS_KEY_ENABLED = "live_class_notification_enabled"
    private const val PREFS_KEY_SHOW_PROGRESS = "live_class_show_progress"
    private const val PREFS_KEY_SHOW_BREAKS = "live_class_show_breaks"
    private const val PREFS_KEY_SHOW_NEXT = "live_class_show_next"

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
            cancelBackgroundTicks(context)
        } else {
            val today = loadTodayLessonsFromCache(context)
            updateLiveNotification(context, today)
        }
    }

    fun isShowProgress(context: Context): Boolean {
        return context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean(PREFS_KEY_SHOW_PROGRESS, true)
    }

    fun setShowProgress(context: Context, show: Boolean) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREFS_KEY_SHOW_PROGRESS, show)
            .apply()
    }

    fun isShowBreaks(context: Context): Boolean {
        return context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean(PREFS_KEY_SHOW_BREAKS, true)
    }

    fun setShowBreaks(context: Context, show: Boolean) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREFS_KEY_SHOW_BREAKS, show)
            .apply()
        if (!show && !isEnabled(context)) {
            cancelNotification(context)
        }
    }

    fun isShowNextLesson(context: Context): Boolean {
        return context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .getBoolean(PREFS_KEY_SHOW_NEXT, true)
    }

    fun setShowNextLesson(context: Context, show: Boolean) {
        context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREFS_KEY_SHOW_NEXT, show)
            .apply()
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Текущая пара (Live Activity)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Показывает статус текущей пары, время до звонка и следующий кабинет"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    fun loadTodayLessonsFromCache(context: Context): List<Lesson> {
        val appPrefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val groupPrefs = context.getSharedPreferences("group_prefs", Context.MODE_PRIVATE)
        val subgroup = groupPrefs.getInt("subgroup", 0)
        val targetGroup = appPrefs.getString("selectedGroup", null)
            ?.takeIf { it.isNotBlank() && it != "114001" }
            ?: appPrefs.getString("login_group", null)?.takeIf { it.isNotBlank() && it != "114001" }
            ?: "310101"

        val dm = DataManager(context)
        val allLessons = dm.getLessonsForTarget(targetGroup).ifEmpty { dm.getLessons() }
        val (todayDow, todayWeek) = getBsuirWeekForCalendarDay(7)
        val cal = Calendar.getInstance()
        val todayStr = "%02d.%02d.%04d".format(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )

        return allLessons.filter { l ->
            !l.isAnnouncement &&
                l.dayOfWeek == todayDow &&
                (l.weeks.isEmpty() || l.weeks.contains(todayWeek)) &&
                (subgroup == 0 || l.subgroup == 0 || l.subgroup == subgroup) &&
                isLessonActiveOnDate(l.dateLesson, l.startLessonDate, l.endLessonDate, todayStr)
        }
    }

    private fun scheduleAlarmAt(context: Context, triggerAtMillis: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQ_CODE,
            Intent(context, LiveClassUpdateReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val safeTime = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 30_000L)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTime, pi)
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, safeTime, pi)
            }
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, safeTime, pi)
        }
    }

    fun cancelBackgroundTicks(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            ALARM_REQ_CODE,
            Intent(context, LiveClassUpdateReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    fun scheduleNextBackgroundTick(context: Context) {
        if (!isEnabled(context)) {
            cancelBackgroundTicks(context)
            return
        }
        val today = loadTodayLessonsFromCache(context)
        updateLiveNotification(context, today)
    }

    fun updateLiveNotification(context: Context, todayLessons: List<Lesson>) {
        if (!isEnabled(context)) {
            cancelNotification(context)
            cancelBackgroundTicks(context)
            return
        }

        val now = Calendar.getInstance()
        val nowMs = now.timeInMillis
        val nowSec = (now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)) * 60 + now.get(Calendar.SECOND)

        if (todayLessons.isEmpty()) {
            cancelNotification(context)
            // Wake up tomorrow morning at 07:55 to check next day's classes
            val tomorrow = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 7)
                set(Calendar.MINUTE, 55)
                set(Calendar.SECOND, 0)
            }
            scheduleAlarmAt(context, tomorrow.timeInMillis)
            return
        }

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

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannel(context)

        val showProg = isShowProgress(context)
        val showBreaks = isShowBreaks(context)
        val showNext = isShowNextLesson(context)

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (active != null) {
            val totalDur = (active.endSec - active.startSec).coerceAtLeast(60)
            val elapsed = nowSec - active.startSec
            val progressPercent = ((elapsed.toFloat() / totalDur.toFloat()) * 100).toInt().coerceIn(0, 100)
            val minutesLeft = ((active.endSec - nowSec) / 60).coerceAtLeast(1)

            val title = "Идёт пара: ${active.lesson.title} (${active.lesson.lessonType.ifBlank { "Пара" }})"
            val nextDesc = if (showNext) {
                if (next != null) " | Далее: ${next.lesson.startTime} • ${next.lesson.title} (${next.lesson.auditory.ifBlank { "—" }})"
                else " | Последняя пара на сегодня"
            } else ""

            val audStr = if (active.lesson.auditory.isNotBlank()) " • Ауд. ${active.lesson.auditory}" else ""
            val contentText = "Осталось $minutesLeft мин$audStr$nextDesc"

            val notifBuilder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.bsuir_logo)
                .setContentTitle(title)
                .setContentText(contentText)
                .setStyle(NotificationCompat.BigTextStyle().bigText(if (showProg) "$contentText\nПрогресс пары: $progressPercent%" else contentText))
                .setContentIntent(contentIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)

            if (showProg) {
                notifBuilder.setProgress(100, progressPercent, false)
            }

            try {
                notificationManager.notify(NOTIFICATION_ID, notifBuilder.build())
            } catch (_: SecurityException) {
            }
            // Tick every 60 seconds in background while class is active
            scheduleAlarmAt(context, nowMs + 60_000L)
        } else if (next != null && showBreaks) {
            val minUntil = ((next.startSec - nowSec) / 60).coerceAtLeast(1)
            val isBreak = minUntil <= 30

            val title = if (isBreak) "Перемена • До пары $minUntil мин" else "Следующая пара через $minUntil мин"
            val audStr = if (next.lesson.auditory.isNotBlank()) " • Ауд. ${next.lesson.auditory}" else ""
            val contentText = "${next.lesson.startTime} • ${next.lesson.title} (${next.lesson.lessonType.ifBlank { "Пара" }})$audStr"

            val notif = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.bsuir_logo)
                .setContentTitle(title)
                .setContentText(contentText)
                .setContentIntent(contentIntent)
                .setOngoing(isBreak)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

            try {
                notificationManager.notify(NOTIFICATION_ID, notif)
            } catch (_: SecurityException) {
            }
            // Tick every 60s during break, or wake up 30 min before next class
            val nextTickMs = if (isBreak) nowMs + 60_000L else {
                val secsUntil30MinBefore = (next.startSec - 1800 - nowSec).coerceAtLeast(60)
                nowMs + secsUntil30MinBefore * 1000L
            }
            scheduleAlarmAt(context, nextTickMs)
        } else if (next != null) {
            cancelNotification(context)
            val secsUntilStart = (next.startSec - nowSec).coerceAtLeast(60)
            scheduleAlarmAt(context, nowMs + secsUntilStart * 1000L)
        } else {
            cancelNotification(context)
            val tomorrow = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 7)
                set(Calendar.MINUTE, 55)
                set(Calendar.SECOND, 0)
            }
            scheduleAlarmAt(context, tomorrow.timeInMillis)
        }
    }

    fun cancelNotification(context: Context) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.cancel(NOTIFICATION_ID)
    }
}
