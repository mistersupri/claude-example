package com.example.routines.data

import android.content.Context
import com.example.routines.model.Routine
import com.example.routines.model.RunLog
import com.example.routines.model.Step
import org.json.JSONArray
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Tiny JSON-in-SharedPreferences persistence; fine for a few dozen routines. */
object Store {
    private lateinit var ctx: Context
    private val prefs get() = ctx.getSharedPreferences("routines", Context.MODE_PRIVATE)

    private val _routines = MutableStateFlow<List<Routine>>(emptyList())
    val routines: StateFlow<List<Routine>> = _routines
    private val _logs = MutableStateFlow<List<RunLog>>(emptyList())
    val logs: StateFlow<List<RunLog>> = _logs

    @Synchronized
    fun init(context: Context) {
        if (this::ctx.isInitialized) return
        ctx = context.applicationContext
        val raw = prefs.getString("routines", null)
        _routines.value = if (raw == null) seed() else runCatching {
            JSONArray(raw).let { a -> (0 until a.length()).map { Routine.fromJson(a.getJSONObject(it)) } }
        }.getOrDefault(emptyList())
        if (raw == null) persist()
        _logs.value = runCatching {
            JSONArray(prefs.getString("logs", "[]")).let { a -> (0 until a.length()).map { RunLog.fromJson(a.getJSONObject(it)) } }
        }.getOrDefault(emptyList())
    }

    private fun persist() {
        prefs.edit().putString("routines", JSONArray(_routines.value.map { it.toJson() }).toString()).apply()
    }

    @Synchronized
    fun save(r: Routine) {
        val list = _routines.value
        _routines.value = if (list.any { it.id == r.id }) list.map { if (it.id == r.id) r else it } else list + r
        persist()
    }

    @Synchronized
    fun delete(id: String) {
        _routines.value = _routines.value.filterNot { it.id == id }
        persist()
    }

    fun get(id: String) = _routines.value.firstOrNull { it.id == id }

    @Synchronized
    fun log(entry: RunLog) {
        _logs.value = (listOf(entry) + _logs.value).take(60)
        prefs.edit().putString("logs", JSONArray(_logs.value.map { it.toJson() }).toString()).apply()
    }

    @Synchronized
    fun clearLogs() {
        _logs.value = emptyList()
        prefs.edit().remove("logs").apply()
    }

    /** Starter routines that show off the trigger/action model. */
    fun seed(): List<Routine> = listOf(
        Routine(
            name = "Night mode", color = 0, enabled = true,
            triggers = listOf(Step("time", mapOf("time" to "22:30", "days" to "1,2,3,4,5,6,7"))),
            actions = listOf(
                Step("dnd", mapOf("state" to "on")),
                Step("brightness", mapOf("percent" to "10")),
                Step("volume", mapOf("stream" to "media", "percent" to "15")),
                Step("notify", mapOf("title" to "Night mode", "text" to "Do Not Disturb is on. Sleep well.")),
            ),
        ),
        Routine(
            name = "Ask Gemini: news", color = 2, enabled = true,
            triggers = listOf(Step("manual")),
            actions = listOf(
                Step("gemini_ask", mapOf("prompt" to "Give me today's top 5 news headlines with one-line summaries.", "send" to "yes")),
            ),
        ),
        Routine(
            name = "Focus", color = 1, enabled = true,
            triggers = listOf(Step("manual")),
            actions = listOf(
                Step("close_app", mapOf("app" to "com.instagram.android", "mode" to "force")),
                Step("dnd", mapOf("state" to "on")),
                Step("open_app", mapOf("app" to "com.android.chrome")),
            ),
        ),
        Routine(
            name = "Flashlight", color = 3, enabled = true,
            triggers = listOf(Step("manual")),
            actions = listOf(Step("flashlight", mapOf("state" to "toggle"))),
        ),
        Routine(
            name = "Plugged in", color = 4, enabled = false,
            triggers = listOf(Step("charger_on")),
            actions = listOf(
                Step("speak", mapOf("text" to "Charging started")),
                Step("brightness", mapOf("percent" to "30")),
            ),
        ),
        Routine(
            name = "Headphones music", color = 5, enabled = false,
            triggers = listOf(Step("headset", mapOf("state" to "in"))),
            actions = listOf(Step("volume", mapOf("stream" to "media", "percent" to "40")), Step("media", mapOf("cmd" to "play_pause"))),
        ),
    )
}
