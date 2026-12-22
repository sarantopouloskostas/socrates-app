package com.socrates.focus.data

import android.content.Context
import com.socrates.focus.domain.SessionStatus
import com.socrates.focus.domain.SessionSyncSnapshot
import com.socrates.focus.domain.SyncCodec
import com.socrates.focus.service.CloudSyncJobService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface SyncOutcome {
    data class Success(val syncedSessions: Int) : SyncOutcome
    data class Offline(val reason: String) : SyncOutcome
}

data class CircleMemberDto(
    val userId: String,
    val displayName: String,
    val status: String,
    val commitmentText: String?,
    val weeklyMinutes: Int,
    val streakDays: Int,
    val isMe: Boolean
)

data class CircleCheerDto(
    val id: Int,
    val fromName: String,
    val toUserId: String,
    val kind: String
)

data class CircleSummaryDto(
    val circleId: String,
    val name: String,
    val inviteCode: String,
    val maxMembers: Int,
    val weeklyGoalMinutes: Int,
    val weeklyCompletedMinutes: Int,
    val members: List<CircleMemberDto>,
    val recentCheers: List<CircleCheerDto>
)

/**
 * Offline-first sync client communicating with the Socrates Python FastAPI backend.
 * Local Room/DataStore always remains the immediate source of truth; sync runs asynchronously
 * and automatically reschedules via JobScheduler when offline.
 */
