package com.example.routines

import android.app.Application
import android.content.Context
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.content.Intent
import android.graphics.drawable.Icon
import com.example.routines.data.Store
import com.example.routines.service.MonitorService
import com.example.routines.service.Scheduler

class RoutinesApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Setup.sync(this)
    }
}

object Setup {
    /** Re-applies everything derived from the routine list: alarms, monitor service, launcher shortcuts. */
    fun sync(ctx: Context) {
        Store.init(ctx)
        Scheduler.sync(ctx)
        MonitorService.sync(ctx)
        shortcuts(ctx)
    }

    private fun shortcuts(ctx: Context) {
        val sm = ctx.getSystemService(ShortcutManager::class.java) ?: return
        val list = Store.routines.value.filter { it.hasManual }.take(4).map { r ->
            ShortcutInfo.Builder(ctx, r.id)
                .setShortLabel(r.name)
                .setIcon(Icon.createWithResource(ctx, R.drawable.ic_stat))
                .setIntent(Intent(ctx, RunRoutineActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(RunRoutineActivity.EXTRA, r.id))
                .build()
        }
        runCatching { sm.dynamicShortcuts = list }
    }
}
