package com.example.routines.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A single configured trigger or action: a catalog id plus its parameter values. */
data class Step(val type: String, val params: Map<String, String> = emptyMap()) {
    fun toJson() = JSONObject().put("type", type).put("params", JSONObject(params as Map<*, *>))

    companion object {
        fun fromJson(o: JSONObject): Step {
            val p = o.optJSONObject("params")
            val map = mutableMapOf<String, String>()
            p?.keys()?.forEach { map[it] = p.optString(it) }
            return Step(o.getString("type"), map)
        }
    }
}

data class Routine(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "New routine",
    val enabled: Boolean = true,
    val color: Int = 0,
    val triggers: List<Step> = emptyList(),
    val actions: List<Step> = emptyList(),
) {
    /** True when it can fire without the user tapping it. */
    val isAutomatic get() = triggers.any { it.type != "manual" }
    val hasManual get() = triggers.any { it.type == "manual" } || triggers.isEmpty()

    fun toJson() = JSONObject()
        .put("id", id).put("name", name).put("enabled", enabled).put("color", color)
        .put("triggers", JSONArray(triggers.map { it.toJson() }))
        .put("actions", JSONArray(actions.map { it.toJson() }))

    companion object {
        fun fromJson(o: JSONObject): Routine {
            fun steps(k: String) = o.optJSONArray(k)?.let { a ->
                (0 until a.length()).map { Step.fromJson(a.getJSONObject(it)) }
            } ?: emptyList()
            return Routine(
                o.getString("id"), o.optString("name", "Routine"), o.optBoolean("enabled", true),
                o.optInt("color", 0), steps("triggers"), steps("actions"),
            )
        }
    }
}

data class RunLog(
    val time: Long,
    val routine: String,
    val source: String,
    val ok: Boolean,
    val detail: String,
) {
    fun toJson() = JSONObject().put("t", time).put("r", routine).put("s", source).put("ok", ok).put("d", detail)

    companion object {
        fun fromJson(o: JSONObject) = RunLog(o.getLong("t"), o.getString("r"), o.getString("s"), o.getBoolean("ok"), o.getString("d"))
    }
}
