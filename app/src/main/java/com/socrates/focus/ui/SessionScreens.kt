package com.socrates.focus.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.socrates.focus.data.SessionEntity
import com.socrates.focus.domain.*
import com.socrates.focus.service.AppBlocker
import kotlinx.coroutines.delay
import java.util.Locale

private fun clockText(seconds: Int): String =
    String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)

@Composable
fun FocusClock(seconds: Int, countUp: Boolean, progress: Float) {
    val c = Palette
    Box(
        Modifier.size(236.dp).clip(CircleShape).background(c.surface),
        contentAlignment = Alignment.Center
    ) {
        if (countUp) {
            Box(Modifier.fillMaxSize().border(4.dp, c.line, CircleShape))
        } else {
            CircularProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxSize(),
                color = c.ring,
                trackColor = c.line,
                strokeWidth = 8.dp,
                strokeCap = StrokeCap.Round
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                if (countUp) "Χρόνος σε εξέλιξη" else "Απομένουν",
                color = c.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(clockText(seconds), fontFamily = FontFamily.Serif, fontSize = 48.sp, color = c.brandInk)
        }
    }
}

@Composable
fun SessionScreen(
    session: SessionEntity,
    distractions: Set<String>,
    blockedPackages: Set<String>,
    onStop: () -> Unit,
    onComplete: () -> Unit
) {
    val c = Palette
    val context = LocalContext.current
    val blockingActive = remember(blockedPackages) {
        blockedPackages.isNotEmpty() && AppBlocker.checkPermissions(context).allGranted
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val complete by rememberUpdatedState(onComplete)
    var now by remember(session.id) { mutableLongStateOf(System.currentTimeMillis()) }
    val countUp = session.mode == Technique.FLOWTIME
    val elapsed = FocusPolicy.elapsedSeconds(session.startedAt, now, session.targetSeconds, countUp)
    val progress by animateFloatAsState(
        targetValue = if (countUp) 0f else (elapsed.toFloat() / session.targetSeconds.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(600), label = "Πρόοδος session"
    )
    LaunchedEffect(session.id, lifecycleOwner) {
        var completionSent = false
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = System.currentTimeMillis()
                if (!countUp && now - session.startedAt >= session.targetSeconds * 1000L) {
                    if (!completionSent) {
                        completionSent = true
                        complete()
                    }
                    break
                }
                delay(250)
            }
        }
    }
    ScrollPage {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading(if (session.mode == Technique.BREAK) "Διάλειμμα 5 λεπτών" else "Εστίαση · ${techniqueLabel(session.mode)}")
            Text(
                if (session.mode == Technique.BREAK) "Ξεκούρασε το βλέμμα σου μακριά από την οθόνη."
                else "Το χρονόμετρο συνεχίζει κανονικά και με κλειστή οθόνη.",
                color = c.muted,
                fontSize = 14.sp
            )
        }

        Box(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            FocusClock(
                seconds = if (countUp) elapsed else (session.targetSeconds - elapsed).coerceAtLeast(0),
                countUp = countUp, progress = progress
            )
        }

        if (session.mode != Technique.BREAK && distractions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (blockingActive) "Μπλοκάρισμα ενεργό τώρα" else "Υπενθύμιση εστίασης (χωρίς άδεια μπλοκαρίσματος)",
                    color = if (blockingActive) c.primary else c.muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    distractions.sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString(" · "),
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val expired = !countUp && elapsed >= session.targetSeconds
            if (countUp || expired) {
                PrimaryButton("Ολοκλήρωση συνεδρίας", onComplete)
            }
            if (!expired) {
                SecondaryButton(
                    if (session.mode == Technique.BREAK) "Τέλος διαλείμματος" else "Διακοπή συνεδρίας",
                    onStop
                )
            }
        }
    }
}

@Composable
fun ReflectionScreen(session: SessionEntity, onReason: (Reason) -> Unit, onSkip: () -> Unit) {
    val c = Palette
    val busy = LocalActionBusy.current
    var tappedReason by remember { mutableStateOf<Reason?>(null) }

    ScrollPage {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Heading("Τι διέκοψε τη συγκέντρωσή σου;")
            Text(
                "Εστίασες για ${clockText(session.elapsedSeconds)}. Η απάντηση προσαρμόζει το επόμενο session.",
                color = c.muted,
                fontSize = 15.sp
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Reason.BOREDOM to "Βαρεμάρα ή έλλειψη ενδιαφέροντος",
                Reason.ANXIETY to "Άγχος ή πίεση με το αντικείμενο",
                Reason.NOTIFICATION to "Ειδοποίηση ή εξωτερική ενόχληση",
                Reason.OTHER to "Κάτι άλλο"
            ).forEach { (reason, label) ->
                val isPending = busy && tappedReason == reason
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isPending) c.pale else c.surface)
                        .border(1.dp, if (isPending) c.primary else c.line, RoundedCornerShape(16.dp))
                        .clickable(enabled = !busy, role = Role.Button) {
                            tappedReason = reason
                            onReason(reason)
                        }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    if (isPending) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = c.primary, strokeWidth = 2.dp)
                    } else {
                        InlineIcon(IconKind.ARROW_RIGHT, c.muted, Modifier.size(18.dp))
                    }
                }
            }
        }

        TextButton(
            onClick = { tappedReason = null; onSkip() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (busy && tappedReason == null) "Αποθήκευση…" else "Παράλειψη αυτού του βήματος", color = c.muted)
        }
    }
}

@Composable
fun ResultScreen(session: SessionEntity?, onHome: () -> Unit, onBreak: () -> Unit) {
    val c = Palette
    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val checkScale by animateFloatAsState(
        targetValue = if (appeared) 1f else 0.6f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "checkScale"
    )
    val mins = (session?.elapsedSeconds ?: 0) / 60
    val headline = if (mins >= 1) "Ολοκλήρωσες $mins λεπτά εστίασης" else "Η συνεδρία ολοκληρώθηκε"

    ScrollPage {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier.size(44.dp).scale(checkScale).clip(CircleShape).background(c.dayDoneBg),
                contentAlignment = Alignment.Center
            ) {
                InlineIcon(IconKind.CHECK, c.dayDoneFg, Modifier.size(22.dp))
            }
            Text(
                session?.let { techniqueLabel(it.mode) } ?: "Συνεδρία",
                color = c.muted,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Heading(headline)

        if (session != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(clockText(session.elapsedSeconds), fontFamily = FontFamily.Serif, fontSize = 42.sp, color = c.brandInk)
                Text("Καταγράφηκε στο εβδομαδιαίο ιστορικό σου.", color = c.muted, fontSize = 14.sp)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (session?.mode == Technique.POMODORO) {
                PrimaryButton("Έναρξη διαλείμματος 5′", onBreak)
                SecondaryButton("Επιστροφή στη σημερινή πρόοδο", onHome)
            } else {
                PrimaryButton("Επιστροφή στη σημερινή πρόοδο", onHome)
            }
        }
    }
}
