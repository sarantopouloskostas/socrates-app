package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockPolicyTest {
    @Test fun resolvesLatestResumedPackageOrFallsBackToPrevious() {
        val events = listOf(
            ForegroundEvent("com.android.launcher3", 1_000L, isResumed = true),
            ForegroundEvent("com.instagram.android", 2_500L, isResumed = true),
            ForegroundEvent("com.instagram.android", 2_600L, isResumed = false)
        )
        assertEquals("com.instagram.android", BlockPolicy.resolveForegroundPackage(events, null))
        assertEquals("com.instagram.android", BlockPolicy.resolveForegroundPackage(emptyList(), "com.instagram.android"))
    }

    @Test fun interceptsBlockedAppsAndRespectsTwoMinuteConsciousPass() {
        val blocked = setOf("com.instagram.android", "com.zhiliaoapp.musically")

        assertTrue(
            BlockPolicy.shouldIntercept(
                technique = Technique.POMODORO,
                sessionStatus = SessionStatus.RUNNING,
                foregroundPackage = "com.instagram.android",
                ownPackage = "com.socrates.focus",
                blockedPackages = blocked,
                permissionsGranted = true,
                nowMillis = 10_000L
            )
        )

        // Active 2-minute conscious pass suppresses interception until expiry
        val passes = mapOf("com.instagram.android" to 130_000L)
        assertFalse(
            BlockPolicy.shouldIntercept(
                technique = Technique.POMODORO,
                sessionStatus = SessionStatus.RUNNING,
                foregroundPackage = "com.instagram.android",
                ownPackage = "com.socrates.focus",
                blockedPackages = blocked,
                permissionsGranted = true,
                snoozedUntilMillis = passes,
                nowMillis = 60_000L
            )
        )

        // Once the 2-minute conscious pass expires, protection resumes automatically
        assertTrue(
            BlockPolicy.shouldIntercept(
                technique = Technique.POMODORO,
                sessionStatus = SessionStatus.RUNNING,
                foregroundPackage = "com.instagram.android",
                ownPackage = "com.socrates.focus",
                blockedPackages = blocked,
                permissionsGranted = true,
                snoozedUntilMillis = passes,
                nowMillis = 130_001L
            )
        )
    }

    @Test fun generatesSocraticQuestionWithAppLabel() {
        val q = BlockPolicy.socraticQuestion("Instagram", seed = 0)
        assertTrue(q.contains("Instagram"))
    }
}
