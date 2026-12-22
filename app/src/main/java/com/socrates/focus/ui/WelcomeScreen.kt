package com.socrates.focus.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.domain.Reason

@Composable
fun WelcomeScreen(onStart: () -> Unit) {
    val c = Palette
    var sampleReason by remember { mutableStateOf(Reason.ANXIETY) }
    val sampleReply = when (sampleReason) {
        Reason.ANXIETY -> "«Πάρε τρεις αργές ανάσες. Μειώνουμε το επόμενο session στα 20 λεπτά.»"
        Reason.BOREDOM -> "«Όρισε ένα μικρό, χειροπιαστό παραδοτέο για τα επόμενα 20 λεπτά.»"
        Reason.NOTIFICATION -> "«Γύρισε το κινητό ανάποδα πριν ξεκινήσεις τα επόμενα 25 λεπτά.»"
        Reason.OTHER -> "«Κάθε παρατήρηση βοηθά να βρούμε τον ρυθμό που σου ταιριάζει.»"
    }

    ScrollPage {
        BrandHeader()
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Heading("Εστίασε για 25 λεπτά χωρίς περισπασμούς")
            Text(
                "Αν διακόψεις πρόωρα, σημειώνεις τον λόγο με ένα άγγιγμα και ο Σωκράτης προσαρμόζει το επόμενο session.",
                color = c.muted,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }

        // Actual interactive product preview instead of a dead static box
        Panel {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("25:00", color = c.brandInk, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    Text("Βασική συνεδρία εστίασης", color = c.muted, fontSize = 13.sp)
                }
                Box(
                    Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(c.avatarBg),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    SocratesPortrait(Modifier.width(48.dp).height(54.dp))
                }
            }

            Text(
                "Δοκίμασε τι συμβαίνει αν διακόψεις:",
                color = c.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Reason.ANXIETY to "Άγχος",
                    Reason.BOREDOM to "Βαρεμάρα",
                    Reason.NOTIFICATION to "Ειδοποίηση"
                ).forEach { (reason, label) ->
                    val active = sampleReason == reason
                    val bg by animateColorAsState(if (active) c.primary else c.bg, tween(150), label = "chipBg")
                    val fg by animateColorAsState(if (active) c.onPrimary else c.ink, tween(150), label = "chipFg")
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(1.dp, if (active) c.primary else c.line, RoundedCornerShape(12.dp))
                            .clickable(role = Role.Tab) { sampleReason = reason }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            AnimatedContent(
                targetState = sampleReply,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "sampleCoach"
            ) { reply ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.coachBg)
                        .padding(12.dp)
                ) {
                    Text(reply, color = c.ink, fontSize = 14.sp, lineHeight = 20.sp)
                }
            }
        }

        PrimaryButton("Ορισμός ημερήσιου στόχου", onStart)
    }
}
