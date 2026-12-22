package com.socrates.focus.domain

enum class Technique { BASIC, POMODORO, DEEP, FLOWTIME, BREAK }
enum class Reason { BOREDOM, ANXIETY, NOTIFICATION, OTHER }
enum class Goal { STUDY, WORK, PERSONAL }
enum class Difficulty { SHORT, MEDIUM, LONG }
enum class SessionStatus { RUNNING, REFLECTION, COMPLETED, INTERRUPTED }

data class Profile(
    val onboarded: Boolean = false,
    val goal: Goal = Goal.STUDY,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val dailyMinutes: Int = 60,
    val premiumPreview: Boolean = false,
    val distractions: Set<String> = emptySet(),
    val blockedPackages: Set<String> = emptySet(),
    val darkMode: Boolean? = null
)

data class FocusPlan(val seconds: Int, val suggestion: String)

/** Pure, deterministic rules. Only completed/interrupted focus sessions belong in history. */
object FocusPolicy {
    fun plan(technique: Technique, profile: Profile, recentReasons: List<Reason>): FocusPlan {
        val base = when (technique) {
            Technique.BASIC, Technique.POMODORO -> 25
            Technique.DEEP -> 50
            Technique.FLOWTIME -> 25
            Technique.BREAK -> 5
        }
        if (!profile.premiumPreview || technique == Technique.BASIC || technique == Technique.BREAK) {
            return FocusPlan(base * 60, "Διάλεξε ένα συγκεκριμένο βήμα για να ξεκινήσεις.")
        }
        val starting = when (profile.difficulty) {
            Difficulty.SHORT -> (base * 0.6).toInt()
            Difficulty.MEDIUM -> base
            Difficulty.LONG -> (base * 1.2).toInt()
        }
        val dominant = recentReasons.take(5).groupingBy { it }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<Reason, Int>> { it.value }.thenBy { it.key.ordinal })
            .firstOrNull()
        val reason = dominant?.takeIf { it.value >= 2 }?.key
        val minutes = if (reason == Reason.BOREDOM || reason == Reason.ANXIETY) {
            (starting * 0.8).toInt().coerceAtLeast(5)
        } else starting.coerceAtLeast(5)
        val suggestion = when (reason) {
            Reason.BOREDOM -> "Δοκίμασε ένα μικρό, σαφές ορόσημο για αυτό το session."
            Reason.ANXIETY -> "Πάρε τρεις αργές ανάσες και γράψε το πρώτο μικρό βήμα."
            Reason.NOTIFICATION -> "Αφιέρωσε ένα λεπτό για να ετοιμάσεις τον χώρο σου."
            Reason.OTHER, null -> when (profile.goal) {
                Goal.STUDY -> "Διάλεξε μία έννοια που θέλεις να κατανοήσεις."
                Goal.WORK -> "Όρισε ένα παραδοτέο για αυτό το session."
                Goal.PERSONAL -> "Διάλεξε μία μικρή εργασία που έχει σημασία για σένα."
            }
        }
        return FocusPlan(minutes * 60, suggestion)
    }

    fun elapsedSeconds(startMillis: Long, nowMillis: Long, targetSeconds: Int, countUp: Boolean): Int {
        val elapsed = ((nowMillis - startMillis).coerceAtLeast(0L) / 1000)
            .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return if (countUp) elapsed else elapsed.coerceAtMost(targetSeconds)
    }
}
