package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionLifecycleTest {
    private val start = 10_000L

    @Test fun expiredCountdownCompletesAtItsTargetEvenAfterReopening() {
        val result = SessionLifecycle.finish(Technique.BASIC, start, start + 2_000_000L, 1500)
        assertEquals(SessionStatus.COMPLETED, result.status)
        assertEquals(1500, result.elapsedSeconds)
        assertEquals(start + 1_500_000L, result.endedAtMillis)
    }

    @Test fun earlyStopRequestsReflection() {
        val result = SessionLifecycle.finish(Technique.POMODORO, start, start + 12_500L, 1500)
        assertEquals(SessionStatus.REFLECTION, result.status)
        assertEquals(12, result.elapsedSeconds)
        assertEquals(start + 12_500L, result.endedAtMillis)
    }

    @Test fun countdownCannotCompleteEarlyFromACompletionRequest() {
        val result = SessionLifecycle.finish(Technique.DEEP, start, start + 1_000L, 3000, true)
        assertEquals(SessionStatus.REFLECTION, result.status)
        assertEquals(1, result.elapsedSeconds)
    }

    @Test fun flowtimeCompletesOnlyWhenRequested() {
        val stopped = SessionLifecycle.finish(Technique.FLOWTIME, start, start + 2_000_000L, 1500)
        val completed = SessionLifecycle.finish(Technique.FLOWTIME, start, start + 2_000_000L, 1500, true)
        assertEquals(SessionStatus.REFLECTION, stopped.status)
        assertEquals(SessionStatus.COMPLETED, completed.status)
        assertEquals(2000, completed.elapsedSeconds)
    }

    @Test fun earlyBreakDoesNotRequestReflection() {
        val result = SessionLifecycle.finish(Technique.BREAK, start, start + 5_000L, 300)
        assertEquals(SessionStatus.INTERRUPTED, result.status)
        assertEquals(5, result.elapsedSeconds)
    }

    @Test fun clockBeforeStartDoesNotProduceNegativeDuration() {
        val result = SessionLifecycle.finish(Technique.BASIC, start, start - 1000L, 1500)
        assertEquals(SessionStatus.REFLECTION, result.status)
        assertEquals(0, result.elapsedSeconds)
        assertEquals(start, result.endedAtMillis)
    }
}
