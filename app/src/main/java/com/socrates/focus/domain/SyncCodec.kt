package com.socrates.focus.domain

data class SessionSyncSnapshot(
    val id: Long,
    val technique: Technique,
    val status: SessionStatus,
    val startedAt: Long,
    val targetSeconds: Int,
    val endedAt: Long?,
    val elapsedSeconds: Int,
    val reason: String?
)

/**
 * Pure-Kotlin JSON codec matching the FastAPI `/api/v1` contract without external dependencies.
 */
object SyncCodec {
    private val tokenPattern = Regex(""""access_token"\s*:\s*"([^"]+)"""")
    private val upsertedPattern = Regex(""""upserted"\s*:\s*(\d+)""")

    fun escapeJson(raw: String): String = buildString(raw.length + 8) {
        for (ch in raw) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
            }
        }
    }

    fun clientSessionId(deviceId: String, id: Long, startedAt: Long): String =
        "$deviceId-s-$id-$startedAt"

    fun encodeDeviceAuth(deviceId: String): String =
        """{"device_id":"${escapeJson(deviceId)}"}"""

    fun encodeProfile(profile: Profile): String {
        val distractionsJson = profile.distractions
            .sortedWith(String.CASE_INSENSITIVE_ORDER)
            .take(10)
            .joinToString(",") { "\"${escapeJson(it)}\"" }
        val darkJson = when (profile.darkMode) {
            true -> "true"
            false -> "false"
            null -> "null"
        }
        return buildString {
            append('{')
            append("\"onboarded\":${profile.onboarded},")
            append("\"goal\":\"${profile.goal.name}\",")
            append("\"difficulty\":\"${profile.difficulty.name}\",")
            append("\"daily_minutes\":${profile.dailyMinutes},")
            append("\"premium_preview\":${profile.premiumPreview},")
            append("\"dark_mode\":$darkJson,")
            append("\"distractions\":[$distractionsJson]")
            append('}')
        }
    }

    fun encodeSessionsSync(deviceId: String, sessions: List<SessionSyncSnapshot>): String {
        val items = sessions.joinToString(",") { s ->
            val clientId = escapeJson(clientSessionId(deviceId, s.id, s.startedAt))
            val endedJson = s.endedAt?.toString() ?: "null"
            val reasonJson = s.reason?.takeIf { r -> Reason.entries.any { it.name == r } }
                ?.let { "\"$it\"" } ?: "null"
            buildString {
                append('{')
                append("\"client_session_id\":\"$clientId\",")
                append("\"technique\":\"${s.technique.name}\",")
                append("\"status\":\"${s.status.name}\",")
                append("\"started_at_ms\":${s.startedAt},")
                append("\"target_seconds\":${s.targetSeconds},")
                append("\"ended_at_ms\":$endedJson,")
                append("\"elapsed_seconds\":${s.elapsedSeconds},")
                append("\"reason\":$reasonJson")
                append('}')
            }
        }
        return """{"sessions":[$items]}"""
    }

    fun parseAccessToken(json: String): String? =
        tokenPattern.find(json)?.groupValues?.getOrNull(1)?.takeIf { it.isNotBlank() }

    fun parseUpsertedCount(json: String): Int? =
        upsertedPattern.find(json)?.groupValues?.getOrNull(1)?.toIntOrNull()

    fun normalizeBaseUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }
}
