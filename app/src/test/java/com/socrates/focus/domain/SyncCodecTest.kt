package com.socrates.focus.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncCodecTest {
    @Test fun encodesProfileAndSessionsMatchingFastApiSchema() {
        val profile = Profile(
            onboarded = true,
            goal = Goal.WORK,
            difficulty = Difficulty.SHORT,
            dailyMinutes = 90,
            premiumPreview = true,
            distractions = setOf("TikTok", "Instagram"),
            darkMode = true
        )
        val profileJson = SyncCodec.encodeProfile(profile)
        assertTrue(profileJson.contains("\"daily_minutes\":90"))
        assertTrue(profileJson.contains("\"dark_mode\":true"))
        assertTrue(profileJson.contains("\"distractions\":[\"Instagram\",\"TikTok\"]"))

        val sessionsJson = SyncCodec.encodeSessionsSync(
            deviceId = "dev-123",
            sessions = listOf(
                SessionSyncSnapshot(
                    id = 7L,
                    technique = Technique.DEEP,
                    status = SessionStatus.INTERRUPTED,
                    startedAt = 1766390000000L,
                    targetSeconds = 3000,
                    endedAt = 1766390900000L,
                    elapsedSeconds = 900,
                    reason = "ANXIETY"
                )
            )
        )
        assertTrue(sessionsJson.contains("\"client_session_id\":\"dev-123-s-7-1766390000000\""))
        assertTrue(sessionsJson.contains("\"reason\":\"ANXIETY\""))
    }

    @Test fun parsesAuthAndSyncResponses() {
        val authResp = """{"access_token":"eyJhbGci.test.sig","token_type":"bearer"}"""
        assertEquals("eyJhbGci.test.sig", SyncCodec.parseAccessToken(authResp))

        val syncResp = """{"upserted":3,"total_sessions":12}"""
        assertEquals(3, SyncCodec.parseUpsertedCount(syncResp))
        assertEquals("http://127.0.0.1:8000", SyncCodec.normalizeBaseUrl("127.0.0.1:8000/"))
    }
}
