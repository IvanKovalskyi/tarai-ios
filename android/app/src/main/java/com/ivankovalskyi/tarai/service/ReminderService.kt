package com.ivankovalskyi.tarai.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ivankovalskyi.tarai.R
import com.ivankovalskyi.tarai.app.container
import java.time.LocalTime
import java.time.ZonedDateTime

/** The optional morning reminder for the card of the day. A local notification, no server needed. */
object ReminderService {
    private const val CHANNEL = "card-of-the-day"
    private const val NOTIFICATION_ID = 1
    private val time: LocalTime = LocalTime.of(9, 0)

    /** Whether the system lets the app show notifications at all. */
    fun canNotify(context: Context): Boolean {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Schedules the next 9:00. One alarm at a time: each one schedules the following day, which
     * keeps the local time right across daylight saving changes. The system may deliver it up to an
     * hour late to save battery; an exact alarm would need a special permission.
     */
    fun schedule(context: Context) {
        alarms(context).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, next(ZonedDateTime.now()).toInstant().toEpochMilli(), alarmIntent(context),
        )
    }

    fun cancel(context: Context) = alarms(context).cancel(alarmIntent(context))

    internal fun next(now: ZonedDateTime): ZonedDateTime {
        val today = now.with(time)
        return if (today.isAfter(now)) today else now.plusDays(1).with(time)
    }

    @Suppress("MissingPermission") // checked by canNotify
    fun show(context: Context) {
        if (!canNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(
            context, 0, context.packageManager.getLaunchIntentForPackage(context.packageName), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.reminder_title))
                .setContentText(context.getString(R.string.reminder_text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }

    private fun alarms(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun alarmIntent(context: Context) = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

/** Shows the reminder when the alarm fires, and schedules the next one (also after a reboot or a clock change). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!context.container.appState.dailyReminderEnabled) return
        // Our own alarm has no action; everything else is a system event.
        if (intent.action == null) ReminderService.show(context)
        ReminderService.schedule(context)
    }
}
