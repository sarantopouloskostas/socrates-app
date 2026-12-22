package com.socrates.focus.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.socrates.focus.data.SyncMeta
import com.socrates.focus.domain.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ProfileEditor(profile: Profile, onboarding: Boolean, onSave: (Profile) -> Unit) {
    val c = Palette
    var goalName by rememberSaveable { mutableStateOf(profile.goal.name) }
    var difficultyName by rememberSaveable { mutableStateOf(profile.difficulty.name) }
    var dailyMinutes by rememberSaveable { mutableIntStateOf(profile.dailyMinutes) }

    ScrollPage {
        if (onboarding) BrandHeader()
        Heading(if (onboarding) "Όρισε τον ημερήσιο στόχο σου" else "Στόχος & διάρκεια συνεδριών")

        // Grouped by spacing — compact 4-chip row for daily goal instead of 4 tall nested cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Ημερήσιος χρόνος εστίασης")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 60, 90, 120).forEach { minutes ->
                    val selected = dailyMinutes == minutes
                    val bg by animateColorAsState(if (selected) c.primary else c.surface, tween(150), label = "minBg")
                    val fg by animateColorAsState(if (selected) c.onPrimary else c.ink, tween(150), label = "minFg")
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .border(1.dp, if (selected) c.primary else c.line, RoundedCornerShape(14.dp))
                            .selectable(selected = selected, role = Role.RadioButton) { dailyMinutes = minutes }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$minutes′", color = fg, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Κύρια δραστηριότητα")
            listOf(
                Goal.STUDY to "Διάβασμα & μελέτη",
                Goal.WORK to "Εργασία",
                Goal.PERSONAL to "Προσωπικά έργα"
            ).forEach { (goal, label) ->
                SelectRow(label, goalName == goal.name) { goalName = goal.name }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                SectionTitle("Αρχική διάρκεια συνεδριών")
                Text("Προσαρμόζεται αυτόματα όταν καταγράφεις διακοπές.", color = c.muted, fontSize = 13.sp)
            }
            listOf(
                Difficulty.SHORT to "Σύντομα (15–30 λεπτά)",
                Difficulty.MEDIUM to "Κανονικά (25–50 λεπτά)",
                Difficulty.LONG to "Μεγάλα (30–60 λεπτά)"
            ).forEach { (difficulty, label) ->
                SelectRow(label, difficultyName == difficulty.name) { difficultyName = difficulty.name }
            }
        }

        PrimaryButton(if (onboarding) "Αποθήκευση & συνέχεια" else "Αποθήκευση αλλαγών") {
            onSave(
                profile.copy(
                    goal = Goal.valueOf(goalName),
                    difficulty = Difficulty.valueOf(difficultyName),
                    dailyMinutes = dailyMinutes
                )
            )
        }
    }
}

@Composable
private fun SelectRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = Palette
    val bg by animateColorAsState(if (selected) c.pale else c.surface, tween(150), label = "rowBg")
    val border by animateColorAsState(if (selected) c.primary else c.line, tween(150), label = "rowBorder")
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, border, RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            color = c.ink,
            fontSize = 15.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
        if (selected) {
            InlineIcon(IconKind.CHECK, c.primary, Modifier.size(18.dp))
        }
    }
}

