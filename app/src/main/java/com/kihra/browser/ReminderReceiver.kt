package com.kihra.browser

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Shows Kuu's reminder as a notification when the alarm goes off. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val text = i.getStringExtra("text") ?: "your reminder"
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("kuu_reminders", "Kuu reminders", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE
        )
        nm.notify(
            (System.currentTimeMillis() % 100000).toInt() + 100,
            Notification.Builder(ctx, "kuu_reminders").setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Kuu \u2661").setContentText(text).setContentIntent(open).setAutoCancel(true).build()
        )
    }
}
