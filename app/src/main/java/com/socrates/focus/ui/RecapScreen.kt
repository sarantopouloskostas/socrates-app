package com.socrates.focus.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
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

private val dateFormat = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("el-GR"))

@Composable
fun RecapScreen(sessions: List<SessionEntity>, premium: Boolean) {
    val c = Palette
    val context = LocalContext.current
    var weeksAgo by rememberSaveable { mutableIntStateOf(0) }
    val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(weeksAgo.toLong())
    val week = (0..6).map { monday.plusDays(it.toLong()) }
    val entries = sessions.filter {
        val date = Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        date in week && it.mode != Technique.BREAK &&
            it.state in listOf(SessionStatus.COMPLETED, SessionStatus.INTERRUPTED)
    }
    val minutes = entries.sumOf { it.elapsedSeconds.toLong() } / 60
    val completed = entries.count { it.state == SessionStatus.COMPLETED }
    val daily = week.map { day ->
        entries.filter {
            Instant.ofEpochMilli(it.startedAt).atZone(ZoneId.systemDefault()).toLocalDate() == day
        }.sumOf { it.elapsedSeconds.toLong() }
    }
    val dominant = entries.mapNotNull { it.reason }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
    val reason = Reason.entries.find { it.name == dominant }
    val speech = when {
        entries.isEmpty() -> "Ολοκλήρωσε το πρώτο σου session αυτή την εβδομάδα για να δεις προτάσεις."
        reason == Reason.ANXIETY -> "Οι περισσότερες διακοπές οφείλονται σε άγχος. Ξεκίνα με μικρότερα sessions."
        reason == Reason.BOREDOM -> "Η βαρεμάρα ήταν ο κύριος λόγος διακοπής. Όρισε ένα σαφές ορόσημο ανά 20 λεπτά."
        reason == Reason.NOTIFICATION -> "Οι ειδοποιήσεις διέκοψαν τα sessions σου. Απομάκρυνε το κινητό πριν αρχίσεις."
        else -> "Σταθερός ρυθμός αυτή την εβδομάδα. Κράτα τον ίδιο ημερήσιο στόχο."
    }
    val range = "${monday.format(dateFormat)} – ${week.last().format(dateFormat)}"

    ScrollPage {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Heading("Ανασκόπηση εβδομάδας")
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { weeksAgo++ }, contentPadding = PaddingValues(0.dp)) {
                    Text("← Προηγούμενη", color = c.primary, fontWeight = FontWeight.SemiBold)
                }
                Text(range, color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { weeksAgo-- }, enabled = weeksAgo > 0, contentPadding = PaddingValues(0.dp)) {
                    Text("Επόμενη →", color = if (weeksAgo > 0) c.primary else c.muted.copy(alpha = 0.45f), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
            FocusBackdrop(Modifier.matchParentSize())
            Row(
                Modifier.fillMaxWidth().padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("$minutes′", color = c.onHero, fontFamily = FontFamily.Serif, fontSize = 34.sp)
                    Text("Συνολική εστίαση", color = c.onHeroMuted, fontSize = 13.sp)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("$completed / ${entries.size}", color = c.onHero, fontFamily = FontFamily.Serif, fontSize = 34.sp)
                    Text("Ολοκληρωμένα", color = c.onHeroMuted, fontSize = 13.sp)
                }
            }
        }

        DailyCoachCard(speech)

        if (premium) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionTitle("Λεπτά ανά ημέρα")
                val max = (daily.maxOrNull() ?: 0L).coerceAtLeast(1L)
                Panel {
                    Row(
                        Modifier.fillMaxWidth().height(120.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        daily.forEachIndexed { index, seconds ->
                            val ratio by animateFloatAsState(
                                targetValue = (seconds.toFloat() / max).coerceIn(0f, 1f),
                                animationSpec = tween(400),
                                label = "barHeight"
                            )
                            Column(
                                Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Box(
                                    Modifier
                                        .width(22.dp)
                                        .height((86f * ratio).coerceAtLeast(4f).dp)
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(if (seconds > 0) c.ring else c.line)
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(listOf("Δ", "Τ", "Τ", "Π", "Π", "Σ", "Κ")[index], color = c.muted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("Αιτίες πρόωρης διακοπής")
                val counts = entries.mapNotNull { it.reason }.groupingBy { it }.eachCount()
                if (counts.isEmpty()) {
                    Text("Καμία καταγεγραμμένη διακοπή αυτή την εβδομάδα.", color = c.muted, fontSize = 14.sp)
                } else {
                    Panel {
                        Reason.entries.forEach { item ->
                            val count = counts[item.name] ?: 0
                            if (count > 0) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(reasonLabel(item), color = c.ink, fontSize = 15.sp)
                                    Text("$count", color = c.brandInk, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        PrimaryButton("Κοινοποίηση εβδομαδιαίας προόδου", showArrow = false, onClick = {
            val text = "Socrates · $range\nΧρόνος εστίασης: $minutes λεπτά\nΟλοκληρωμένα: $completed / ${entries.size}"
            val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            context.startActivity(Intent.createChooser(intent, "Κοινοποίηση recap"))
        })
    }
}

private fun reasonLabel(reason: Reason): String = when (reason) {
    Reason.BOREDOM -> "Βαρεμάρα"
    Reason.ANXIETY -> "Άγχος"
    Reason.NOTIFICATION -> "Ειδοποίηση"
    Reason.OTHER -> "Κάτι άλλο"
}
