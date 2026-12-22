package com.socrates.focus.domain

enum class NameProblem { EMPTY, TOO_LONG, FULL, DUPLICATE }

/** Names entered by the user for their own focus reminders. */
object DistractionNames {
    const val MAX_NAMES = 10
    const val MAX_LENGTH = 40
    val suggestions = listOf("Instagram", "YouTube", "TikTok", "Facebook", "WhatsApp", "Netflix")

    fun normalized(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

    fun problem(names: Set<String>, raw: String): NameProblem? {
        val name = normalized(raw)
        return when {
            name.isEmpty() -> NameProblem.EMPTY
            name.length > MAX_LENGTH -> NameProblem.TOO_LONG
            names.any { it.equals(name, ignoreCase = true) } -> NameProblem.DUPLICATE
            names.size >= MAX_NAMES -> NameProblem.FULL
            else -> null
        }
    }

    fun add(names: Set<String>, raw: String): Set<String> =
        if (problem(names, raw) == null) names + normalized(raw) else names
}
