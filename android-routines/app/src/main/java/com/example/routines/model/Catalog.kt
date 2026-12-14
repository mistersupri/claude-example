package com.example.routines.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.graphics.vector.ImageVector

/** Special permissions / settings the app can ask for. */
enum class Perm(val title: String, val why: String) {
    NOTIFICATIONS("Notifications", "Show notifications from the \"Show notification\" action and keep the background monitor visible."),
    EXACT_ALARM("Alarms & reminders", "Fire time-of-day triggers at the exact minute, even in Doze."),
    OVERLAY("Display over other apps", "Lets routines start apps and screens while running in the background."),
    WRITE_SETTINGS("Modify system settings", "Change brightness and auto-rotate."),
    DND("Do Not Disturb access", "Turn Do Not Disturb on/off and set silent ringer mode."),
    ACCESSIBILITY("Accessibility service", "Detect which app is open, press Home/Back/Recents, lock the screen, take screenshots, force-stop apps and tap Send in Gemini."),
    NOTIF_LISTENER("Notification access", "Trigger a routine when a notification arrives."),
    BLUETOOTH("Nearby devices", "Know which Bluetooth device connected."),
    CALL("Phone calls", "Place calls from the \"Call number\" action."),
    SMS("Send SMS", "Send texts from the \"Send SMS\" action."),
    BATTERY("Unrestricted battery", "Keeps the background monitor alive so triggers are never missed."),
}

enum class Kind { TEXT, LONG_TEXT, NUMBER, APP, CHOICE, TIME, DAYS }

data class Param(
    val key: String,
    val label: String,
    val kind: Kind = Kind.TEXT,
    val options: List<Pair<String, String>> = emptyList(), // value to label
    val default: String = "",
    val optional: Boolean = false,
)

data class Def(
    val id: String,
    val title: String,
    val category: String,
    val icon: ImageVector,
    val params: List<Param> = emptyList(),
    val perms: Set<Perm> = emptySet(),
    /** Summary template; {key} is replaced with a readable parameter value. */
    val summary: String = title,
)

private val onOff = listOf("on" to "On", "off" to "Off")
private val onOffToggle = listOf("on" to "On", "off" to "Off", "toggle" to "Toggle")
private val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

object Catalog {
    val triggers: List<Def> = listOf(
        Def("manual", "Tap to run", "Manual", Icons.Filled.TouchApp, summary = "Run manually / from home shortcut"),
        Def("time", "Time of day", "Time", Icons.Filled.Schedule,
            listOf(Param("time", "Time", Kind.TIME, default = "07:00"), Param("days", "Repeat on", Kind.DAYS, default = "1,2,3,4,5,6,7")),
            setOf(Perm.EXACT_ALARM), "At {time} · {days}"),
        Def("boot", "Phone starts", "Device", Icons.Filled.PowerSettingsNew, summary = "When the phone boots"),
        Def("charger_on", "Charger connected", "Device", Icons.Filled.BatteryChargingFull, perms = setOf(Perm.BATTERY), summary = "Charger connected"),
        Def("charger_off", "Charger disconnected", "Device", Icons.Filled.BatteryAlert, perms = setOf(Perm.BATTERY), summary = "Charger disconnected"),
        Def("battery_low", "Battery drops below", "Device", Icons.Filled.Battery2Bar,
            listOf(Param("level", "Level (%)", Kind.NUMBER, default = "20")), setOf(Perm.BATTERY), "Battery below {level}%"),
        Def("screen_on", "Screen turns on", "Device", Icons.Filled.Brightness7, perms = setOf(Perm.BATTERY), summary = "Screen turns on"),
        Def("unlocked", "Phone unlocked", "Device", Icons.Filled.LockOpen, perms = setOf(Perm.BATTERY), summary = "Phone unlocked"),
        Def("screen_off", "Screen turns off", "Device", Icons.Filled.Brightness3, perms = setOf(Perm.BATTERY), summary = "Screen turns off"),
        Def("headset", "Headphones", "Connectivity", Icons.Filled.Headphones,
            listOf(Param("state", "When", Kind.CHOICE, listOf("in" to "Plugged in", "out" to "Unplugged"), "in")), setOf(Perm.BATTERY), "Headphones {state}"),
        Def("wifi_on", "Wi‑Fi connected", "Connectivity", Icons.Filled.Wifi, perms = setOf(Perm.BATTERY), summary = "Wi‑Fi connected"),
        Def("wifi_off", "Wi‑Fi disconnected", "Connectivity", Icons.Filled.WifiOff, perms = setOf(Perm.BATTERY), summary = "Wi‑Fi disconnected"),
        Def("bt_on", "Bluetooth device connects", "Connectivity", Icons.Filled.Bluetooth,
            listOf(Param("name", "Device name contains", default = "", optional = true)), setOf(Perm.BLUETOOTH, Perm.BATTERY), "Bluetooth {name} connects"),
        Def("bt_off", "Bluetooth device disconnects", "Connectivity", Icons.Filled.BluetoothDisabled,
            listOf(Param("name", "Device name contains", default = "", optional = true)), setOf(Perm.BLUETOOTH, Perm.BATTERY), "Bluetooth {name} disconnects"),
        Def("airplane", "Airplane mode", "Connectivity", Icons.Filled.AirplanemodeActive,
            listOf(Param("state", "Becomes", Kind.CHOICE, onOff, "on")), setOf(Perm.BATTERY), "Airplane mode {state}"),
        Def("app_opened", "App opened", "Apps", Icons.Filled.OpenInNew,
            listOf(Param("app", "App", Kind.APP)), setOf(Perm.ACCESSIBILITY), "{app} opens"),
        Def("app_closed", "App closed", "Apps", Icons.Filled.Close,
            listOf(Param("app", "App", Kind.APP)), setOf(Perm.ACCESSIBILITY), "{app} closes"),
        Def("notification", "Notification received", "Apps", Icons.Filled.Notifications,
            listOf(Param("app", "From app", Kind.APP, optional = true), Param("contains", "Text contains", optional = true)),
            setOf(Perm.NOTIF_LISTENER), "Notification from {app} {contains}"),
    )

