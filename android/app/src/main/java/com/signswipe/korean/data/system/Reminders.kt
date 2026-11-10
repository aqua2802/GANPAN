package com.signswipe.korean.data.system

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
import androidx.core.content.ContextCompat
import com.signswipe.korean.MainActivity
import com.signswipe.korean.R
import com.signswipe.korean.SignSwipeApp
import com.signswipe.korean.core.StudyDay
import com.signswipe.korean.core.UiLocale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

/** One local reminder a day at 8 PM, skipped if today's session is already done (FR-PG-04). No network. */
class Reminders(private val context: Context) {
    fun schedule() {
        val am = context.getSystemService(AlarmManager::class.java) ?: return
        val now = ZonedDateTime.now()
        var at = now.with(LocalTime.of(HOUR, 0))
        if (!at.isAfter(now)) at = at.plusDays(1)
        am.setInexactRepeating(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), AlarmManager.INTERVAL_DAY, pending())
    }

    fun cancel() {
        context.getSystemService(AlarmManager::class.java)?.cancel(pending())
    }

    private fun pending(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val HOUR = 20
        const val CHANNEL = "daily"
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as SignSwipeApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val c = app.container
                val today: LocalDate = StudyDay.today(c.clock)
                val settings = c.settingsRepository.observe().first()
                val done = today in c.learningRepository.observeStreakDays().first()
                if (settings.reminder && !done) notify(context)
            } finally {
                pending.finish()
            }
        }
    }

    private fun notify(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val res = UiLocale.wrap(context) // the reminder speaks the language picked in the app (D-47)
        nm.createNotificationChannel(NotificationChannel(Reminders.CHANNEL, res.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, Reminders.CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(res.getString(R.string.reminder_title))
            .setContentText(res.getString(R.string.reminder_text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(1, n)
    }
}

/** Alarms are cleared on reboot; put the daily reminder back if it is on (FR-PG-04). */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as SignSwipeApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (app.container.settingsRepository.observe().first().reminder) app.container.reminders.schedule()
            } finally {
                pending.finish()
            }
        }
    }
}