class CloudSyncClient(
    private val context: Context,
    private val profiles: ProfileStore,
    private val sessions: SessionDao
) {
    private val mutex = Mutex()

    suspend fun syncNow(): SyncOutcome = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val deviceId = profiles.ensureDeviceId()
                val meta = profiles.syncMeta.first()
                val baseUrl = SyncCodec.normalizeBaseUrl(meta.apiBaseUrl)
                val profile = profiles.profile.first()

                var token = meta.accessToken ?: authenticate(baseUrl, deviceId)

                // Sync profile; if token was invalidated (401), re-authenticate once seamlessly
                val profileResp = request(
                    method = "PUT",
                    url = "$baseUrl/api/v1/profile",
                    body = SyncCodec.encodeProfile(profile),
                    bearerToken = token
                )
                if (profileResp.code == 401) {
                    token = authenticate(baseUrl, deviceId)
                    val retry = request(
                        method = "PUT",
                        url = "$baseUrl/api/v1/profile",
                        body = SyncCodec.encodeProfile(profile),
                        bearerToken = token
                    )
                    if (retry.code !in 200..299) {
                        throw IOException("HTTP ${retry.code} στο /api/v1/profile")
                    }
                } else if (profileResp.code !in 200..299) {
                    throw IOException("HTTP ${profileResp.code} στο /api/v1/profile")
                }

                // Sync completed & interrupted sessions in idempotent batches
                val finished = sessions.observeAll().first()
                    .filter { it.state == SessionStatus.COMPLETED || it.state == SessionStatus.INTERRUPTED }
                    .map {
                        SessionSyncSnapshot(
                            id = it.id,
                            technique = it.mode,
                            status = it.state,
                            startedAt = it.startedAt,
                            targetSeconds = it.targetSeconds,
                            endedAt = it.endedAt,
                            elapsedSeconds = it.elapsedSeconds,
                            reason = it.reason
                        )
                    }

                var totalUpserted = 0
                if (finished.isEmpty()) {
                    val emptySync = request(
                        method = "POST",
                        url = "$baseUrl/api/v1/sessions/sync",
                        body = SyncCodec.encodeSessionsSync(deviceId, emptyList()),
                        bearerToken = token
                    )
                    if (emptySync.code !in 200..299) {
                        throw IOException("HTTP ${emptySync.code} στο /api/v1/sessions/sync")
                    }
                } else {
                    for (batch in finished.chunked(250)) {
                        val resp = request(
                            method = "POST",
                            url = "$baseUrl/api/v1/sessions/sync",
                            body = SyncCodec.encodeSessionsSync(deviceId, batch),
                            bearerToken = token
                        )
                        if (resp.code !in 200..299) {
                            throw IOException("HTTP ${resp.code} στο /api/v1/sessions/sync")
                        }
                        totalUpserted += SyncCodec.parseUpsertedCount(resp.body) ?: batch.size
                    }
                }

                profiles.markSynced(System.currentTimeMillis())
                SyncOutcome.Success(totalUpserted)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                CloudSyncJobService.scheduleWhenOnline(context)
                SyncOutcome.Offline(e.message ?: "Δεν ήταν δυνατή η σύνδεση με τον server")
            }
        }
    }

    private suspend fun authenticate(baseUrl: String, deviceId: String): String {
        val resp = request(
            method = "POST",
            url = "$baseUrl/api/v1/auth/device",
            body = SyncCodec.encodeDeviceAuth(deviceId),
            bearerToken = null
        )
        if (resp.code !in 200..299) {
            throw IOException("HTTP ${resp.code} στο /api/v1/auth/device")
        }
        val token = SyncCodec.parseAccessToken(resp.body)
            ?: throw IOException("Λείπει το access_token από την απάντηση")
        profiles.saveAccessToken(token)
        return token
    }

    private suspend fun authedRequest(method: String, path: String, body: String? = null): HttpReply {
        val deviceId = profiles.ensureDeviceId()
        val meta = profiles.syncMeta.first()
        val baseUrl = SyncCodec.normalizeBaseUrl(meta.apiBaseUrl)
        var token = meta.accessToken ?: authenticate(baseUrl, deviceId)
        val first = request(method, "$baseUrl$path", body, token)
        if (first.code == 401) {
            token = authenticate(baseUrl, deviceId)
            return request(method, "$baseUrl$path", body, token)
        }
        return first
    }

    suspend fun fetchCircle(): Result<CircleSummaryDto?> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = authedRequest("GET", "/api/v1/circle")
            when (resp.code) {
                200 -> parseCircle(resp.body)
                404 -> null
                else -> throw IOException("HTTP ${resp.code}")
            }
        }
    }

    suspend fun createCircle(name: String, displayName: String): Result<CircleSummaryDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = """{"name":"${SyncCodec.escapeJson(name.trim())}","display_name":"${SyncCodec.escapeJson(displayName.trim())}"}"""
            val resp = authedRequest("POST", "/api/v1/circle/create", payload)
            if (resp.code !in 200..299) throw IOException("Αδυναμία δημιουργίας παρέας (HTTP ${resp.code})")
            parseCircle(resp.body)
        }
    }

    suspend fun joinCircle(inviteCode: String, displayName: String): Result<CircleSummaryDto> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = """{"invite_code":"${SyncCodec.escapeJson(inviteCode.trim().uppercase())}","display_name":"${SyncCodec.escapeJson(displayName.trim())}"}"""
            val resp = authedRequest("POST", "/api/v1/circle/join", payload)
            if (resp.code == 404) throw IOException("Δεν βρέθηκε παρέα με αυτόν τον κωδικό.")
            if (resp.code == 409) throw IOException("Η παρέα έχει ήδη συμπληρώσει 4 άτομα.")
            if (resp.code !in 200..299) throw IOException("Αδυναμία εισόδου (HTTP ${resp.code})")
            parseCircle(resp.body)
        }
    }

    suspend fun leaveCircle(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resp = authedRequest("POST", "/api/v1/circle/leave")
            if (resp.code !in 200..299) throw IOException("HTTP ${resp.code}")
        }
    }

    suspend fun updateCircleStatus(status: String, commitmentText: String?): CircleSummaryDto? =
        withContext(Dispatchers.IO) {
            runCatching {
                val commitJson = commitmentText?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { "\"${SyncCodec.escapeJson(it.take(80))}\"" } ?: "null"
                val payload = """{"status":"$status","commitment_text":$commitJson}"""
                val resp = authedRequest("POST", "/api/v1/circle/status", payload)
                if (resp.code == 200) parseCircle(resp.body) else null
            }.getOrNull()
        }

    suspend fun sendCheer(toUserId: String, kind: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = """{"to_user_id":"${SyncCodec.escapeJson(toUserId)}","kind":"$kind"}"""
            val resp = authedRequest("POST", "/api/v1/circle/cheer", payload)
            if (resp.code == 429) throw IOException("Έχεις ήδη στείλει σκούντημα σε αυτόν τον φίλο σήμερα.")
            if (resp.code !in 200..299) throw IOException("Δεν στάλθηκε η εμψύχωση (HTTP ${resp.code}).")
        }
    }

    private fun parseCircle(jsonText: String): CircleSummaryDto {
        val root = JSONObject(jsonText)
        val membersArr = root.getJSONArray("members")
        val members = buildList {
            for (i in 0 until membersArr.length()) {
                val m = membersArr.getJSONObject(i)
                add(
                    CircleMemberDto(
                        userId = m.getString("user_id"),
                        displayName = m.getString("display_name"),
                        status = m.getString("status"),
                        commitmentText = if (m.isNull("commitment_text")) null else m.optString("commitment_text"),
                        weeklyMinutes = m.optInt("weekly_minutes", 0),
                        streakDays = m.optInt("streak_days", 0),
                        isMe = m.optBoolean("is_me", false)
                    )
                )
            }
        }
        val cheersArr = root.getJSONArray("recent_cheers")
        val cheers = buildList {
            for (i in 0 until cheersArr.length()) {
                val ch = cheersArr.getJSONObject(i)
                add(
                    CircleCheerDto(
                        id = ch.optInt("id", i),
                        fromName = ch.optString("from_name", "Φίλος"),
                        toUserId = ch.optString("to_user_id", ""),
                        kind = ch.optString("kind", "SUPPORT")
                    )
                )
            }
        }
        return CircleSummaryDto(
            circleId = root.getString("circle_id"),
            name = root.getString("name"),
            inviteCode = root.getString("invite_code"),
            maxMembers = root.optInt("max_members", 4),
            weeklyGoalMinutes = root.optInt("weekly_goal_minutes", 240),
            weeklyCompletedMinutes = root.optInt("weekly_completed_minutes", 0),
            members = members,
            recentCheers = cheers
        )
    }

    private data class HttpReply(val code: Int, val body: String)

    private fun request(method: String, url: String, body: String?, bearerToken: String?): HttpReply {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 4_000
            readTimeout = 6_000
            setRequestProperty("Accept", "application/json")
            if (bearerToken != null) {
                setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                conn.outputStream.use { out ->
                    out.write(body.toByteArray(Charsets.UTF_8))
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return HttpReply(code, text)
        } finally {
            conn.disconnect()
        }
    }
}