    val actions: List<Def> = listOf(
        Def("open_app", "Open app", "Apps", Icons.Filled.Launch, listOf(Param("app", "App", Kind.APP)), setOf(Perm.OVERLAY), "Open {app}"),
        Def("close_app", "Close app", "Apps", Icons.Filled.Cancel,
            listOf(Param("app", "App", Kind.APP),
                Param("mode", "How", Kind.CHOICE, listOf("force" to "Force stop (accessibility)", "kill" to "Kill background process"), "force")),
            setOf(Perm.ACCESSIBILITY), "Close {app}"),
        Def("open_url", "Open link", "Apps", Icons.Filled.Link, listOf(Param("url", "URL", default = "https://")), setOf(Perm.OVERLAY), "Open {url}"),
        Def("flashlight", "Flashlight", "Device", Icons.Filled.FlashlightOn,
            listOf(Param("state", "State", Kind.CHOICE, onOffToggle, "toggle")), summary = "Flashlight {state}"),
        Def("dnd", "Do Not Disturb", "Device", Icons.Filled.DoNotDisturbOn,
            listOf(Param("state", "State", Kind.CHOICE, onOffToggle, "on")), setOf(Perm.DND), "Do Not Disturb {state}"),
        Def("ringer", "Ringer mode", "Device", Icons.Filled.NotificationsOff,
            listOf(Param("mode", "Mode", Kind.CHOICE, listOf("normal" to "Sound", "vibrate" to "Vibrate", "silent" to "Silent"), "vibrate")),
            setOf(Perm.DND), "Ringer: {mode}"),
        Def("volume", "Set volume", "Device", Icons.Filled.VolumeUp,
            listOf(Param("stream", "Stream", Kind.CHOICE, listOf("media" to "Media", "ring" to "Ringtone", "alarm" to "Alarm", "call" to "Call"), "media"),
                Param("percent", "Volume (%)", Kind.NUMBER, default = "50")), summary = "{stream} volume {percent}%"),
        Def("brightness", "Set brightness", "Device", Icons.Filled.BrightnessMedium,
            listOf(Param("percent", "Brightness (%, 0 = auto)", Kind.NUMBER, default = "50")), setOf(Perm.WRITE_SETTINGS), "Brightness {percent}%"),
        Def("rotation", "Auto‑rotate", "Device", Icons.Filled.ScreenRotation,
            listOf(Param("state", "State", Kind.CHOICE, onOff, "on")), setOf(Perm.WRITE_SETTINGS), "Auto‑rotate {state}"),
        Def("vibrate", "Vibrate", "Device", Icons.Filled.Vibration,
            listOf(Param("ms", "Duration (ms)", Kind.NUMBER, default = "400")), summary = "Vibrate {ms} ms"),
        Def("settings", "Open settings page", "Device", Icons.Filled.Settings,
            listOf(Param("page", "Page", Kind.CHOICE, listOf(
                "wifi" to "Wi‑Fi panel", "internet" to "Internet panel", "bluetooth" to "Bluetooth", "airplane" to "Airplane mode",
                "nfc" to "NFC", "location" to "Location", "display" to "Display", "sound" to "Sound", "battery" to "Battery saver", "main" to "Settings"), "wifi")),
            setOf(Perm.OVERLAY), "Open {page} settings"),
        Def("gemini_open", "Open Gemini", "Gemini", Icons.Filled.AutoAwesome, perms = setOf(Perm.OVERLAY), summary = "Open Gemini"),
        Def("gemini_ask", "Ask Gemini", "Gemini", Icons.Filled.QuestionAnswer,
            listOf(Param("prompt", "Prompt", Kind.LONG_TEXT, default = "Summarize today's top news in 5 bullets."),
                Param("send", "Auto‑send", Kind.CHOICE, listOf("yes" to "Yes (needs accessibility)", "no" to "No, just prefill"), "yes")),
            setOf(Perm.OVERLAY, Perm.ACCESSIBILITY), "Ask Gemini: “{prompt}”"),
        Def("assistant", "Voice assistant", "Gemini", Icons.Filled.Mic, perms = setOf(Perm.OVERLAY), summary = "Start voice assistant"),
        Def("global", "System button", "System", Icons.Filled.Smartphone,
            listOf(Param("what", "Press", Kind.CHOICE, listOf(
                "home" to "Home", "back" to "Back", "recents" to "Recent apps", "notifications" to "Notification shade",
                "quick" to "Quick settings", "lock" to "Lock screen", "screenshot" to "Take screenshot", "power" to "Power menu"), "home")),
            setOf(Perm.ACCESSIBILITY), "Press {what}"),
        Def("media", "Media control", "Media", Icons.Filled.PlayCircle,
            listOf(Param("cmd", "Command", Kind.CHOICE, listOf("play_pause" to "Play / pause", "next" to "Next", "prev" to "Previous", "stop" to "Stop"), "play_pause")),
            summary = "Media: {cmd}"),
        Def("notify", "Show notification", "Output", Icons.Filled.NotificationAdd,
            listOf(Param("title", "Title", default = "Routine"), Param("text", "Message", Kind.LONG_TEXT, default = "Hello!")),
            setOf(Perm.NOTIFICATIONS), "Notify “{title}”"),
        Def("speak", "Speak text", "Output", Icons.Filled.RecordVoiceOver,
            listOf(Param("text", "Text", Kind.LONG_TEXT, default = "Good morning")), summary = "Say “{text}”"),
        Def("toast", "Show toast", "Output", Icons.Filled.Message, listOf(Param("text", "Text", default = "Done")), summary = "Toast “{text}”"),
        Def("clipboard", "Copy to clipboard", "Output", Icons.Filled.ContentCopy, listOf(Param("text", "Text", Kind.LONG_TEXT)), summary = "Copy “{text}”"),
        Def("call", "Call number", "Comms", Icons.Filled.Call, listOf(Param("number", "Phone number")), setOf(Perm.CALL), "Call {number}"),
        Def("sms", "Send SMS", "Comms", Icons.Filled.Sms,
            listOf(Param("number", "Phone number"), Param("text", "Message", Kind.LONG_TEXT)), setOf(Perm.SMS), "SMS to {number}"),
        Def("timer", "Start timer", "Time", Icons.Filled.Timer,
            listOf(Param("seconds", "Seconds", Kind.NUMBER, default = "300"), Param("label", "Label", optional = true)), summary = "Timer {seconds}s"),
        Def("wait", "Wait", "Flow", Icons.Filled.HourglassBottom,
            listOf(Param("seconds", "Seconds", Kind.NUMBER, default = "3")), summary = "Wait {seconds}s"),
    )

