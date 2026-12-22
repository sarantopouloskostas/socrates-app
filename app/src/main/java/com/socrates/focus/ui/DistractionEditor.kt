package com.socrates.focus.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.socrates.focus.data.InstalledApp
import com.socrates.focus.domain.DistractionNames
import com.socrates.focus.domain.NameProblem
import com.socrates.focus.service.AppBlocker

@Composable
fun DistractionEditor(
    names: Set<String>,
    blockedPackages: Set<String>,
    installedApps: List<InstalledApp>,
    onToggleApp: (InstalledApp) -> Unit,
    onAddCustom: (String) -> Unit,
    onRemoveCustom: (String) -> Unit
) {
    val c = Palette
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var perms by remember { mutableStateOf(AppBlocker.checkPermissions(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                perms = AppBlocker.checkPermissions(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var expanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var draft by rememberSaveable { mutableStateOf("") }
    val busy = LocalActionBusy.current

    val activeLabels = remember(names, blockedPackages, installedApps) {
        val fromPackages = installedApps.filter { it.packageName in blockedPackages }.map { it.label }
        (fromPackages + names).distinctBy { it.lowercase() }.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }
    val totalSelected = maxOf(blockedPackages.size, activeLabels.size)
    val chevronAngle by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "chevron")

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            SectionTitle("Περιορισμός εφαρμογών")
            Text(
                if (perms.allGranted) "Μπλοκάρισμα ενεργό" else "Λειτουργία υπενθύμισης",
                color = if (perms.allGranted) c.primary else c.muted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Permission setup card when blocking permissions are not yet granted
        if (!perms.allGranted && (expanded || totalSelected > 0)) {
            Panel {
                Text(
                    "Για πραγματικό μπλοκάρισμα εφαρμογών κατά τη συνεδρία, ενεργοποίησε τις 2 άδειες Android:",
                    color = c.ink,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                PermissionStepRow(
                    title = "1. Πρόσβαση χρήσης (Usage Access)",
                    granted = perms.usageAccess,
                    onGrant = { AppBlocker.openUsageAccessSettings(context) }
                )
                HorizontalDivider(color = c.line)
                PermissionStepRow(
                    title = "2. Εμφάνιση πάνω από εφαρμογές",
                    granted = perms.overlayAccess,
                    onGrant = { AppBlocker.openOverlaySettings(context) }
                )
                Text(
                    "Χωρίς τις άδειες, μπορείς να ξεκινήσεις κανονικά με απλό χρονόμετρο.",
                    color = c.muted,
                    fontSize = 12.sp
                )
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.surface)
                .border(1.dp, c.line, RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    if (activeLabels.isEmpty()) "Επίλεξε εφαρμογές από το κινητό σου"
                    else "${activeLabels.size} επιλεγμένες εφαρμογές",
                    color = c.ink,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                if (activeLabels.isNotEmpty()) {
                    Text(
                        activeLabels.joinToString(", "),
                        color = c.muted,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            InlineIcon(IconKind.CHEVRON_DOWN, c.ink, Modifier.size(20.dp).rotate(chevronAngle))
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (installedApps.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Αναζήτηση εφαρμογής κινητού…") },
                        singleLine = true
                    )

                    val filtered = remember(installedApps, searchQuery, blockedPackages) {
                        val q = searchQuery.trim()
                        val matches = if (q.isEmpty()) installedApps else installedApps.filter {
                            it.label.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
                        }
                        matches.sortedWith(
                            compareByDescending<InstalledApp> { it.packageName in blockedPackages }
                                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }
                        ).take(24)
                    }

                    filtered.forEach { app ->
                        val selected = app.packageName in blockedPackages
                        val enabled = !busy && (selected || blockedPackages.size < DistractionNames.MAX_NAMES)
                        val rowBg by animateColorAsState(if (selected) c.pale else c.surface, tween(150), label = "appBg")
                        val rowBorder by animateColorAsState(if (selected) c.primary else c.line, tween(150), label = "appBorder")

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(rowBg)
                                .border(1.dp, rowBorder, RoundedCornerShape(14.dp))
                                .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) {
                                    onToggleApp(app)
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (app.icon != null) {
                                Image(
                                    bitmap = app.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                                )
                            } else {
                                AppGlyph(app.label)
                            }
                            Text(
                                app.label,
                                Modifier.weight(1f),
                                color = c.ink,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            SelectionCheckBox(selected)
                        }
                    }
                } else {
                    // Fallback when running in environments without visible launcher apps
                    val problem = DistractionNames.problem(names, draft)
                    val error = when (problem) {
                        NameProblem.TOO_LONG -> "Χρησιμοποίησε έως 40 χαρακτήρες."
                        NameProblem.FULL -> "Η λίστα χωρά έως 10 εφαρμογές."
                        NameProblem.DUPLICATE -> "Αυτό το όνομα υπάρχει ήδη."
                        NameProblem.EMPTY, null -> null
                    }
                    val suggestions = DistractionNames.suggestions
                    val custom = names.filter { n -> suggestions.none { it.equals(n, ignoreCase = true) } }
                        .sortedWith(String.CASE_INSENSITIVE_ORDER)

                    (suggestions + custom).forEach { label ->
                        val existing = names.firstOrNull { it.equals(label, ignoreCase = true) }
                        val selected = existing != null
                        val enabled = !busy && (selected || names.size < DistractionNames.MAX_NAMES)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) c.pale else c.surface)
                                .border(1.dp, if (selected) c.primary else c.line, RoundedCornerShape(14.dp))
                                .toggleable(value = selected, enabled = enabled, role = Role.Checkbox) {
                                    if (existing != null) onRemoveCustom(existing) else onAddCustom(label)
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AppGlyph(label)
                            Text(label, Modifier.weight(1f), color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                            SelectionCheckBox(selected)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Άλλη εφαρμογή…") },
                            singleLine = true,
                            isError = error != null
                        )
                        SecondaryButton(
                            text = "Προσθήκη",
                            onClick = { onAddCustom(DistractionNames.normalized(draft)); draft = "" },
                            modifier = Modifier.width(120.dp),
                            enabled = problem == null
                        )
                    }
                    if (error != null) {
                        Text(error, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStepRow(title: String, granted: Boolean, onGrant: () -> Unit) {
    val c = Palette
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
        if (granted) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                InlineIcon(IconKind.CHECK, c.primary, Modifier.size(16.dp))
                Text("Ενεργή", color = c.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            TextButton(onClick = onGrant, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                Text("Ενεργοποίηση", color = c.primary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun SelectionCheckBox(selected: Boolean) {
    val c = Palette
    Box(
        Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) c.primary else c.bg)
            .border(1.dp, if (selected) c.primary else c.line, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            InlineIcon(IconKind.CHECK, c.onPrimary, Modifier.size(14.dp))
        }
    }
}
