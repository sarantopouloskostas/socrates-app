package com.socrates.focus.domain

data class SessionEnd(
    val status: SessionStatus,
    val elapsedSeconds: Int,
    val endedAtMillis: Long
)

/** Determines the outcome from the stored start time, including after reopening the app. */
object SessionLifecycle {
    fun finish(
        technique: Technique,
        startedAtMillis: Long,
        nowMillis: Long,
        targetSeconds: Int,
        requestedComplete: Boolean = false
    ): SessionEnd {
        val countUp = technique == Technique.FLOWTIME
        val target = targetSeconds.coerceAtLeast(0)
        val elapsed = FocusPolicy.elapsedSeconds(startedAtMillis, nowMillis, target, countUp)
        val complete = if (countUp) requestedComplete else elapsed >= target
        val status = when {
            complete -> SessionStatus.COMPLETED
            technique == Technique.BREAK -> SessionStatus.INTERRUPTED
            else -> SessionStatus.REFLECTION
        }
        val endedAt = if (complete && !countUp) {
            startedAtMillis + target * 1000L
        } else {
            nowMillis.coerceAtLeast(startedAtMillis)
        }
        return SessionEnd(status, elapsed, endedAt)
    }
}
