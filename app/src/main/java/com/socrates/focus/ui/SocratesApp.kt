package com.socrates.focus.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.*
import com.socrates.focus.data.InstalledApp
import com.socrates.focus.data.SessionEntity
import com.socrates.focus.domain.*
import com.socrates.focus.service.FocusNotifications

@Composable
fun SocratesApp(state: FocusUiState, model: FocusViewModel) {
    CompositionLocalProvider(LocalActionBusy provides state.busy) {
        SocratesContent(state, model)
    }
}

private enum class ScreenSlot { LOADING, WELCOME, ONBOARDING, RUNNING, REFLECTION, TAB }

@Composable
private fun SocratesContent(state: FocusUiState, model: FocusViewModel) {
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val active = state.unfinished
    val profile = state.profile
    val ready = profile != null && state.sessions != null
    var onboardingStarted by rememberSaveable { mutableStateOf(false) }
    var notificationAsked by rememberSaveable { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(ready, profile?.onboarded, active?.id, active?.state) {
        if (ready && profile?.onboarded == true && !notificationAsked &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !FocusNotifications.canPostNotifications(context)
        ) {
            notificationAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (active?.state == SessionStatus.RUNNING) {
            FocusNotifications.startTimerService(context, active)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            model.dismissMessage()
        }
    }
    val reflecting = active?.state == SessionStatus.REFLECTION
    BackHandler(enabled = active?.state != SessionStatus.RUNNING &&
        (reflecting || state.page != Page.HOME || (profile?.onboarded == false && onboardingStarted))) {
        if (reflecting) {
            model.skipReflection(active)
        } else if (profile?.onboarded == false && onboardingStarted) {
            onboardingStarted = false
        } else {
            model.navigate(if (state.page == Page.PREMIUM) Page.FOCUS else Page.HOME)
        }
    }
    val showNav = ready && profile?.onboarded == true && active == null &&
        state.page in listOf(Page.HOME, Page.FOCUS, Page.CIRCLE, Page.RECAP, Page.SETTINGS)

    val slot = when {
        !ready -> ScreenSlot.LOADING
        !profile!!.onboarded && !onboardingStarted -> ScreenSlot.WELCOME
        !profile.onboarded -> ScreenSlot.ONBOARDING
        active?.state == SessionStatus.RUNNING -> ScreenSlot.RUNNING
        active?.state == SessionStatus.REFLECTION -> ScreenSlot.REFLECTION
        else -> ScreenSlot.TAB
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Cream,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (showNav) BottomBar(state.page, model::navigate)
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                AnimatedContent(
                targetState = slot to state.page,
                transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(120)) },
                label = "screenTransition"
            ) { (currentSlot, currentPage) ->
                when (currentSlot) {
                    ScreenSlot.LOADING -> LoadingSkeletonScreen()
                    ScreenSlot.WELCOME -> WelcomeScreen { onboardingStarted = true }
                    ScreenSlot.ONBOARDING -> ProfileEditor(profile!!, onboarding = true) {
                        model.saveProfile(it.copy(onboarded = true))
                    }
                    ScreenSlot.RUNNING -> {
                        val running = active ?: return@AnimatedContent
                        SessionScreen(
                            session = running,
                            distractions = profile!!.distractions,
                            blockedPackages = profile.blockedPackages,
                            onStop = { model.finish(running) },
                            onComplete = { model.finish(running, requestedComplete = true) }
                        )
                    }
                    ScreenSlot.REFLECTION -> {
                        val paused = active ?: return@AnimatedContent
                        ReflectionScreen(
                            paused,
                            onReason = { model.reflect(paused, it) },
                            onSkip = { model.skipReflection(paused) }
                        )
                    }
                    ScreenSlot.TAB -> {
                        val p = profile ?: return@AnimatedContent
                        when (currentPage) {
                            Page.HOME -> DashboardScreen(
                                profile = p,
                                sessions = state.sessions.orEmpty(),
                                onFocus = { model.navigate(Page.FOCUS) },
                                onRecap = { model.navigate(Page.RECAP) }
                            )
                            Page.FOCUS -> FocusSetupScreen(
                                profile = p,
                                sessions = state.sessions.orEmpty(),
                                installedApps = state.installedApps,
                                start = model::start,
                                premium = { model.navigate(Page.PREMIUM) },
                                onToggleApp = model::toggleInstalledApp,
                                addDistraction = model::addDistraction,
                                removeDistraction = model::removeDistraction
                            )
                            Page.CIRCLE -> CircleScreen(
                                circle = state.circle,
                                loading = state.syncing,
                                onRefresh = model::refreshCircle,
                                onCreate = model::createCircle,
                                onJoin = model::joinCircle,
                                onCheer = model::cheerFriend,
                                onLeave = model::leaveCircle
                            )
                            Page.RECAP -> RecapScreen(state.sessions.orEmpty(), p.premiumPreview)
                            Page.SETTINGS -> SettingsScreen(
                                profile = p,
                                syncMeta = state.syncMeta,
                                syncing = state.syncing,
                                save = model::saveProfile,
                                preview = model::setPreview,
                                darkMode = model::setDarkMode,
                                onSyncNow = model::syncNowManual,
                                onSaveApiUrl = model::updateApiBaseUrl
                            )
                            Page.PREMIUM -> PremiumScreen(
                                onEnable = { model.setPreview(true); model.navigate(Page.FOCUS) },
                                onBack = { model.navigate(Page.FOCUS) }
                            )
                            Page.RESULT -> ResultScreen(
                                session = state.sessions.orEmpty().firstOrNull { it.state == SessionStatus.COMPLETED },
                                onHome = { model.navigate(Page.HOME) },
                                onBreak = { model.start(Technique.BREAK) }
                            )
                        }
                    }
                }
            }
        }
        }
        // Anchored flush to y = 0 at the very top edge of the screen (across the status bar)
        if (ready) {
            val isDark = Palette.isDark
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            LampPullCord(
                isDark = isDark,
                topInset = topInset,
                onToggle = { model.setDarkMode(!isDark) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 10.dp)
            )
        }
    }
}

