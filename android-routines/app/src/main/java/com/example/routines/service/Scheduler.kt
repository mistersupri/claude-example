package com.example.routines.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.routines.data.Store
import com.example.routines.engine.Engine
import com.example.routines.model.Step
import java.util.Calendar

/** Schedules exact alarms for every enabled "Time of day" trigger. */
object Scheduler {
    private const val EXTRA_ID = "routine_id"

    fun sync(ctx: Context) {
        Store.init(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        val prefs = ctx.getSharedPreferences("alarms", Context.MODE_PRIVATE)
        // cancel everything we scheduled before
        prefs.all.keys.forEach { am.cancel(pending(ctx, it, "")) }
        prefs.edit().clear().apply()

        Store.routines.value.filter { it.enabled }.forEach { r ->
            val next = r.triggers.filter { it.type == "time" }.mapNotNull { nextTime(it) }.minOrNull() ?: return@forEach
            val pi = pending(ctx, r.id, r.id)
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pi)
            prefs.edit().putLong(r.id, next).apply()
        }
    }

    private fun pending(ctx: Context, key: String, routineId: String) = PendingIntent.getBroadcast(
        ctx, key.hashCode(), Intent(ctx, AlarmReceiver::class.java).putExtra(EXTRA_ID, routineId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Next occurrence (epoch ms) of an HH:mm + weekday-set trigger, or null if misconfigured. */
    fun nextTime(step: Step, from: Calendar = Calendar.getInstance()): Long? {
        val (h, m) = step.params["time"].orEmpty().split(":").map { it.toIntOrNull() ?: return null }.let { if (it.size == 2) it[0] to it[1] else return null }
        val days = step.params["days"].orEmpty().split(",").mapNotNull { it.trim().toIntOrNull() }.toSet().ifEmpty { (1..7).toSet() }
        for (offset in 0..7) {
            val c = (from.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, offset)
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }
            val dow = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1 // Mon=1..Sun=7
            if (c.timeInMillis > from.timeInMillis && dow in days) return c.timeInMillis
        }
        return null
    }

    class AlarmReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            Store.init(context)
            val r = Store.get(intent.getStringExtra(EXTRA_ID).orEmpty())
            if (r != null && r.enabled) Engine.run(context, r, "Time of day")
            sync(context)
        }
    }
}
