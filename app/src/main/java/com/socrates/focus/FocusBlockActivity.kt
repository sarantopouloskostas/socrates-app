package com.socrates.focus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.socrates.focus.domain.BlockPolicy
import com.socrates.focus.domain.SessionLifecycle
import com.socrates.focus.domain.SessionStatus
import com.socrates.focus.service.AppBlocker
import com.socrates.focus.service.FocusNotifications
import com.socrates.focus.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Socratic Cognitive Friction screen:
 * Introduces a calm 5-second pause with a Socratic question when opening a restricted app,
 * offering instant return to focus or a conscious 2-minute guilt-free pass once the pause ends.
 */
class FocusBlockActivity : ComponentActivity() {
    private var blockedPackage by mutableStateOf("")
    private var appLabel by mutableStateOf("Αυτή η εφαρμογή")
    private var displaySeconds by mutableIntStateOf(0)
    private var countUp by mutableStateOf(false)
    private var openTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        readExtras(intent)
        val container = (application as SocratesApplication).container

        setContent {
            val profile by container.profiles.profile.collectAsStateWithLifecycle(initialValue = null)
            val darkTheme = profile?.darkMode ?: isSystemInDarkTheme()

            LaunchedEffect(darkTheme) {
                if (darkTheme) {
                    val night = 0xff0b1320.toInt()
                    enableEdgeToEdge(SystemBarStyle.dark(night), SystemBarStyle.dark(night))
                } else {
                    val cream = 0xfff7f4ed.toInt()
                    enableEdgeToEdge(SystemBarStyle.light(cream, cream), SystemBarStyle.light(cream, cream))
                }
            }

            // 5-second Socratic breathing pause each time the shield opens
            var pauseLeft by remember(openTrigger) { mutableIntStateOf(BlockPolicy.SOCRATIC_PAUSE_SECONDS) }
            LaunchedEffect(openTrigger) {
                pauseLeft = BlockPolicy.SOCRATIC_PAUSE_SECONDS
                while (pauseLeft > 0) {
                    delay(1_000L)
                    pauseLeft--
                }
            }
            val pauseProgress by animateFloatAsState(
                targetValue = (BlockPolicy.SOCRATIC_PAUSE_SECONDS - pauseLeft).toFloat() /
                    BlockPolicy.SOCRATIC_PAUSE_SECONDS.toFloat(),
                animationSpec = tween(450),
                label = "socraticPause"
            )
            val question = remember(appLabel, openTrigger) {
                BlockPolicy.socraticQuestion(appLabel, seed = openTrigger + appLabel.length)
            }

            BackHandler(enabled = true) { returnToFocusSession() }

            SocratesTheme(darkTheme = darkTheme) {
                val c = Palette
                Scaffold(containerColor = c.bg) { padding ->
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        BrandHeader()

                        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                            Heading("Μια στιγμή πριν το $appLabel")

                            // Socratic Question Card
                            DailyCoachCard(question)

                            Panel {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        if (countUp) "Χρόνος σε εξέλιξη" else "Απομένουν στη συνεδρία",
                                        color = c.muted,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        String.format(Locale.US, "%02d:%02d", displaySeconds / 60, displaySeconds % 60),
                                        fontFamily = FontFamily.Serif,
                                        fontSize = 22.sp,
                                        color = c.brandInk,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (pauseLeft > 0) {
                                    LinearProgressIndicator(
                                        progress = { pauseProgress },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(c.pale),
                                        color = c.primary,
                                        trackColor = c.pale
                                    )
                                    Text(
                                        "Πάρε μία ήρεμη ανάσα · ${pauseLeft}″",
                                        color = c.muted,
                                        fontSize = 13.sp
                                    )
                                } else {
                                    Text(
                                        "Η παύση ολοκληρώθηκε. Διάλεξε συνειδητά:",
                                        color = c.muted,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PrimaryButton("Επιστροφή στη συνεδρία") {
                                returnToFocusSession()
                            }

                            AnimatedVisibility(visible = pauseLeft == 0, enter = fadeIn(tween(220))) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    SecondaryButton(
                                        text = "Χρειάζομαι 2 λεπτά συνειδητά",
                                        onClick = {
                                            AppBlocker.grantConsciousPass(blockedPackage)
                                            finish()
                                        }
                                    )
                                    TextButton(
                                        onClick = { endSessionAndReflect() },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Διακοπή συνεδρίας & καταγραφή λόγου", color = c.muted, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readExtras(intent)
    }

    private fun readExtras(intent: Intent?) {
        blockedPackage = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        appLabel = intent?.getStringExtra(EXTRA_APP_LABEL)?.takeIf { it.isNotBlank() } ?: "Αυτή η εφαρμογή"
        displaySeconds = intent?.getIntExtra(EXTRA_DISPLAY_SECONDS, 0) ?: 0
        countUp = intent?.getBooleanExtra(EXTRA_COUNT_UP, false) ?: false
        openTrigger++
    }

    private fun returnToFocusSession() {
        val openSocrates = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(FocusNotifications.EXTRA_OPEN_PAGE, Page.HOME.name)
        }
        startActivity(openSocrates)
        finish()
    }

    private fun endSessionAndReflect() {
        val container = (application as SocratesApplication).container
        lifecycleScope.launch {
            val active = container.sessions.unfinished()
            if (active != null && active.state == SessionStatus.RUNNING) {
                val outcome = SessionLifecycle.finish(
                    active.mode, active.startedAt, System.currentTimeMillis(),
                    active.targetSeconds, requestedComplete = false
                )
                container.sessions.end(active.id, outcome.status.name, outcome.endedAtMillis, outcome.elapsedSeconds)
                AppBlocker.clearConsciousPasses()
                FocusNotifications.stopTimerService(this@FocusBlockActivity)
            }
            returnToFocusSession()
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "blocked_package"
        const val EXTRA_APP_LABEL = "blocked_app_label"
        const val EXTRA_DISPLAY_SECONDS = "display_seconds"
        const val EXTRA_COUNT_UP = "count_up"
    }
}
