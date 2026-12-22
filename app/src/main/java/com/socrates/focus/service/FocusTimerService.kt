package com.socrates.focus.service

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.socrates.focus.SocratesApplication
import com.socrates.focus.domain.BlockPolicy
import com.socrates.focus.domain.FocusPolicy
import com.socrates.focus.domain.SessionLifecycle
import com.socrates.focus.domain.SessionStatus
import com.socrates.focus.domain.Technique
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that keeps the active focus session timer alive in the background
 * and automatically finalizes countdown sessions when their target duration elapses.
 */
class FocusTimerService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val sessionId = intent?.getLongExtra(EXTRA_SESSION_ID, -1L) ?: -1L
        val techniqueName = intent?.getStringExtra(EXTRA_TECHNIQUE)
        val startedAt = intent?.getLongExtra(EXTRA_STARTED_AT, 0L) ?: 0L
        val targetSeconds = intent?.getIntExtra(EXTRA_TARGET_SECONDS, 0) ?: 0

        val technique = techniqueName?.let { runCatching { Technique.valueOf(it) }.getOrNull() }
        if (sessionId <= 0L || technique == null || startedAt <= 0L) {
            stopSelf()
            return START_NOT_STICKY
        }

        FocusNotifications.ensureChannels(this)
        AppBlocker.clearConsciousPasses()
        val countUp = technique == Technique.FLOWTIME
        val initialDisplay = initialDisplaySeconds(startedAt, targetSeconds, countUp)
        val notification = FocusNotifications.buildTimerNotification(this, technique, initialDisplay, countUp)

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        ServiceCompat.startForeground(this, FocusNotifications.TIMER_NOTIFICATION_ID, notification, fgsType)

        startTicking(sessionId, technique, startedAt, targetSeconds, countUp)
        return START_REDELIVER_INTENT
    }

    private fun startTicking(
        sessionId: Long,
        technique: Technique,
        startedAt: Long,
        targetSeconds: Int,
        countUp: Boolean
    ) {
        tickerJob?.cancel()
        val manager = getSystemService(NotificationManager::class.java)
        val container = (application as SocratesApplication).container
        val dao = container.sessions

        tickerJob = scope.launch {
            var lastUsageQueryMillis = System.currentTimeMillis() - 120_000L
            var lastForegroundPkg: String? = null
            var lastInterceptionAt = 0L

            while (isActive) {
                val now = System.currentTimeMillis()
                val elapsed = FocusPolicy.elapsedSeconds(startedAt, now, targetSeconds, countUp)

                if (!countUp && now - startedAt >= targetSeconds * 1000L) {
                    val outcome = SessionLifecycle.finish(
                        technique = technique,
                        startedAtMillis = startedAt,
                        nowMillis = now,
                        targetSeconds = targetSeconds,
                        requestedComplete = true
                    )
                    val updated = dao.end(sessionId, outcome.status.name, outcome.endedAtMillis, outcome.elapsedSeconds)
                    if (updated > 0 && outcome.status == SessionStatus.COMPLETED) {
                        FocusNotifications.showSessionCompleted(this@FocusTimerService, technique)
                        CloudSyncJobService.scheduleWhenOnline(this@FocusTimerService)
                    }
                    stopSelf()
                    break
                }

                val active = dao.unfinished()
                if (active == null || active.id != sessionId || active.state != SessionStatus.RUNNING) {
                    stopSelf()
                    break
                }

                val displaySeconds = if (countUp) elapsed else (targetSeconds - elapsed).coerceAtLeast(0)
                manager?.notify(
                    FocusNotifications.TIMER_NOTIFICATION_ID,
                    FocusNotifications.buildTimerNotification(this@FocusTimerService, technique, displaySeconds, countUp)
                )

                // Enforce real-time app blocking when permissions and blocked packages are active
                if (technique != Technique.BREAK) {
                    val blockedPackages = container.profiles.profile.first().blockedPackages
                    if (blockedPackages.isNotEmpty()) {
                        val perms = AppBlocker.checkPermissions(this@FocusTimerService)
                        if (perms.allGranted) {
                            lastForegroundPkg = AppBlocker.detectForegroundPackage(
                                context = this@FocusTimerService,
                                sinceMillis = lastUsageQueryMillis,
                                nowMillis = now,
                                previousPackage = lastForegroundPkg
                            )
                            lastUsageQueryMillis = (now - 500L).coerceAtLeast(0L)

                            val intercept = BlockPolicy.shouldIntercept(
                                technique = technique,
                                sessionStatus = SessionStatus.RUNNING,
                                foregroundPackage = lastForegroundPkg,
                                ownPackage = packageName,
                                blockedPackages = blockedPackages,
                                permissionsGranted = true,
                                snoozedUntilMillis = AppBlocker.activePassesSnapshot(),
                                nowMillis = now
                            )
                            if (intercept && now - lastInterceptionAt >= 1_500L) {
                                lastInterceptionAt = now
                                AppBlocker.launchIntervention(
                                    context = this@FocusTimerService,
                                    blockedPackage = lastForegroundPkg!!,
                                    displaySeconds = displaySeconds,
                                    countUp = countUp
                                )
                            }
                        }
                    }
                }

                delay(1000L)
            }
        }
    }

    private fun initialDisplaySeconds(startedAt: Long, targetSeconds: Int, countUp: Boolean): Int {
        val elapsed = FocusPolicy.elapsedSeconds(startedAt, System.currentTimeMillis(), targetSeconds, countUp)
        return if (countUp) elapsed else (targetSeconds - elapsed).coerceAtLeast(0)
    }

    override fun onDestroy() {
        AppBlocker.clearConsciousPasses()
        tickerJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.socrates.focus.action.START_TIMER"
        const val ACTION_STOP = "com.socrates.focus.action.STOP_TIMER"
        const val EXTRA_SESSION_ID = "session_id"
        const val EXTRA_TECHNIQUE = "technique"
        const val EXTRA_STARTED_AT = "started_at"
        const val EXTRA_TARGET_SECONDS = "target_seconds"
    }
}
