package com.dropbuddy

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** One alarm at a time: the next slot in the plan. When it fires and a glass is due, we buzz. */
object Reminders {
    const val NOTIF_ID = 1
    private const val CHANNEL = "drink"
    const val ACTION_ALARM = "com.dropbuddy.ALARM"
    const val ACTION_DRINK = "com.dropbuddy.DRINK"

    private fun pending(c: Context, action: String, code: Int) = PendingIntent.getBroadcast(
        c, code, Intent(c, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = pending(c, ACTION_ALARM, 0)
        am.cancel(pi)
        if (!Water.profile(c).remind) return
        val t = Water.nextReminderMillis(c)
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
    }

    fun notifyDrink(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL, "Пора пить воду", NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 120, 120, 120)
                }
            )
        }
        val d = Water.today(c)
        val glass = Water.profile(c).glass
        val open = PendingIntent.getActivity(
            c, 2, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_drop)
            .setContentTitle("Пора выпить воды 💧")
            .setContentText("Стакан $glass мл · выпито ${d.drunk} из ${d.glasses}")
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(Notification.Action.Builder(null, "Выпил ✓", pending(c, ACTION_DRINK, 1)).build())
            .build()
        nm.notify(NOTIF_ID, n)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        when (intent.action) {
            Reminders.ACTION_ALARM -> {
                val d = Water.today(c)
                if (d.due) Reminders.notifyDrink(c)
            }
            Reminders.ACTION_DRINK -> {
                Water.add(c, 1)
                c.getSystemService(android.app.NotificationManager::class.java).cancel(Reminders.NOTIF_ID)
            }
        }
        // Boot, time change, or after an alarm: plan the next one.
        Reminders.schedule(c)
    }
}
