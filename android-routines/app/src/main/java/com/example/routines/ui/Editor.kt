package com.example.routines.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.routines.model.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    initial: Routine,
    granted: (Perm) -> Boolean,
    onSave: (Routine) -> Unit,
    onDelete: (Routine) -> Unit,
    onRun: (Routine) -> Unit,
    onNeedPermissions: () -> Unit,
    modifier: Modifier = Modifier,
    previewPicker: Boolean? = null,
) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var color by remember { mutableIntStateOf(initial.color) }
    val triggers = remember { mutableStateListOf<Step>().apply { addAll(initial.triggers) } }
    val actions = remember { mutableStateListOf<Step>().apply { addAll(initial.actions) } }
    var picker by remember { mutableStateOf<Boolean?>(previewPicker) } // true = trigger, false = action
    var editing by remember { mutableStateOf<Triple<Boolean, Int, Step>?>(null) } // isTrigger, index (-1 = new), step
    var confirmDelete by remember { mutableStateOf(false) }

    fun current() = initial.copy(name = name.ifBlank { "Untitled" }, color = color, triggers = triggers.toList(), actions = actions.toList())
    BackHandler { onSave(current()) }

    val missing = (triggers + actions).flatMap { Catalog.def(it.type)?.perms.orEmpty() }.filterNot(granted).toSet()
    val desc = { s: Step -> Catalog.describe(s) { appLabel(ctx, it) } }

    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onSave(current()) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
            Spacer(Modifier.weight(1f))
            IconButton({ confirmDelete = true }) { Icon(Icons.Filled.DeleteOutline, "Delete") }
            IconButton({ onRun(current()) }) { Icon(Icons.Filled.PlayArrow, "Run") }
            Button({ onSave(current()) }, shape = RoundedCornerShape(14.dp)) { Text("Done") }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Routine name") },
                    shape = RoundedCornerShape(18.dp), textStyle = MaterialTheme.typography.titleLarge,
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TileColors.indices.forEach { i ->
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(tileBrush(i)).clickable { color = i }
                                .then(if (i == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier),
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
            if (missing.isNotEmpty()) item {
                Surface(
                    Modifier.fillMaxWidth().clickable(onClick = onNeedPermissions), shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFFFC145).copy(alpha = 0.16f), border = BorderStroke(1.dp, Color(0xFFFFC145).copy(alpha = 0.5f)),
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Warning, null, tint = Color(0xFFFFC145))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${missing.size} permission${if (missing.size > 1) "s" else ""} needed", style = MaterialTheme.typography.titleMedium)
                            Text(missing.joinToString { it.title }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Filled.ChevronRight, null)
                    }
                }
            }

            item { SectionLabel("When — any of these starts the routine") }
            itemsIndexed2(triggers) { i, s ->
                StepCard(s, desc(s), index = null, accent = MaterialTheme.colorScheme.tertiary,
                    onClick = { editing = Triple(true, i, s) }, onDelete = { triggers.removeAt(i) })
            }
            item { AddButton("Add trigger") { picker = true } }

            item { Spacer(Modifier.height(8.dp)); SectionLabel("Do — runs top to bottom") }
            itemsIndexed2(actions) { i, s ->
                StepCard(s, desc(s), index = i + 1, accent = MaterialTheme.colorScheme.primary,
                    onClick = { editing = Triple(false, i, s) }, onDelete = { actions.removeAt(i) },
                    onUp = if (i > 0) ({ actions.add(i - 1, actions.removeAt(i)) }) else null,
                    onDown = if (i < actions.size - 1) ({ actions.add(i + 1, actions.removeAt(i)) }) else null)
            }
            item { AddButton("Add action") { picker = false } }
        }
    }

    picker?.let { isTrigger ->
        DefPicker(
            title = if (isTrigger) "Add trigger" else "Add action",
            defs = if (isTrigger) Catalog.triggers else Catalog.actions, granted = granted,
            onPick = { d ->
                picker = null
                val base = Step(d.id, d.params.associate { it.key to it.default })
                if (d.params.isEmpty()) { if (isTrigger) triggers.add(base) else actions.add(base) }
                else editing = Triple(isTrigger, -1, base)
            },
            onDismiss = { picker = null },
        )
    }

    editing?.let { (isTrigger, index, step) ->
        ParamDialog(
            step = step,
            onDismiss = { editing = null },
            onConfirm = { s ->
                val list = if (isTrigger) triggers else actions
                if (index < 0) list.add(s) else list[index] = s
                editing = null
            },
        )
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete routine?") }, text = { Text("“${name}” will be removed.") },
        confirmButton = { TextButton({ confirmDelete = false; onDelete(initial) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton({ confirmDelete = false }) { Text("Cancel") } },
    )
}

private inline fun <T> androidx.compose.foundation.lazy.LazyListScope.itemsIndexed2(list: SnapshotStateList<T>, crossinline content: @Composable (Int, T) -> Unit) {
    items(list.size) { i -> if (i < list.size) content(i, list[i]) }
}

@Composable
private fun AddButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {
        Icon(Icons.Filled.Add, null)
        Spacer(Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun StepCard(
    step: Step, summary: String, index: Int?, accent: Color,
    onClick: () -> Unit, onDelete: () -> Unit, onUp: (() -> Unit)? = null, onDown: (() -> Unit)? = null,
) {
    val d = Catalog.def(step.type)
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(d?.icon ?: Icons.Filled.Bolt, accent, 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(d?.title ?: step.type, style = MaterialTheme.typography.titleMedium)
                Text(summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (onUp != null) IconButton(onUp, Modifier.size(34.dp)) { Icon(Icons.Filled.KeyboardArrowUp, "Move up") }
            if (onDown != null) IconButton(onDown, Modifier.size(34.dp)) { Icon(Icons.Filled.KeyboardArrowDown, "Move down") }
            IconButton(onDelete, Modifier.size(34.dp)) { Icon(Icons.Filled.Close, "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefPicker(title: String, defs: List<Def>, granted: (Perm) -> Boolean, onPick: (Def) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onDismiss) { Icon(Icons.Filled.Close, "Close") }
                    Text(title, style = MaterialTheme.typography.titleLarge)
                }
                OutlinedTextField(
                    query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp), singleLine = true,
                    placeholder = { Text("Search") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, shape = RoundedCornerShape(18.dp),
                )
                val shown = defs.filter { query.isBlank() || it.title.contains(query, true) || it.category.contains(query, true) }
                LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    shown.groupBy { it.category }.forEach { (cat, list) ->
                        item { SectionLabel(cat, Modifier.padding(top = 8.dp)) }
                        items(list) { d ->
                            Surface(Modifier.fillMaxWidth().clickable { onPick(d) }, shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    IconBadge(d.icon, MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(14.dp))
                                    Text(d.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                                    if (d.perms.any { !granted(it) }) Icon(Icons.Filled.Lock, "Needs permission", Modifier.size(18.dp), tint = Color(0xFFFFC145))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ParamDialog(step: Step, onDismiss: () -> Unit, onConfirm: (Step) -> Unit) {
    val def = Catalog.def(step.type) ?: return
    val values = remember { mutableStateMapOf<String, String>().apply { def.params.forEach { put(it.key, step.params[it.key] ?: it.default) } } }
    var appPickerFor by remember { mutableStateOf<Param?>(null) }
    val ctx = LocalContext.current
    val valid = def.params.all { it.optional || values[it.key].orEmpty().isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text(def.title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                def.params.forEach { p ->
                    val v = values[p.key].orEmpty()
                    when (p.kind) {
                        Kind.TEXT, Kind.LONG_TEXT, Kind.NUMBER -> OutlinedTextField(
                            v, { values[p.key] = if (p.kind == Kind.NUMBER) it.filter(Char::isDigit) else it }, Modifier.fillMaxWidth(),
                            label = { Text(p.label + if (p.optional) " (optional)" else "") }, singleLine = p.kind != Kind.LONG_TEXT,
                            minLines = if (p.kind == Kind.LONG_TEXT) 3 else 1, shape = RoundedCornerShape(16.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = if (p.kind == Kind.NUMBER) KeyboardType.Number else KeyboardType.Text),
                        )
                        Kind.APP -> Column {
                            Text(p.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Surface(Modifier.fillMaxWidth().padding(top = 6.dp).clickable { appPickerFor = p }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (v.isNotBlank()) { AppIcon(v, 32.dp); Spacer(Modifier.width(12.dp)) }
                                    Text(if (v.isBlank()) (if (p.optional) "Any app" else "Choose app…") else appLabel(ctx, v), Modifier.weight(1f))
                                    Icon(Icons.Filled.ChevronRight, null)
                                }
                            }
                        }
                        Kind.CHOICE -> Column {
                            Text(p.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                p.options.forEach { (value, label) ->
                                    FilterChip(v == value, { values[p.key] = value }, { Text(label) })
                                }
                            }
                        }
                        Kind.TIME -> {
                            val (h, m) = v.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 7) to (it.getOrNull(1)?.toIntOrNull() ?: 0) }
                            val state = rememberTimePickerState(h, m, is24Hour = true)
                            LaunchedEffect(state.hour, state.minute) { values[p.key] = "%02d:%02d".format(state.hour, state.minute) }
                            Column { Text(p.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.height(6.dp)); TimeInput(state) }
                        }
                        Kind.DAYS -> {
                            val sel = v.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
                            Column {
                                Text(p.label + " · " + Catalog.dayText(v), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Catalog.dayNames.forEachIndexed { idx, label ->
                                        val on = (idx + 1) in sel
                                        Box(
                                            Modifier.size(34.dp).clip(CircleShape)
                                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                                                .clickable { values[p.key] = (if (on) sel - (idx + 1) else sel + (idx + 1)).sorted().joinToString(",") },
                                            Alignment.Center,
                                        ) { Text(label.take(1), fontSize = 13.sp, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton({ onConfirm(Step(step.type, values.toMap())) }, enabled = valid) { Text("Save") } },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )

    appPickerFor?.let { p ->
        AppPickerDialog(optional = p.optional, onDismiss = { appPickerFor = null }, onPick = { values[p.key] = it; appPickerFor = null })
    }
}
