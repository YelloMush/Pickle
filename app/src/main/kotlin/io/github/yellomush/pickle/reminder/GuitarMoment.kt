package io.github.yellomush.pickle.reminder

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
import io.github.yellomush.pickle.MainActivity
import io.github.yellomush.pickle.R
import io.github.yellomush.pickle.TunerApp
import io.github.yellomush.pickle.coach.Momentum
import io.github.yellomush.pickle.coach.ReminderWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The daily "guitar moment", BeReal-style: one reminder a day at a different random minute inside
 * the window the user picked ([Momentum.momentMinute]). Opening the app within ten minutes earns
 * the on-time bonus. No reminder once today's goal is reached.
 *
 * Uses an inexact AlarmManager alarm (no exact-alarm permission, may land a few minutes late in
 * Doze, which is fine here) and reschedules itself for the next day each time it fires.
 */
object GuitarMoment {
    const val CHANNEL_ID = "guitar_moment"
    const val EXTRA_OPEN_SESSION = "io.github.yellomush.pickle.OPEN_SESSION"
    private const val REQUEST_ALARM = 1
    private const val REQUEST_OPEN = 2
    private const val NOTIFICATION_ID = 1

    /** Next moment strictly after [nowMs]: today's if it's still ahead, otherwise tomorrow's. */
    fun nextTriggerMs(nowMs: Long, zone: ZoneId, window: ReminderWindow): Long {
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        fun at(date: LocalDate): Long {
            val minute = Momentum.momentMinute(date.toEpochDay(), window)
            return date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()
        }
        val todays = at(today)
        return if (todays > nowMs) todays else at(today.plusDays(1))
    }

    /** Schedules the next moment, or cancels it when [window] is null (reminder off). */
    fun schedule(context: Context, window: ReminderWindow?) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            REQUEST_ALARM,
            Intent(context, MomentReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (window == null) {
            alarms.cancel(pending)
            return
        }
        val at = nextTriggerMs(System.currentTimeMillis(), ZoneId.systemDefault(), window)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
    }

    /** Reads the saved window and (re)schedules: on app start, after boot, after a settings change. */
    fun reschedule(context: Context) {
        val container = (context.applicationContext as TunerApp).container
        container.appScope.launch {
            schedule(context, container.settingsRepository.settings.first().reminderWindow)
        }
    }

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Guitar moment", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "One reminder a day, at a different time inside the window you chose."
            },
        )
    }

    fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    internal fun notify(context: Context, xpLeft: Int) {
        if (!canNotify(context)) return
        ensureChannel(context)
        val open = PendingIntent.getActivity(
            context,
            REQUEST_OPEN,
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_OPEN_SESSION, true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tab_tune)
            .setContentTitle("⚡ It's your guitar moment")
            .setContentText("Pick it up in the next ${Momentum.ON_TIME_MINUTES} min for +${Momentum.ON_TIME_BONUS} XP · $xpLeft XP to today's goal")
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(Momentum.ON_TIME_MINUTES * 60_000L)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (_: SecurityException) {
            // Permission revoked between the check and the call: skip today's reminder.
        }
    }
}

/** Fires at the moment: notifies unless today's goal is already done, then books tomorrow. */
class MomentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        val container = (context.applicationContext as TunerApp).container
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val settings = container.settingsRepository.settings.first()
                val window = settings.reminderWindow
                if (window != null) {
                    val state = container.coachRepository.state.first()
                    val today = container.coachRepository.now().epochDay
                    val left = Momentum.goal(state) - Momentum.xpOn(state, today)
                    if (left > 0) GuitarMoment.notify(context, left)
                }
                GuitarMoment.schedule(context, window)
            } finally {
                result.finish()
            }
        }
    }
}

/** Alarms don't survive a reboot or an app update: book the next moment again. */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIMEZONE_CHANGED ->
                GuitarMoment.reschedule(context)
        }
    }
}
