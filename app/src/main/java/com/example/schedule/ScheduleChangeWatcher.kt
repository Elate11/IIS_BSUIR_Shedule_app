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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Re-arms all background alarms (Sport reminder, Live Activity, Schedule change watcher) after device reboot.
 */
class AppBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            SportReminderScheduler.scheduleDailyReminder(context)
            LiveClassNotificationManager.scheduleNextBackgroundTick(context)
            ScheduleChangeWatcher.schedulePeriodicCheck(context)
            ScheduleWidgetProvider.updateAllWidgets(context)
        }
    }
}

/**
 * Background receiver that periodically compares the user's current schedule against the last known snapshot
 * and notifies when an auditory, lesson time, subject, or announcement changes.
 */
class ScheduleChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ScheduleChangeWatcher.isEnabled(context)) return
        val pendingResult = goAsync()
        CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO).launch {
            try {
                kotlinx.coroutines.withTimeoutOrNull(8_500L) {
                    ScheduleChangeWatcher.checkNowAndNotify(context.applicationContext)
                }
            } catch (_: Throwable) {
            } finally {
                ScheduleChangeWatcher.schedulePeriodicCheck(context.applicationContext)
                pendingResult.finish()
            }
        }
    }
}

object ScheduleChangeWatcher {
    private const val CHANNEL_ID = "schedule_changes"
    private const val NOTIF_ID = 77088
    private const val REQ_CODE = 77088
    private const val PREFS_KEY_ENABLED = "schedule_change_alerts_enabled"
    private const val PREFS_KEY_SNAPSHOT = "schedule_change_last_snapshot"
    private const val CHECK_INTERVAL_MS = 2L * 60L * 60L * 1000L // every 2 hours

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
            schedulePeriodicCheck(context)
        } else {
            cancelChecks(context)
        }
    }

    fun schedulePeriodicCheck(context: Context) {
        if (!isEnabled(context)) return
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            Intent(context, ScheduleChangeReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val triggerAt = System.currentTimeMillis() + CHECK_INTERVAL_MS
        try {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        } catch (_: Throwable) {
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancelChecks(context: Context) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            Intent(context, ScheduleChangeReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        am.cancel(pi)
    }

    private fun buildFingerprintMap(resp: BsuirScheduleResponse): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        val sched = (if (!resp.schedules.isNullOrEmpty()) resp.schedules else resp.nextSchedules) ?: emptyMap()
        for ((day, lessons) in sched) {
            for (l in lessons) {
                val subj = (l.subject ?: l.note ?: l.subjectFullName ?: "Занятие").trim()
                val type = (l.lessonTypeAbbrev ?: if (l.announcement == true) "ИНФО" else "").trim()
                val time = "${l.startLessonTime.orEmpty()}-${l.endLessonTime.orEmpty()}"
                val aud = l.auditories?.joinToString(",")?.trim().orEmpty()
                val weeks = l.weekNumber?.sorted()?.joinToString(",").orEmpty()
                val subg = l.numSubgroup ?: 0
                val key = "$day|$time|$subj|$type|$subg|$weeks"
                val value = "ауд. ${aud.ifBlank { "—" }}|${l.note.orEmpty().trim()}"
                map[key] = value
            }
        }
        return map
    }

    private fun serializeMap(map: Map<String, String>): String =
        map.entries.joinToString("\n") { "${it.key}==>${it.value}" }

    private fun deserializeMap(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        raw.lineSequence().forEach { line ->
            val idx = line.indexOf("==>")
            if (idx > 0) {
                out[line.substring(0, idx)] = line.substring(idx + 3)
            }
        }
        return out
    }

    suspend fun checkNowAndNotify(context: Context) {
        if (!isEnabled(context)) return
        NetworkClient.init(context)
        BsuirApi.initCache(context)

        val appPrefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val targetGroup = appPrefs.getString("selectedGroup", null)
            ?.takeIf { it.isNotBlank() && it != "114001" }
            ?: appPrefs.getString("login_group", null)?.takeIf { it.isNotBlank() && it != "114001" }
            ?: return

        val oldCached = if (targetGroup.any { it.isLetter() }) {
            BsuirApi.getCachedEmployeeSchedule(targetGroup)
        } else {
            BsuirApi.getCachedGroupSchedule(targetGroup)
        }

        val fresh = if (targetGroup.any { it.isLetter() }) {
            BsuirApi.getEmployeeSchedule(targetGroup)
        } else {
            BsuirApi.getGroupSchedule(targetGroup)
        } ?: return

        val settings = context.getSharedPreferences("app_settings", Context.MODE_PRIVATE)
        val snapKey = "${PREFS_KEY_SNAPSHOT}_$targetGroup"
        val prevRaw = settings.getString(snapKey, null)
        val freshMap = buildFingerprintMap(fresh)
        val freshRaw = serializeMap(freshMap)

        val effectivePrevRaw = if (prevRaw == null) {
            val baseline = oldCached?.let { serializeMap(buildFingerprintMap(it)) } ?: freshRaw
            settings.edit().putString(snapKey, freshRaw).apply()
            if (baseline == freshRaw) return
            baseline
        } else {
            prevRaw
        }

        if (effectivePrevRaw == freshRaw) return
        val prevMap = deserializeMap(effectivePrevRaw)

        val changes = mutableListOf<String>()

        // Detect auditory/note edits
        for ((k, newVal) in freshMap) {
            val oldVal = prevMap[k]
            val parts = k.split("|")
            val day = parts.getOrNull(0).orEmpty()
            val time = parts.getOrNull(1).orEmpty()
            val subj = parts.getOrNull(2).orEmpty()
            if (oldVal == null) {
                changes.add("+ $day $time: $subj (${newVal.substringBefore("|")})")
            } else if (oldVal != newVal) {
                val oldAud = oldVal.substringBefore("|")
                val newAud = newVal.substringBefore("|")
                if (oldAud != newAud) {
                    changes.add("~ $day $time $subj: $oldAud → $newAud")
                } else {
                    changes.add("~ $day $time $subj: обновлено примечание")
                }
            }
        }
        for ((k, _) in prevMap) {
            if (!freshMap.containsKey(k)) {
                val parts = k.split("|")
                val day = parts.getOrNull(0).orEmpty()
                val time = parts.getOrNull(1).orEmpty()
                val subj = parts.getOrNull(2).orEmpty()
                changes.add("− $day $time: убрано $subj")
            }
        }

        settings.edit().putString(snapKey, freshRaw).apply()

        if (changes.isNotEmpty()) {
            sendChangeNotification(context, targetGroup, changes)
            ScheduleWidgetProvider.updateAllWidgets(context)
        }
    }

    private fun sendChangeNotification(context: Context, group: String, changes: List<String>) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Изменения в расписании",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления о переносе аудиторий, пар и новых объявлениях"
            }
            nm.createNotificationChannel(ch)
        }

        val openIntent = PendingIntent.getActivity(
            context,
            REQ_CODE,
            Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_SINGLE_TOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val preview = changes.first()
        val body = changes.take(5).joinToString("\n") +
            if (changes.size > 5) "\n…и ещё ${changes.size - 5}" else ""

        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.bsuir_logo)
            .setContentTitle("Расписание $group обновилось (${changes.size})")
            .setContentText(preview)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        try {
            nm.notify(NOTIF_ID, notif)
        } catch (_: SecurityException) {
        }
    }
}
