package com.socrates.focus.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Ignore
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.socrates.focus.domain.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val technique: String,
    val status: String = SessionStatus.RUNNING.name,
    val startedAt: Long,
    val targetSeconds: Int,
    val endedAt: Long? = null,
    val elapsedSeconds: Int = 0,
    val reason: String? = null
) {
    @get:Ignore val mode: Technique get() = Technique.valueOf(technique)
    @get:Ignore val state: SessionStatus get() = SessionStatus.valueOf(status)
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC, id DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE status IN ('RUNNING', 'REFLECTION') LIMIT 1")
    suspend fun unfinished(): SessionEntity?

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE sessions SET status = :status, endedAt = :endedAt, elapsedSeconds = :elapsed WHERE id = :id AND status = 'RUNNING'")
    suspend fun end(id: Long, status: String, endedAt: Long, elapsed: Int): Int

    @Query("UPDATE sessions SET status = 'INTERRUPTED', reason = :reason WHERE id = :id AND status = 'REFLECTION'")
    suspend fun reflect(id: Long, reason: String?): Int
}

@Database(entities = [SessionEntity::class], version = 1, exportSchema = false)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
}

data class SyncMeta(
    val deviceId: String = "",
    val apiBaseUrl: String = DEFAULT_API_BASE_URL,
    val accessToken: String? = null,
    val lastSyncedAt: Long? = null
) {
    companion object {
        const val DEFAULT_API_BASE_URL = "https://socrates-app-3x65.onrender.com"
    }
}

private val Context.profileStore by preferencesDataStore(name = "profile")

class ProfileStore(private val context: Context) {
    private val onboarded = booleanPreferencesKey("onboarded")
    private val goal = stringPreferencesKey("goal")
    private val difficulty = stringPreferencesKey("difficulty")
    private val dailyMinutes = intPreferencesKey("daily_minutes")
    private val premium = booleanPreferencesKey("premium_preview")
    private val distractions = stringSetPreferencesKey("distraction_names")
    private val blockedPackagesKey = stringSetPreferencesKey("blocked_packages")
    private val darkMode = booleanPreferencesKey("dark_mode")
    private val deviceIdKey = stringPreferencesKey("device_id")
    private val apiBaseUrlKey = stringPreferencesKey("api_base_url")
    private val accessTokenKey = stringPreferencesKey("jwt_access_token")
    private val lastSyncedAtKey = longPreferencesKey("last_synced_at")

    val profile: Flow<Profile> = context.profileStore.data.map { prefs ->
        Profile(
            onboarded = prefs[onboarded] ?: false,
            goal = Goal.entries.find { it.name == prefs[goal] } ?: Goal.STUDY,
            difficulty = Difficulty.entries.find { it.name == prefs[difficulty] } ?: Difficulty.MEDIUM,
            dailyMinutes = prefs[dailyMinutes] ?: 60,
            premiumPreview = prefs[premium] ?: false,
            distractions = prefs[distractions] ?: emptySet(),
            blockedPackages = prefs[blockedPackagesKey] ?: emptySet(),
            darkMode = prefs[darkMode]
        )
    }

    val syncMeta: Flow<SyncMeta> = context.profileStore.data.map { prefs ->
        SyncMeta(
            deviceId = prefs[deviceIdKey].orEmpty(),
            apiBaseUrl = prefs[apiBaseUrlKey] ?: SyncMeta.DEFAULT_API_BASE_URL,
            accessToken = prefs[accessTokenKey],
            lastSyncedAt = prefs[lastSyncedAtKey]
        )
    }

    suspend fun save(profile: Profile) {
        context.profileStore.edit {
            it[onboarded] = profile.onboarded
            it[goal] = profile.goal.name
            it[difficulty] = profile.difficulty.name
            it[dailyMinutes] = profile.dailyMinutes
            it[premium] = profile.premiumPreview
            it[distractions] = profile.distractions
            it[blockedPackagesKey] = profile.blockedPackages
            if (profile.darkMode != null) it[darkMode] = profile.darkMode else it.remove(darkMode)
        }
    }

    suspend fun ensureDeviceId(): String {
        val existing = context.profileStore.data.first()[deviceIdKey]
        if (!existing.isNullOrBlank()) return existing
        val generated = "andr-${UUID.randomUUID()}"
        context.profileStore.edit { prefs ->
            if (prefs[deviceIdKey].isNullOrBlank()) {
                prefs[deviceIdKey] = generated
            }
        }
        return context.profileStore.data.first()[deviceIdKey] ?: generated
    }

    suspend fun saveApiBaseUrl(rawUrl: String) {
        val normalized = SyncCodec.normalizeBaseUrl(rawUrl.ifBlank { SyncMeta.DEFAULT_API_BASE_URL })
        context.profileStore.edit {
            it[apiBaseUrlKey] = normalized
            it.remove(accessTokenKey)
        }
    }

    suspend fun saveAccessToken(token: String?) {
        context.profileStore.edit {
            if (token.isNullOrBlank()) it.remove(accessTokenKey) else it[accessTokenKey] = token
        }
    }

    suspend fun markSynced(timestampMillis: Long) {
        context.profileStore.edit {
            it[lastSyncedAtKey] = timestampMillis
        }
    }
}

class FocusContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = Room.databaseBuilder(appContext, FocusDatabase::class.java, "socrates.db").build()
    val sessions = database.sessions()
    val profiles = ProfileStore(appContext)
    val sync = CloudSyncClient(appContext, profiles, sessions)
    val installedApps = InstalledAppsRepository(appContext)
}
