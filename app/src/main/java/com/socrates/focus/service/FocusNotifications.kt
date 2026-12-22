package com.socrates.focus.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.socrates.focus.MainActivity
import com.socrates.focus.Page
import com.socrates.focus.R
import com.socrates.focus.data.SessionEntity
import com.socrates.focus.domain.SundayRecapSchedule
import com.socrates.focus.domain.Technique
import java.util.Locale

object FocusNotifications {
    const val CHANNEL_TIMER = "focus_timer"
    const val CHANNEL_ALERTS = "focus_alerts"
    const val TIMER_NOTIFICATION_ID = 1001
    const val COMPLETE_NOTIFICATION_ID = 1002
    const val RECAP_NOTIFICATION_ID = 1003
    const val RECAP_JOB_ID = 2001
    const val EXTRA_OPEN_PAGE = "open_page"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val timerChannel = NotificationChannel(
            CHANNEL_TIMER,
            "Ενεργό χρονόμετρο εστίασης",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Εμφανίζει τον χρόνο της τρέχουσας συνεδρίας εστίασης."
            setShowBadge(false)
        }
        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Ειδοποιήσεις εστίασης & ανασκόπησης",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Ειδοποιήσεις ολοκλήρωσης συνεδρίας και εβδομαδιαίας ανασκόπησης."
        }
        manager.createNotificationChannel(timerChannel)
        manager.createNotificationChannel(alertsChannel)
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startTimerService(context: Context, session: SessionEntity) {
        ensureChannels(context)
        val intent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_START
            putExtra(FocusTimerService.EXTRA_SESSION_ID, session.id)
            putExtra(FocusTimerService.EXTRA_TECHNIQUE, session.technique)
            putExtra(FocusTimerService.EXTRA_STARTED_AT, session.startedAt)
            putExtra(FocusTimerService.EXTRA_TARGET_SECONDS, session.targetSeconds)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopTimerService(context: Context) {
        context.stopService(Intent(context, FocusTimerService::class.java))
    }

    fun buildTimerNotification(
        context: Context,
        technique: Technique,
        displaySeconds: Int,
        countUp: Boolean
    ): Notification {
        val title = if (technique == Technique.BREAK) {
            "Διάλειμμα σε εξέλιξη"
        } else {
            "Εστίαση · ${techniqueTitle(technique)}"
        }
        val time = formatClock(displaySeconds)
        val body = if (countUp) "Χρόνος που πέρασε: $time" else "Απομένουν: $time"
        return NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_socrates)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setContentIntent(openAppIntent(context, Page.HOME))
            .build()
    }

    fun showSessionCompleted(context: Context, technique: Technique) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val title = if (technique == Technique.BREAK) {
            "Το διάλειμμα ολοκληρώθηκε"
        } else {
            "Η συνεδρία ολοκληρώθηκε"
        }
        val text = if (technique == Technique.POMODORO) {
            "Μπράβο! Μπορείς να ξεκινήσεις ένα διάλειμμα 5 λεπτών."
        } else {
            "Πάτησε για να δεις το αποτέλεσμα της συνεδρίας σου."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_socrates)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, Page.RESULT))
            .build()
        manager.notify(COMPLETE_NOTIFICATION_ID, notification)
    }

    fun showSundayRecap(context: Context, minutes: Long, completed: Int) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val body = if (minutes > 0) {
            "Αυτή την εβδομάδα εστίασες $minutes′ ($completed ολοκληρωμένες συνεδρίες). Δες τη συμβουλή του Σωκράτη."
        } else {
            "Η εβδομαδιαία ανασκόπηση της Κυριακής είναι έτοιμη. Δες την πρόοδό σου."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ALERTS)
            .setSmallIcon(R.drawable.ic_socrates)
            .setContentTitle("Εβδομαδιαία ανασκόπηση · Socrates")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent(context, Page.RECAP))
            .build()
        manager.notify(RECAP_NOTIFICATION_ID, notification)
    }

    fun scheduleSundayRecap(context: Context) {
        val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
        val delay = SundayRecapSchedule.delayMillis(System.currentTimeMillis())
        val job = JobInfo.Builder(
            RECAP_JOB_ID,
            ComponentName(context, SundayRecapJobService::class.java)
        )
            .setMinimumLatency(delay)
            .setOverrideDeadline(delay + 60 * 60 * 1000L)
            .setPersisted(true)
            .build()
        scheduler.schedule(job)
    }

    private fun openAppIntent(context: Context, page: Page): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_PAGE, page.name)
        }
        return PendingIntent.getActivity(
            context,
            page.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun formatClock(seconds: Int): String =
        String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)

    private fun techniqueTitle(technique: Technique): String = when (technique) {
        Technique.BASIC -> "Βασική"
        Technique.POMODORO -> "Pomodoro"
        Technique.DEEP -> "Deep Work"
        Technique.FLOWTIME -> "Flowtime"
        Technique.BREAK -> "Διάλειμμα"
    }
}