    private val byId = (triggers + actions).associateBy { it.id }
    fun def(id: String): Def? = byId[id]

    /** Triggers that need the always-on monitor service. */
    val monitored = setOf("charger_on", "charger_off", "battery_low", "screen_on", "unlocked", "screen_off",
        "headset", "wifi_on", "wifi_off", "bt_on", "bt_off", "airplane")

    fun dayText(csv: String): String {
        val set = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        return when {
            set.size == 7 || set.isEmpty() -> "every day"
            set == setOf(1, 2, 3, 4, 5) -> "weekdays"
            set == setOf(6, 7) -> "weekends"
            else -> set.sorted().joinToString(" ") { dayLabels[it - 1] }
        }
    }

    val dayNames = dayLabels

    /** Readable one‑line summary for a configured step. */
    fun describe(step: Step, appLabel: (String) -> String): String {
        val d = def(step.type) ?: return step.type
        var out = d.summary
        d.params.forEach { p ->
            val raw = step.params[p.key] ?: p.default
            val shown = when (p.kind) {
                Kind.APP -> if (raw.isBlank()) "any app" else appLabel(raw)
                Kind.CHOICE -> p.options.firstOrNull { it.first == raw }?.second?.substringBefore(" (")?.lowercase() ?: raw
                Kind.DAYS -> dayText(raw)
                else -> raw.replace("\n", " ").take(48)
            }
            out = out.replace("{${p.key}}", shown)
        }
        return out.replace(Regex("\\{[a-z_]+\\}"), "").replace(Regex("\\s+"), " ").trim().replaceFirstChar { it.uppercase() }
    }
}
