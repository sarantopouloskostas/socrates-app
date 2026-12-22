package com.socrates.focus.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.data.SessionEntity
import com.socrates.focus.domain.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: Profile,
    sessions: List<SessionEntity>,
    onFocus: () -> Unit,
    onRecap: () -> Unit
) {
    val today = LocalDate.now()
    val zone = ZoneId.systemDefault()
    val finished = sessions.filter {
        it.mode != Technique.BREAK && it.elapsedSeconds > 0 &&
            it.state in listOf(SessionStatus.COMPLETED, SessionStatus.INTERRUPTED)
    }
    val secondsByDay = finished.groupBy {
        Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate()
    }.mapValues { (_, entries) -> entries.sumOf { it.elapsedSeconds.toLong() } }
    val minutes = (secondsByDay[today] ?: 0L) / 60
    val remaining = (profile.dailyMinutes - minutes).coerceAtLeast(0L)
    val progress by animateFloatAsState(
        targetValue = ((secondsByDay[today] ?: 0L).toFloat() /
            (profile.dailyMinutes.coerceAtLeast(1) * 60)).coerceIn(0f, 1f),
        animationSpec = tween(550), label = "Ημερήσια πρόοδος"
    )
    var cursor = if (today in secondsByDay) today else today.minusDays(1)
    var streak = 0
    while (cursor in secondsByDay) {
        streak++
        cursor = cursor.minusDays(1)
    }
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val reasons = sessions.mapNotNull { it.reason?.let { name -> Reason.entries.find { r -> r.name == name } } }
    val consecutiveCompleted = finished.takeWhile { it.state == SessionStatus.COMPLETED }.size
    val completedTotal = finished.count { it.state == SessionStatus.COMPLETED }
    val completionPct = if (finished.isNotEmpty()) (completedTotal * 100) / finished.size else 0
    val avgMins = if (finished.isNotEmpty()) (finished.sumOf { it.elapsedSeconds } / finished.size) / 60 else 0
    val advice = when {
        profile.premiumPreview && consecutiveCompleted >= 3 ->
            "Ολοκλήρωσες $consecutiveCompleted συνεχόμενα sessions — δοκιμάζουμε +5′ στο επόμενο για να ανεβάσεις αντοχή."
        profile.premiumPreview && finished.size >= 3 && completionPct < 50 && avgMins >= 5 ->
            "Ο μέσος χρόνος σου είναι ${avgMins}′ ($completionPct% ολοκλήρωση) — ξεκίνα με μικρότερο session για σταθερό ρυθμό."
        profile.premiumPreview ->
            FocusPolicy.plan(Technique.POMODORO, profile, reasons).suggestion
        else -> "Διάλεξε ένα συγκεκριμένο βήμα πριν πατήσεις έναρξη."
    }

    val headline = when {
        minutes == 0L -> "Ξεκίνα τα πρώτα σου 25 λεπτά"
        remaining > 0L -> "Απομένουν $remaining′ για τον στόχο σου"
        else -> "Πέτυχες τον στόχο των ${profile.dailyMinutes}′"
    }

    val c = Palette
    ScrollPage {
        BrandHeader()
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("el-GR"))),
                color = c.muted,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Heading(headline)
        }

        // Hero product block: zero filler badges, solid backdrop, clear hierarchy & primary CTA
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
            FocusBackdrop(Modifier.matchParentSize())
            Column(
                Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Box(Modifier.size(124.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxSize(),
                            color = c.ring,
                            trackColor = c.heroTrack,
                            strokeWidth = 8.dp,
                            strokeCap = StrokeCap.Round
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                "$minutes′",
                                fontFamily = FontFamily.Serif,
                                fontSize = 32.sp,
                                color = c.onHero,
                                fontWeight = FontWeight.Medium
                            )
                            Text("από ${profile.dailyMinutes}′", fontSize = 13.sp, color = c.onHeroMuted)
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (remaining > 0L) "$remaining′ ακόμη σήμερα" else "Στόχος ολοκληρώθηκε",
                            color = c.onHero,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (streak > 0) "$streak ${if (streak == 1) "ημέρα" else "ημέρες"} σερί"
                            else "Χωρίς ενεργό σερί ακόμη",
                            color = if (streak > 0) c.amber else c.onHeroMuted,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                PrimaryButton("Έναρξη εστίασης", onFocus)
            }
        }

        DailyCoachCard(advice)

        // Grouped with spacing instead of heavy card border
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionTitle("Τελευταίες 7 ημέρες")
                TextButton(onClick = onRecap) {
                    Text("Ανασκόπηση", color = c.primary, fontWeight = FontWeight.SemiBold)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val labels = listOf("Δ", "Τ", "Τ", "Π", "Π", "Σ", "Κ")
                (0..6).forEach { index ->
                    val day = monday.plusDays(index.toLong())
                    val hasFocus = day in secondsByDay
                    val circleBg by animateColorAsState(
                        if (hasFocus) c.dayDoneBg else c.pale, tween(200), label = "dayBg"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(labels[index], color = c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(circleBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (hasFocus) {
                                InlineIcon(IconKind.CHECK, c.dayDoneFg, Modifier.size(16.dp))
                            } else {
                                Text(
                                    day.dayOfMonth.toString(),
                                    color = c.muted,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DailyCoachCard(advice: String) {
    val c = Palette
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.coachBg)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(c.avatarBg),
            contentAlignment = Alignment.BottomCenter
        ) {
            SocratesPortrait(Modifier.width(48.dp).height(55.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("Σωκράτης", color = c.brandInk, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(advice, color = c.ink, fontSize = 15.sp, lineHeight = 21.sp)
        }
    }
}
