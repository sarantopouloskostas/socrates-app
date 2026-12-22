package com.socrates.focus.domain

data class ForegroundEvent(
    val packageName: String,
    val timestampMillis: Long,
    val isResumed: Boolean
)

/**
 * Pure deterministic policy for Socratic Cognitive Friction:
 * - Resolves foreground package from UsageEvents
 * - Respects 2-minute conscious passes (guilt-free temporary snooze)
 * - Generates Socratic reflection questions tailored to the opened app
 */
object BlockPolicy {
    const val SOCRATIC_PAUSE_SECONDS = 5
    const val CONSCIOUS_PASS_MILLIS = 120_000L

    fun socraticQuestion(appLabel: String, seed: Int = 0): String {
        val target = appLabel.ifBlank { "αυτή την εφαρμογή" }
        val prompts = listOf(
            "Ανοίγεις το $target για κάτι συγκεκριμένο, ή για να ξεφύγεις από τη δυσκολία αυτού που κάνεις;",
            "Θα σε ξεκουράσει πραγματικά το $target τώρα, ή θα κάνει την επιστροφή πιο δύσκολη;",
            "Ποιο είναι το ένα μικρό βήμα που άφησες στη μέση μόλις πριν ανοίξεις το $target;",
            "Αν κλείσεις το $target τώρα, πώς θα νιώθεις σε 10 λεπτά από τώρα;"
        )
        val idx = (seed.mod(prompts.size))
        return prompts[idx]
    }

    fun resolveForegroundPackage(
        events: List<ForegroundEvent>,
        previousPackage: String?
    ): String? {
        val latestResume = events
            .filter { it.isResumed && it.packageName.isNotBlank() }
            .maxByOrNull { it.timestampMillis }
        return latestResume?.packageName ?: previousPackage
    }

    fun shouldIntercept(
        technique: Technique,
        sessionStatus: SessionStatus,
        foregroundPackage: String?,
        ownPackage: String,
        blockedPackages: Set<String>,
        permissionsGranted: Boolean,
        snoozedUntilMillis: Map<String, Long> = emptyMap(),
        nowMillis: Long = 0L
    ): Boolean {
        if (!permissionsGranted) return false
        if (sessionStatus != SessionStatus.RUNNING) return false
        if (technique == Technique.BREAK) return false
        val pkg = foregroundPackage ?: return false
        if (pkg == ownPackage) return false
        if (pkg !in blockedPackages) return false
        val snoozeExpiry = snoozedUntilMillis[pkg] ?: 0L
        if (snoozeExpiry > nowMillis) return false
        return true
    }
}
