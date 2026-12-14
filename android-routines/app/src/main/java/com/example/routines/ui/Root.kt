package com.example.routines.ui

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.routines.Setup
import com.example.routines.data.Store
import com.example.routines.engine.Engine
import com.example.routines.model.Perm
import com.example.routines.model.Routine
import com.example.routines.model.Step
import java.util.UUID

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val routines by Store.routines.collectAsState()
    val logs by Store.logs.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }

    // Re-check special permissions whenever we come back from a Settings screen.
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val granted: (Perm) -> Boolean = remember(tick) { { p -> Perms.isGranted(ctx, p) } }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val grant: (Perm) -> Unit = { p ->
        val rt = Perms.runtimePermission(p)
        if (rt != null) launcher.launch(rt)
        else runCatching { ctx.startActivity(Perms.settingsIntent(ctx, p)) }
            .onFailure { ctx.startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) }
        if (p == Perm.ACCESSIBILITY || p == Perm.NOTIF_LISTENER) {
            Toast.makeText(ctx, "Find “Routines” in the list and switch it on", Toast.LENGTH_LONG).show()
        }
    }

    fun persist(r: Routine) { Store.save(r); Setup.sync(ctx) }

    val id = editingId
    if (id != null) {
        val initial = remember(id) { Store.get(id) ?: Routine(id = id, triggers = listOf(Step("manual"))) }
        EditorScreen(
            initial = initial, granted = granted,
            onSave = { persist(it); editingId = null },
            onDelete = { Store.delete(it.id); Setup.sync(ctx); editingId = null },
            onRun = { persist(it); runNow(ctx, it) },
            onNeedPermissions = { persist(initial); editingId = null; tab = 1 },
            modifier = Modifier.statusBarsPadding().navigationBarsPadding(),
        )
        return
    }

    val missingCount = Perm.entries.count { p -> !granted(p) && routines.any { r -> missingPerms(r, granted).contains(p) } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(tab == 0, { tab = 0 }, { Icon(Icons.Filled.Bolt, null) }, label = { Text("Routines") })
                NavigationBarItem(tab == 1, { tab = 1 }, {
                    BadgedBox({ if (missingCount > 0) Badge { Text("$missingCount") } }) { Icon(Icons.Filled.Shield, null) }
                }, label = { Text("Permissions") })
                NavigationBarItem(tab == 2, { tab = 2 }, { Icon(Icons.Filled.History, null) }, label = { Text("Activity") })
            }
        },
    ) { pad ->
        val m = Modifier.padding(pad).consumeWindowInsets(pad)
        when (tab) {
            0 -> HomeScreen(
                routines, granted,
                onOpen = { editingId = it.id },
                onRun = { runNow(ctx, it) },
                onToggle = { persist(it.copy(enabled = !it.enabled)) },
                onNew = { editingId = UUID.randomUUID().toString() },
                modifier = m,
            )
            1 -> PermissionsScreen(routines, granted, grant, m)
            else -> ActivityScreen(logs, { Store.clearLogs() }, m)
        }
    }
}

/** Runs a routine from the UI and tells the user if any action failed (instead of failing silently). */
private fun runNow(ctx: android.content.Context, r: Routine) {
    Toast.makeText(ctx, "Running “${r.name}”", Toast.LENGTH_SHORT).show()
    Engine.run(ctx, r, "Manual") { log -> if (!log.ok) Toast.makeText(ctx, log.detail, Toast.LENGTH_LONG).show() }
}
