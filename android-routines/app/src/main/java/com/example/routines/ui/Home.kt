package com.example.routines.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.routines.model.Catalog
import com.example.routines.model.Perm
import com.example.routines.model.Routine
import com.example.routines.model.RunLog
import java.text.DateFormat
import java.util.Date

fun missingPerms(r: Routine, granted: (Perm) -> Boolean): Set<Perm> =
    (r.triggers + r.actions).flatMap { Catalog.def(it.type)?.perms.orEmpty() }.filterNot(granted).toSet()

fun tileIcon(r: Routine) = (r.actions.firstOrNull()?.let { Catalog.def(it.type) } ?: r.triggers.firstOrNull()?.let { Catalog.def(it.type) })?.icon ?: Icons.Filled.Bolt

@Composable
fun HomeScreen(
    routines: List<Routine>,
    granted: (Perm) -> Boolean,
    onOpen: (Routine) -> Unit,
    onRun: (Routine) -> Unit,
    onToggle: (Routine) -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = routines.count { it.enabled && it.isAutomatic }
    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(2), Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(2) }) {
                Column(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 8.dp)) {
                    Text("Routines", style = MaterialTheme.typography.headlineLarge)
                    Text(
                        "${routines.size} routines · $active running automatically",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(routines, key = { it.id }) { r -> RoutineTile(r, missingPerms(r, granted).isNotEmpty(), onOpen, onRun, onToggle) }
        }
        ExtendedFloatingActionButton(
            onClick = onNew, modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
        ) {
            Icon(Icons.Filled.Add, null)
            Spacer(Modifier.width(8.dp))
            Text("New routine", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RoutineTile(r: Routine, needsPerm: Boolean, onOpen: (Routine) -> Unit, onRun: (Routine) -> Unit, onToggle: (Routine) -> Unit) {
    val ctx = LocalContext.current
    val auto = r.isAutomatic
    val dim = auto && !r.enabled
    val trig = r.triggers.firstOrNull()?.let { Catalog.describe(it) { p -> appLabel(ctx, p) } } ?: "Manual"
    Box(
        Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(24.dp))
            .background(tileBrush(r.color)).alpha(if (dim) 0.55f else 1f)
            .clickable { onOpen(r) },
    ) {
        Column(Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f)), Alignment.Center) {
                    Icon(tileIcon(r), null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.22f)).clickable { onRun(r) },
                    Alignment.Center,
                ) { Icon(Icons.Filled.PlayArrow, "Run", tint = Color.White) }
            }
            Column {
                Text(r.name, color = Color.White, style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (auto) trig else "${r.actions.size} action${if (r.actions.size == 1) "" else "s"}",
                        Modifier.weight(1f), color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (needsPerm) Icon(Icons.Filled.Warning, "Needs permission", tint = Color(0xFFFFE08A), modifier = Modifier.size(16.dp).padding(end = 2.dp))
                    if (auto) Box(
                        Modifier.padding(start = 6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.25f))
                            .clickable { onToggle(r) }.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) { Text(if (r.enabled) "ON" else "OFF", color = Color.White, fontSize = 10.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, letterSpacing = 1.sp) }
                }
            }
        }
    }
}

@Composable
fun ActivityScreen(logs: List<RunLog>, onClear: () -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    Text("Activity", style = MaterialTheme.typography.headlineLarge)
                    Text("Every run, with the reason it started", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (logs.isNotEmpty()) TextButton(onClear) { Text("Clear") }
            }
        }
        if (logs.isEmpty()) item {
            Text("Nothing has run yet. Tap ▶ on a routine to try it.", Modifier.padding(top = 40.dp, start = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        items(logs) { l ->
            val tint = if (l.ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
            Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                    IconBadge(if (l.ok) Icons.Filled.Check else Icons.Filled.ErrorOutline, tint)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(l.routine, style = MaterialTheme.typography.titleMedium)
                        Text("${l.source} · ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(l.time))}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(l.detail, fontSize = 13.sp, color = if (l.ok) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionsScreen(
    routines: List<Routine>,
    granted: (Perm) -> Boolean,
    onGrant: (Perm) -> Unit,
    modifier: Modifier = Modifier,
) {
    val done = Perm.entries.count(granted)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)) {
                Text("Permissions", style = MaterialTheme.typography.headlineLarge)
                Text(
                    "$done of ${Perm.entries.size} granted. Grant only what your routines use.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { done / Perm.entries.size.toFloat() }, Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.tertiary, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
            }
        }
        // Permissions that routines actually need first.
        val usedBy = Perm.entries.associateWith { p ->
            routines.filter { r -> (r.triggers + r.actions).any { s -> Catalog.def(s.type)?.perms?.contains(p) == true } }
        }
        val sorted = Perm.entries.sortedWith(compareBy({ granted(it) }, { usedBy[it].orEmpty().isEmpty() }))
        items(sorted) { p ->
            val ok = granted(p)
            val users = usedBy[p].orEmpty()
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(permIcon(p), if (ok) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = MaterialTheme.typography.titleMedium)
                        Text(p.why, fontSize = 13.sp, lineHeight = 17.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (users.isNotEmpty()) Text(
                            "Used by ${users.joinToString { it.name }}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (ok) Icon(Icons.Filled.CheckCircle, "Granted", tint = MaterialTheme.colorScheme.tertiary)
                    else FilledTonalButton(onClick = { onGrant(p) }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Grant") }
                }
            }
        }
    }
}

fun permIcon(p: Perm) = when (p) {
    Perm.NOTIFICATIONS -> Icons.Filled.Notifications
    Perm.EXACT_ALARM -> Icons.Filled.Alarm
    Perm.OVERLAY -> Icons.Filled.Layers
    Perm.WRITE_SETTINGS -> Icons.Filled.Tune
    Perm.DND -> Icons.Filled.DoNotDisturbOn
    Perm.ACCESSIBILITY -> Icons.Filled.Accessibility
    Perm.NOTIF_LISTENER -> Icons.Filled.MarkunreadMailbox
    Perm.BLUETOOTH -> Icons.Filled.Bluetooth
    Perm.CALL -> Icons.Filled.Call
    Perm.SMS -> Icons.Filled.Sms
    Perm.BATTERY -> Icons.Filled.BatteryChargingFull
}