@Composable
fun ScrollPage(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        content = content
    )
}

@Composable
private fun BottomBar(page: Page, navigate: (Page) -> Unit) {
    val c = Palette
    Column(Modifier.fillMaxWidth().background(c.surface)) {
        HorizontalDivider(color = c.line, thickness = 1.dp)
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf(
                Page.HOME to "Σήμερα",
                Page.FOCUS to "Εστίαση",
                Page.CIRCLE to "Παρέα",
                Page.RECAP to "Πρόοδος",
                Page.SETTINGS to "Ρυθμίσεις"
            ).forEach { (destination, label) ->
                val selected = page == destination
                val pillBg by animateColorAsState(
                    if (selected) c.pale else Color.Transparent, tween(160), label = "navPill"
                )
                val fg by animateColorAsState(
                    if (selected) c.brandInk else c.muted, tween(160), label = "navFg"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(pillBg)
                        .selectable(selected = selected, role = Role.Tab) { navigate(destination) }
                        .padding(vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavigationGlyph(destination, fg, Modifier.size(22.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = fg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

fun techniqueLabel(technique: Technique): String = when (technique) {
    Technique.BASIC -> "Βασική"
    Technique.POMODORO -> "Pomodoro"
    Technique.DEEP -> "Deep Work"
    Technique.FLOWTIME -> "Flowtime"
    Technique.BREAK -> "Διάλειμμα"
}

@Composable
private fun FocusSetupScreen(
    profile: Profile,
    sessions: List<SessionEntity>,
    installedApps: List<InstalledApp>,
    start: (Technique, String) -> Unit,
    premium: () -> Unit,
    onToggleApp: (InstalledApp) -> Unit,
    addDistraction: (String) -> Unit,
    removeDistraction: (String) -> Unit
) {
    val c = Palette
    var selectedName by rememberSaveable { mutableStateOf(Technique.BASIC.name) }
    var commitment by rememberSaveable { mutableStateOf("") }
    val selected = Technique.valueOf(selectedName)
    LaunchedEffect(profile.premiumPreview) {
        if (!profile.premiumPreview) selectedName = Technique.BASIC.name
    }
    val reasons = sessions.mapNotNull { it.reason?.let { name -> Reason.entries.find { r -> r.name == name } } }
    val plan = FocusPolicy.plan(selected, profile, reasons)
    val ctaLabel = if (selected == Technique.FLOWTIME) {
        "Έναρξη Flowtime"
    } else {
        "Έναρξη ${plan.seconds / 60}′ · ${techniqueLabel(selected)}"
    }

    ScrollPage {
        Heading("Ξεκίνα συνεδρία εστίασης")

        // Grouped cleanly by spacing — no nested outer Panel box around the 2×2 cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Ρυθμός συνεδρίας")
            listOf(
                listOf(Technique.BASIC, Technique.POMODORO),
                listOf(Technique.DEEP, Technique.FLOWTIME)
            ).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { item ->
                        val locked = item != Technique.BASIC && !profile.premiumPreview
                        val isSelected = selected == item
                        val duration = FocusPolicy.plan(item, profile, reasons).seconds / 60
                        val detail = when {
                            locked -> "Ξεκλείδωμα Premium"
                            item == Technique.FLOWTIME -> "Ανοδική μέτρηση"
                            else -> "$duration λεπτά"
                        }
                        val cardBg by animateColorAsState(
                            if (isSelected) c.pale else c.surface, tween(150), label = "techBg"
                        )
                        val borderCol by animateColorAsState(
                            if (isSelected) c.primary else c.line, tween(150), label = "techBorder"
                        )
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardBg)
                                .border(if (isSelected) 2.dp else 1.dp, borderCol, RoundedCornerShape(16.dp))
                                .selectable(selected = isSelected, role = Role.RadioButton) {
                                    if (locked) premium() else selectedName = item.name
                                }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                techniqueLabel(item),
                                color = c.ink,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp
                            )
                            Text(detail, color = c.muted, fontSize = 13.sp)
                        }
                    }
                }
            }
            if (selected == Technique.POMODORO) {
                Text(
                    "Ακολουθεί προαιρετικό διάλειμμα 5 λεπτών μετά τη λήξη.",
                    color = c.muted,
                    fontSize = 13.sp
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle("Δέσμευση αυτού του session")
            OutlinedTextField(
                value = commitment,
                onValueChange = { if (it.length <= 80) commitment = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("π.χ. Τελειώνω το κεφάλαιο 3 (προαιρετικό)") },
                singleLine = true
            )
        }

        DistractionEditor(
            names = profile.distractions,
            blockedPackages = profile.blockedPackages,
            installedApps = installedApps,
            onToggleApp = onToggleApp,
            onAddCustom = addDistraction,
            onRemoveCustom = removeDistraction
        )

        DailyCoachCard(
            if (profile.premiumPreview) plan.suggestion
            else "Όρισε ένα συγκεκριμένο βήμα για τα επόμενα 25 λεπτά."
        )

        PrimaryButton(ctaLabel, { start(selected, commitment) })
    }
}
