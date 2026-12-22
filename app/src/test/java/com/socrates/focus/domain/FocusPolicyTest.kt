package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusPolicyTest {
    private val premium = Profile(onboarded = true, premiumPreview = true)

    @Test fun freePlanUsesFixedDuration() {
        val plan = FocusPolicy.plan(Technique.BASIC, premium, listOf(Reason.ANXIETY, Reason.ANXIETY))
        assertEquals(25 * 60, plan.seconds)
    }

    @Test fun repeatedAnxietyShortensPremiumPlan() {
        val plan = FocusPolicy.plan(Technique.DEEP, premium, listOf(Reason.ANXIETY, Reason.ANXIETY))
        assertEquals(40 * 60, plan.seconds)
        assertTrue(plan.suggestion.contains("ανάσες"))
    }

    @Test fun oneInterruptionDoesNotShortenPlan() {
        assertEquals(50 * 60, FocusPolicy.plan(Technique.DEEP, premium, listOf(Reason.BOREDOM)).seconds)
    }

    @Test fun profilePreferenceChangesPremiumDuration() {
        val plan = FocusPolicy.plan(Technique.POMODORO, premium.copy(difficulty = Difficulty.SHORT), emptyList())
        assertEquals(15 * 60, plan.seconds)
    }

    @Test fun countdownClampsAndFlowtimeCountsUp() {
        assertEquals(60, FocusPolicy.elapsedSeconds(1_000, 100_000, 60, false))
        assertEquals(99, FocusPolicy.elapsedSeconds(1_000, 100_000, 60, true))
        assertEquals(0, FocusPolicy.elapsedSeconds(2_000, 1_000, 60, true))
    }
}
