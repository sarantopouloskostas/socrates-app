package com.socrates.focus.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.data.CircleMemberDto
import com.socrates.focus.data.CircleSummaryDto
import kotlinx.coroutines.delay

@Composable
fun CircleScreen(
    circle: CircleSummaryDto?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onCreate: (name: String, displayName: String) -> Unit,
    onJoin: (code: String, displayName: String) -> Unit,
    onCheer: (userId: String, kind: String) -> Unit,
    onLeave: () -> Unit
) {
    val c = Palette
    val context = LocalContext.current

    // Poll circle status every 10s while the user is looking at the Circle tab
    LaunchedEffect(Unit) {
        while (true) {
            onRefresh()
            delay(10_000L)
        }
    }

    if (circle == null) {
        var myName by rememberSaveable { mutableStateOf("") }
        var groupName by rememberSaveable { mutableStateOf("") }
        var joinCode by rememberSaveable { mutableStateOf("") }
        var mode by rememberSaveable { mutableStateOf("create") }

        ScrollPage {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Heading("Εστίασε μαζί με έως 3 φίλους")
                Text(
                    "Φτιάξε μια παρέα εστίασης: δείτε ζωντανά ποιος διαβάζει, γεμίστε μαζί την εβδομαδιαία αποστολή και στείλτε 1-tap εμψύχωση.",
                    color = c.muted,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("create" to "Νέα παρέα", "join" to "Έχω κωδικό").forEach { (key, label) ->
                    val selected = mode == key
                    Button(
                        onClick = { mode = key },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selected) c.primary else c.surface,
                            contentColor = if (selected) c.onPrimary else c.ink
                        )
                    ) {
                        Text(label, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Panel {
                OutlinedTextField(
                    value = myName,
                    onValueChange = { myName = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Το όνομά σου στην παρέα") },
                    placeholder = { Text("π.χ. Νίκος") },
                    singleLine = true
                )
                if (mode == "create") {
                    OutlinedTextField(
                        value = groupName,
                        onValueChange = { groupName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Όνομα παρέας") },
                        placeholder = { Text("π.χ. Εξεταστική Squad") },
                        singleLine = true
                    )
                    PrimaryButton("Δημιουργία παρέας (έως 4 άτομα)") {
                        if (myName.isNotBlank() && groupName.isNotBlank()) {
                            onCreate(groupName, myName)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = joinCode,
                        onValueChange = { joinCode = it.uppercase() },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Κωδικός πρόσκλησης") },
                        placeholder = { Text("SOC-4829") },
                        singleLine = true
                    )
                    PrimaryButton("Είσοδος στην παρέα") {
                        if (myName.isNotBlank() && joinCode.isNotBlank()) {
                            onJoin(joinCode, myName)
                        }
                    }
                }
            }

            Text(
                "Ιδιωτικότητα: οι φίλοι σου βλέπουν μόνο κατάσταση, στόχο και λεπτά — ποτέ τους λόγους διακοπής ή τις εφαρμογές σου.",
                color = c.muted,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        return
    }

    val questRatio by animateFloatAsState(
        targetValue = (circle.weeklyCompletedMinutes.toFloat() / circle.weeklyGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "questProgress"
    )
    val questDone = circle.weeklyCompletedMinutes >= circle.weeklyGoalMinutes

    ScrollPage {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Heading(circle.name)
                Text(
                    "${circle.members.size}/${circle.maxMembers} μέλη · Κωδικός ${circle.inviteCode}",
                    color = c.muted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            TextButton(onClick = {
                val share = "Μπες στην παρέα μας «${circle.name}» στο Socrates! Κωδικός: ${circle.inviteCode}"
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, share), "Πρόσκληση φίλου"))
            }) {
                Text("Πρόσκληση", color = c.primary, fontWeight = FontWeight.Bold)
            }
        }

        // Co-op Weekly Quest Card
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
            FocusBackdrop(Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        if (questDone) "Αποστολή ολοκληρώθηκε!" else "Εβδομαδιαία αποστολή παρέας",
                        color = if (questDone) c.amber else c.onHeroMuted,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${circle.weeklyCompletedMinutes}′ / ${circle.weeklyGoalMinutes}′",
                        color = c.onHero,
                        fontFamily = FontFamily.Serif,
                        fontSize = 22.sp
                    )
                }
                LinearProgressIndicator(
                    progress = { questRatio },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                    color = if (questDone) c.amber else c.ring,
                    trackColor = c.heroTrack
                )
                Text(
                    if (questDone) "Μπράβο στην παρέα! Συνεχίστε για ακόμα μεγαλύτερο κοινό σερί."
                    else "Κάθε λεπτό εστίασης από οποιοδήποτε μέλος γεμίζει την κοινή μπάρα.",
                    color = c.onHeroMuted,
                    fontSize = 13.sp
                )
            }
        }

        // 2×2 Study Table (up to 4 seats)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("Τραπέζι εστίασης")
                if (loading) CircularProgressIndicator(Modifier.size(16.dp), color = c.primary, strokeWidth = 2.dp)
            }
            val seats: List<CircleMemberDto?> = (0 until circle.maxMembers).map { circle.members.getOrNull(it) }
            seats.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { member ->
                        if (member != null) {
                            MemberSeatCard(member, Modifier.weight(1f), onCheer)
                        } else {
                            EmptySeatCard(circle.inviteCode, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (circle.recentCheers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionTitle("Πρόσφατες εμψυχώσεις")
                Panel {
                    circle.recentCheers.take(4).forEachIndexed { idx, ch ->
                        if (idx > 0) HorizontalDivider(color = c.line)
                        val verb = when (ch.kind) {
                            "NUDGE" -> "έστειλε «Ξεκινάμε;»"
                            "APPLAUD" -> "έστειλε «Μπράβο!»"
                            else -> "έστειλε «Μαζί σου!»"
                        }
                        Text("${ch.fromName} $verb", color = c.ink, fontSize = 14.sp)
                    }
                }
            }
        }

        TextButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) {
            Text("Αποχώρηση από την παρέα", color = c.muted)
        }
    }
}

@Composable
private fun MemberSeatCard(
    member: CircleMemberDto,
    modifier: Modifier,
    onCheer: (userId: String, kind: String) -> Unit
) {
    val c = Palette
    val (statusLabel, dotColor) = when (member.status) {
        "FOCUSING" -> "Εστιάζει τώρα" to c.primary
        "COMPLETED" -> "Ολοκλήρωσε" to c.amber
        "STOPPED_EARLY" -> "Σταμάτησε νωρίτερα" to c.muted
        else -> "Σε αναμονή" to c.line
    }
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.surface)
            .border(1.dp, if (member.status == "FOCUSING") c.primary else c.line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(34.dp).clip(CircleShape).background(c.pale), contentAlignment = Alignment.Center) {
                Text(
                    member.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?",
                    color = c.brandInk,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (member.isMe) "${member.displayName} (Εσύ)" else member.displayName,
                    color = c.ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                    Text(statusLabel, color = c.muted, fontSize = 12.sp, maxLines = 1)
                }
            }
        }

        if (!member.commitmentText.isNullOrBlank()) {
            Text(
                "«${member.commitmentText}»",
                color = c.ink,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text("${member.weeklyMinutes}′ εβδ. · ${member.streakDays}μ σερί", color = c.muted, fontSize = 12.sp)

        if (!member.isMe) {
            val (btnText, kind) = when (member.status) {
                "COMPLETED" -> "Μπράβο!" to "APPLAUD"
                "FOCUSING", "STOPPED_EARLY" -> "Μαζί σου!" to "SUPPORT"
                else -> "Ξεκινάμε;" to "NUDGE"
            }
            OutlinedButton(
                onClick = { onCheer(member.userId, kind) },
                modifier = Modifier.fillMaxWidth().height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(btnText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun EmptySeatCard(inviteCode: String, modifier: Modifier) {
    val c = Palette
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(c.bg)
            .border(1.dp, c.line, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Ελεύθερη θέση", color = c.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Μοιράσου τον κωδικό $inviteCode με έναν φίλο.", color = c.muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}
