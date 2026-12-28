package com.example.schedule

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class NoteReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val subject = intent.getStringExtra("SUBJECT") ?: "Событие"
        val text = intent.getStringExtra("TEXT") ?: "Напоминание о событии"
        val isEvent = intent.getBooleanExtra("IS_EVENT", true)

        val channelId = "note_reminders"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val channel = NotificationChannel(
            channelId,
            "Напоминания о событиях и заметках",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Уведомления и напоминания о запланированных событиях"
        }
        notificationManager.createNotificationChannel(channel)

        val openIntent = PendingIntent.getActivity(
            context,
            (subject.hashCode() and 0x7FFF),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isEvent) "Событие: $subject" else "Заметка: $subject"

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.bsuir_logo)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openIntent)
            .build()

        try {
            notificationManager.notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
        } catch (_: SecurityException) {
        }
    }
}