@Composable
fun SettingsScreen(
    profile: Profile,
    syncMeta: SyncMeta,
    syncing: Boolean,
    save: (Profile) -> Unit,
    preview: (Boolean) -> Unit,
    darkMode: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onSaveApiUrl: (String) -> Unit
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var editingServer by rememberSaveable { mutableStateOf(false) }
    var urlDraft by rememberSaveable(syncMeta.apiBaseUrl) { mutableStateOf(syncMeta.apiBaseUrl) }
    val c = Palette
    val busy = LocalActionBusy.current
    BackHandler(enabled = editing) { editing = false }
    if (editing) {
        ProfileEditor(profile, onboarding = false) { editing = false; save(it) }
        return
    }
    val syncStatusText = remember(syncMeta.lastSyncedAt) {
        val ts = syncMeta.lastSyncedAt
        if (ts == null) {
            "Τοπική αποθήκευση · Δεν έχει συγχρονιστεί ακόμη"
        } else {
            val fmt = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("el-GR"))
            "Τελευταίος συγχρονισμός: ${Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault()).format(fmt)}"
        }
    }

    ScrollPage {
        Heading("Ρυθμίσεις")

        Panel {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Ημερήσιος στόχος · ${profile.dailyMinutes}′", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Στόχος και προτιμώμενη διάρκεια συνεδριών", color = c.muted, fontSize = 13.sp)
                }
                TextButton(onClick = { editing = true }, enabled = !busy) {
                    Text("Αλλαγή", color = c.primary, fontWeight = FontWeight.Bold)
                }
            }

            HorizontalDivider(color = c.line)

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Βραδινή λειτουργία", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Σκούρα παλέτα υψηλής αντίθεσης", color = c.muted, fontSize = 13.sp)
                }
                Switch(checked = c.isDark, enabled = !busy, onCheckedChange = darkMode)
            }

            HorizontalDivider(color = c.line)

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Δοκιμή Premium λειτουργιών", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text("Pomodoro, Deep Work, Flowtime & coaching", color = c.muted, fontSize = 13.sp)
                }
                Switch(checked = profile.premiumPreview, enabled = !busy, onCheckedChange = preview)
            }
        }

        // Clean Cloud Sync section grouped by spacing
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Συγχρονισμός με Backend")
            Panel {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Cloud Sync (Offline-First)", color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text(syncStatusText, color = c.muted, fontSize = 13.sp)
                    }
                    if (syncing) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = c.primary, strokeWidth = 2.dp)
                    } else {
                        TextButton(onClick = onSyncNow, enabled = !busy) {
                            Text("Τώρα", color = c.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                HorizontalDivider(color = c.line)

                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Server URL", color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(syncMeta.apiBaseUrl, color = c.muted, fontSize = 13.sp)
                    }
                    TextButton(onClick = { editingServer = !editingServer }, enabled = !busy) {
                        Text(if (editingServer) "Κλείσιμο" else "Επεξεργασία", color = c.primary, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (editingServer) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("http://10.0.2.2:8000") }
                    )
                    Text(
                        "Emulator: http://10.0.2.2:8000 · USB (adb reverse): http://127.0.0.1:8000",
                        color = c.muted,
                        fontSize = 12.sp
                    )
                    SecondaryButton(
                        text = "Αποθήκευση URL & συγχρονισμός",
                        onClick = {
                            editingServer = false
                            onSaveApiUrl(urlDraft)
                        },
                        enabled = urlDraft.isNotBlank()
                    )
                }
            }
        }

        Text(
            "Socrates v0.1.0 · Τα δεδομένα γράφονται πρώτα τοπικά στη συσκευή και συγχρονίζονται αυτόματα.",
            color = c.muted,
            fontSize = 13.sp
        )
    }
}

@Composable
fun PremiumScreen(onEnable: () -> Unit, onBack: () -> Unit) {
    val c = Palette
    ScrollPage {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Heading("Προσαρμοσμένη διάρκεια & 3 τεχνικές εστίασης")
            Text(
                "Δοκίμασε δωρεάν όλες τις λειτουργίες προσαρμογής χωρίς συνδρομή ή χρέωση.",
                color = c.muted,
                fontSize = 15.sp
            )
        }

        Panel {
            listOf(
                "Pomodoro (25′ + διάλειμμα), Deep Work (50′) και Flowtime",
                "Αυτόματη μείωση διάρκειας μετά από επαναλαμβανόμενο άγχος ή βαρεμάρα",
                "Ημερήσιο γράφημα εστίασης και ανάλυση αιτιών διακοπής"
            ).forEach { feature ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    InlineIcon(IconKind.CHECK, c.primary, Modifier.size(18.dp).padding(top = 2.dp))
                    Text(feature, color = c.ink, fontSize = 15.sp, lineHeight = 21.sp)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Ενεργοποίηση δωρεάν δοκιμής", onEnable)
            SecondaryButton("Επιστροφή στις τεχνικές", onBack)
        }
    }
}
