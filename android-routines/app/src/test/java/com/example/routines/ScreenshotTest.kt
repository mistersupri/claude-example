package com.example.routines

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.routines.data.Store
import com.example.routines.model.Perm
import com.example.routines.model.RunLog
import com.example.routines.ui.*
import org.junit.Rule
import org.junit.Test

/** Renders the real composables with Paparazzi (layoutlib) to produce screenshots on the JVM. */
class ScreenshotTest {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, showSystemUi = true, maxPercentDifference = 100.0)

    private val granted = setOf(Perm.NOTIFICATIONS, Perm.EXACT_ALARM, Perm.BLUETOOTH, Perm.BATTERY, Perm.OVERLAY)
    private val isGranted: (Perm) -> Boolean = { it in granted }
    private val routines = Store.seed()

    private fun shot(name: String, dark: Boolean = true, content: @Composable () -> Unit) {
        paparazzi.snapshot(name) {
            RoutinesTheme(dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { content() } }
        }
    }

    @Composable
    private fun Tabs(selected: Int, body: @Composable (Modifier) -> Unit) {
        Scaffold(containerColor = MaterialTheme.colorScheme.background, bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                NavigationBarItem(selected == 0, {}, { Icon(Icons.Filled.Bolt, null) }, label = { Text("Routines") })
                NavigationBarItem(selected == 1, {}, { BadgedBox({ Badge { Text("4") } }) { Icon(Icons.Filled.Shield, null) } }, label = { Text("Permissions") })
                NavigationBarItem(selected == 2, {}, { Icon(Icons.Filled.History, null) }, label = { Text("Activity") })
            }
        }) { body(Modifier.padding(it)) }
    }

    @Test fun home() = shot("1_home") {
        Tabs(0) { m -> HomeScreen(routines, isGranted, {}, {}, {}, {}, m) }
    }

    @Test fun homeLight() = shot("1b_home_light", dark = false) {
        Tabs(0) { m -> HomeScreen(routines, isGranted, {}, {}, {}, {}, m) }
    }

    @Test fun editor() = shot("2_editor") {
        EditorScreen(routines[0].copy(triggers = routines[0].triggers + com.example.routines.model.Step("charger_on")), isGranted, {}, {}, {}, {})
    }

    @Test fun editorGemini() = shot("2b_editor_gemini") {
        EditorScreen(routines[1], isGranted, {}, {}, {}, {})
    }

    @Test fun actionPicker() = shot("3_action_picker") {
        DefPicker("Add action", com.example.routines.model.Catalog.actions, isGranted, {}, {})
    }

    @Test fun permissions() = shot("4_permissions") {
        Tabs(1) { m -> PermissionsScreen(routines, isGranted, {}, m) }
    }

    @Test fun activity() = shot("5_activity") {
        val now = System.currentTimeMillis()
        val logs = listOf(
            RunLog(now - 60_000, "Ask Gemini: news", "Tap to run", true, "1 action(s) completed"),
            RunLog(now - 3_600_000, "Plugged in", "Charger connected", true, "2 action(s) completed"),
            RunLog(now - 7_200_000, "Focus", "Home shortcut", false, "Close app: Enable the Accessibility service in Permissions"),
            RunLog(now - 40_000_000, "Night mode", "Time of day", true, "4 action(s) completed"),
        )
        Tabs(2) { m -> ActivityScreen(logs, {}, m) }
    }
}
