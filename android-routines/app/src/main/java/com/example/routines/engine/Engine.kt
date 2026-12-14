package com.example.routines.engine

import android.content.Context
import com.example.routines.data.Store
import com.example.routines.model.Catalog
import com.example.routines.model.Routine
import com.example.routines.model.RunLog
import com.example.routines.model.Step
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Matches incoming events to routines and runs their actions in order. */
object Engine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** An event happened (e.g. "charger_on"); run every enabled routine whose trigger matches. */
    fun fire(context: Context, type: String, extras: Map<String, String> = emptyMap()) {
        val app = context.applicationContext
        Store.init(app)
        Store.routines.value.filter { r -> r.enabled && r.triggers.any { matches(it, type, extras) } }
            .forEach { run(app, it, Catalog.def(type)?.title ?: type) }
    }

    fun run(context: Context, routine: Routine, source: String = "Manual", onDone: ((RunLog) -> Unit)? = null) {
        val app = context.applicationContext
        scope.launch {
            val failures = mutableListOf<String>()
            for (step in routine.actions) {
                val result = runCatching { Actions.execute(app, step) }
                    .getOrElse { Result.failure(it) }
                result.exceptionOrNull()?.let {
                    failures += "${Catalog.def(step.type)?.title ?: step.type}: ${it.message ?: it.javaClass.simpleName}"
                }
            }
            val entry = RunLog(
                System.currentTimeMillis(), routine.name, source, failures.isEmpty(),
                if (failures.isEmpty()) "${routine.actions.size} action(s) completed" else failures.joinToString("; "),
            )
            Store.log(entry)
            onDone?.invoke(entry)
        }
    }

    private fun matches(t: Step, type: String, e: Map<String, String>): Boolean {
        if (t.type != type) return false
        val p = t.params
        return when (type) {
            "battery_low" -> {
                val thr = p["level"]?.toIntOrNull() ?: 20
                val level = e["level"]?.toIntOrNull() ?: return false
                val prev = e["prev"]?.toIntOrNull() ?: 100
                prev > thr && level <= thr
            }
            "headset" -> (p["state"] ?: "in") == e["state"]
            "airplane" -> (p["state"] ?: "on") == e["state"]
            "bt_on", "bt_off" -> p["name"].isNullOrBlank() || e["name"].orEmpty().contains(p["name"]!!, ignoreCase = true)
            "app_opened", "app_closed" -> p["app"] == e["app"]
            "notification" ->
                (p["app"].isNullOrBlank() || p["app"] == e["app"]) &&
                    (p["contains"].isNullOrBlank() || (e["title"].orEmpty() + " " + e["text"].orEmpty()).contains(p["contains"]!!, ignoreCase = true))
            else -> true
        }
    }
}
