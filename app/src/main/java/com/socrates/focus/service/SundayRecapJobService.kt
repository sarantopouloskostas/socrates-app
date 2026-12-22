package com.socrates.focus.service

import android.app.job.JobParameters
import android.app.job.JobService
import com.socrates.focus.SocratesApplication
import com.socrates.focus.domain.SessionStatus
import com.socrates.focus.domain.Technique
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/**
 * Scheduled job that prepares the weekly Sunday recap notification and reschedules for next week.
 */
class SundayRecapJobService : JobService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            try {
                val dao = (application as SocratesApplication).container.sessions
                val sessions = dao.observeAll().first()
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now(zone)
                val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val week = (0..6).map { monday.plusDays(it.toLong()) }.toSet()

                val entries = sessions.filter {
                    val date = Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
                    date in week && it.mode != Technique.BREAK &&
                        it.state in listOf(SessionStatus.COMPLETED, SessionStatus.INTERRUPTED)
                }
                val minutes = entries.sumOf { it.elapsedSeconds.toLong() } / 60
                val completed = entries.count { it.state == SessionStatus.COMPLETED }

                FocusNotifications.showSundayRecap(this@SundayRecapJobService, minutes, completed)
                FocusNotifications.scheduleSundayRecap(this@SundayRecapJobService)
            } finally {
                jobFinished(params, false)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        scope.cancel()
        return true
    }
}
