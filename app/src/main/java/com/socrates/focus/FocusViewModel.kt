package com.socrates.focus

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.socrates.focus.data.CircleSummaryDto
import com.socrates.focus.data.InstalledApp
import com.socrates.focus.data.SessionEntity
import com.socrates.focus.data.SyncMeta
import com.socrates.focus.data.SyncOutcome
import com.socrates.focus.domain.*
import com.socrates.focus.service.FocusNotifications
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class Page { HOME, FOCUS, CIRCLE, RECAP, SETTINGS, RESULT, PREMIUM }

data class FocusUiState(
    val profile: Profile? = null,
    val sessions: List<SessionEntity>? = null,
    val syncMeta: SyncMeta = SyncMeta(),
    val installedApps: List<InstalledApp> = emptyList(),
    val circle: CircleSummaryDto? = null,
    val page: Page = Page.HOME,
    val message: String? = null,
    val busy: Boolean = false,
    val syncing: Boolean = false
) {
    val unfinished: SessionEntity? get() = sessions?.firstOrNull {
        it.state == SessionStatus.RUNNING || it.state == SessionStatus.REFLECTION
    }
}

class FocusViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as SocratesApplication).container
    private val dao = container.sessions
    private val page = MutableStateFlow(Page.HOME)
    private val message = MutableStateFlow<String?>(null)
    private val working = MutableStateFlow(false)
    private val syncing = MutableStateFlow(false)
    private val installedApps = MutableStateFlow<List<InstalledApp>>(emptyList())
    private val circle = MutableStateFlow<CircleSummaryDto?>(null)
    private val operations = Mutex()

    init {
        viewModelScope.launch {
            installedApps.value = runCatching { container.installedApps.loadApps() }.getOrDefault(emptyList())
        }
        refreshCircle()
    }

    private val localData = combine(
        container.profiles.profile,
        dao.observeAll(),
        container.profiles.syncMeta,
        installedApps,
        circle
    ) { profile, sessions, meta, apps, studyCircle ->
        LocalSnapshot(profile, sessions, meta, apps, studyCircle)
    }

    private val uiFlags = combine(page, message, working, syncing) { currentPage, notice, busy, isSyncing ->
         UiFlags(currentPage, notice, busy, isSyncing)
    }

    val ui: StateFlow<FocusUiState> = combine(localData, uiFlags) { local, flags ->
        FocusUiState(
            profile = local.profile,
            sessions = local.sessions,
            syncMeta = local.meta,
            installedApps = local.apps,
            circle = local.circle,
            page = flags.page,
            message = flags.message,
            busy = flags.busy,
            syncing = flags.syncing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FocusUiState())

    private data class LocalSnapshot(
        val profile: Profile,
        val sessions: List<SessionEntity>,
        val meta: SyncMeta,
        val apps: List<InstalledApp>,
        val circle: CircleSummaryDto?
    )

    private data class UiFlags(
        val page: Page,
        val message: String?,
        val busy: Boolean,
        val syncing: Boolean
    )

    private fun action(triggerCloudSync: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            var succeeded = false
            operations.withLock {
                working.value = true
                try {
                    block()
                    succeeded = true
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    message.value = "Κάτι πήγε στραβά. Δοκίμασε ξανά."
                } finally {
                    working.value = false
                }
            }
            if (succeeded && triggerCloudSync) {
                syncInBackground()
            }
        }
    }

    private fun syncInBackground() {
        viewModelScope.launch {
            syncing.value = true
            try {
                container.sync.syncNow()
            } finally {
                syncing.value = false
            }
        }
    }

    fun syncNowManual() {
        if (syncing.value) return
        viewModelScope.launch {
            syncing.value = true
            try {
                when (val outcome = container.sync.syncNow()) {
                    is SyncOutcome.Success -> {
                        message.value = "Συγχρονίστηκαν προφίλ & ${outcome.syncedSessions} συνεδρίες."
                    }
                    is SyncOutcome.Offline -> {
                        val url = container.profiles.syncMeta.first().apiBaseUrl
                        message.value = "Offline ($url) · Τα δεδομένα παραμένουν ασφαλή τοπικά."
                    }
                }
            } finally {
                syncing.value = false
            }
        }
    }

    fun updateApiBaseUrl(url: String) = action(triggerCloudSync = true) {
        container.profiles.saveApiBaseUrl(url)
        message.value = "Ενημερώθηκε η διεύθυνση του server."
    }

    fun refreshCircle() {
        viewModelScope.launch {
            syncing.value = true
            try {
                container.sync.fetchCircle().onSuccess { circle.value = it }
            } finally {
                syncing.value = false
            }
        }
    }

    fun createCircle(name: String, displayName: String) = action {
        container.sync.createCircle(name, displayName)
            .onSuccess {
                circle.value = it
                message.value = "Δημιουργήθηκε η παρέα «${it.name}» (${it.inviteCode})."
            }
            .onFailure { message.value = it.message ?: "Δεν ήταν δυνατή η σύνδεση με τον server." }
    }

    fun joinCircle(code: String, displayName: String) = action {
        container.sync.joinCircle(code, displayName)
            .onSuccess {
                circle.value = it
                message.value = "Μπήκες στην παρέα «${it.name}»!"
            }
            .onFailure { message.value = it.message ?: "Αδυναμία εισόδου στην παρέα." }
    }

    fun leaveCircle() = action {
        container.sync.leaveCircle()
            .onSuccess {
                circle.value = null
                message.value = "Αποχώρησες από την παρέα."
            }
            .onFailure { message.value = "Δεν ήταν δυνατή η αποχώρηση (offline)." }
    }

    fun cheerFriend(toUserId: String, kind: String) {
        viewModelScope.launch {
            container.sync.sendCheer(toUserId, kind)
                .onSuccess {
                    message.value = when (kind) {
                        "NUDGE" -> "Στάλθηκε σκούντημα «Ξεκινάμε;»!"
                        "APPLAUD" -> "Στάλθηκε «Μπράβο!»"
                        else -> "Στάλθηκε «Μαζί σου!»"
                    }
                    refreshCircle()
                }
                .onFailure { message.value = it.message ?: "Δεν στάλθηκε η εμψύχωση." }
        }
    }

    fun navigate(destination: Page) { page.value = destination }
    fun dismissMessage() { message.value = null }

    fun saveProfile(profile: Profile) = action(triggerCloudSync = true) {
        container.profiles.save(profile)
        page.value = Page.HOME
    }

    fun setPreview(enabled: Boolean) = action(triggerCloudSync = true) {
        val current = container.profiles.profile.first()
        container.profiles.save(current.copy(premiumPreview = enabled))
    }

    fun setDarkMode(enabled: Boolean) = action(triggerCloudSync = true) {
        val current = container.profiles.profile.first()
        container.profiles.save(current.copy(darkMode = enabled))
    }

    fun addDistraction(name: String) = action(triggerCloudSync = true) {
        val current = container.profiles.profile.first()
        val updated = DistractionNames.add(current.distractions, name)
        if (updated != current.distractions) container.profiles.save(current.copy(distractions = updated))
    }

    fun removeDistraction(name: String) = action(triggerCloudSync = true) {
        val current = container.profiles.profile.first()
        val matchingPkg = installedApps.value
            .firstOrNull { it.label.equals(name, ignoreCase = true) }
            ?.packageName
        container.profiles.save(
            current.copy(
                distractions = current.distractions - name,
                blockedPackages = if (matchingPkg != null) current.blockedPackages - matchingPkg else current.blockedPackages
            )
        )
    }

    fun toggleInstalledApp(app: InstalledApp) = action(triggerCloudSync = true) {
        val current = container.profiles.profile.first()
        val isBlocked = app.packageName in current.blockedPackages
        val nextPackages = if (isBlocked) {
            current.blockedPackages - app.packageName
        } else {
            if (current.blockedPackages.size >= DistractionNames.MAX_NAMES) return@action
            current.blockedPackages + app.packageName
        }
        val nextNames = if (isBlocked) {
            current.distractions.filterNot { it.equals(app.label, ignoreCase = true) }.toSet()
        } else {
            DistractionNames.add(current.distractions, app.label)
        }
        container.profiles.save(
            current.copy(
                distractions = nextNames,
                blockedPackages = nextPackages
            )
        )
    }

    fun start(technique: Technique, commitment: String = "") = action {
        if (dao.unfinished() != null) return@action
        val profile = container.profiles.profile.first()
        if (technique !in listOf(Technique.BASIC, Technique.BREAK) && !profile.premiumPreview) {
            return@action
        }
        val recent = ui.value.sessions.orEmpty().mapNotNull { session ->
            session.reason?.let { name -> Reason.entries.find { it.name == name } }
        }.take(5)
        val plan = FocusPolicy.plan(technique, profile, recent)
        val startedAt = System.currentTimeMillis()
        val entity = SessionEntity(
            technique = technique.name,
            startedAt = startedAt,
            targetSeconds = plan.seconds
        )
        val id = dao.insert(entity)
        FocusNotifications.startTimerService(getApplication(), entity.copy(id = id))
        page.value = Page.HOME
        if (technique != Technique.BREAK && circle.value != null) {
            viewModelScope.launch {
                container.sync.updateCircleStatus("FOCUSING", commitment)?.let { circle.value = it }
            }
        }
    }

    fun finish(session: SessionEntity, requestedComplete: Boolean = false) = action {
        val outcome = SessionLifecycle.finish(
            session.mode, session.startedAt, System.currentTimeMillis(),
            session.targetSeconds, requestedComplete
        )
        val updated = dao.end(session.id, outcome.status.name, outcome.endedAtMillis, outcome.elapsedSeconds)
        if (updated > 0) {
            FocusNotifications.stopTimerService(getApplication())
            page.value = if (outcome.status == SessionStatus.COMPLETED) Page.RESULT else Page.HOME
            if (outcome.status == SessionStatus.COMPLETED || outcome.status == SessionStatus.INTERRUPTED) {
                syncInBackground()
            }
            if (session.mode != Technique.BREAK && circle.value != null) {
                val nextMemberStatus = if (outcome.status == SessionStatus.COMPLETED) "COMPLETED" else "STOPPED_EARLY"
                viewModelScope.launch {
                    container.sync.updateCircleStatus(nextMemberStatus, null)?.let { circle.value = it }
                }
            }
        }
    }

    fun reflect(session: SessionEntity, reason: Reason) = saveReflection(session, reason)
    fun skipReflection(session: SessionEntity) = saveReflection(session, null)

    private fun saveReflection(session: SessionEntity, reason: Reason?) = action(triggerCloudSync = true) {
        if (dao.reflect(session.id, reason?.name) > 0) {
            message.value = when (reason) {
                Reason.BOREDOM -> "Σωκράτης · Ένα μικρότερο βήμα μπορεί να σε βοηθήσει."
                Reason.ANXIETY -> "Σωκράτης · Δώσε λίγο χώρο στον εαυτό σου πριν επιστρέψεις."
                Reason.NOTIFICATION -> "Σωκράτης · Δοκίμασε να ετοιμάσεις τον χώρο σου πριν αρχίσεις."
                Reason.OTHER -> "Σωκράτης · Κάθε παρατήρηση είναι ένα χρήσιμο μάθημα."
                null -> "Το session αποθηκεύτηκε χωρίς λόγο διακοπής."
            }
            page.value = Page.HOME
        }
    }
}
