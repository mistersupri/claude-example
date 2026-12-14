package com.example.routines.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.routines.engine.Engine
import com.example.routines.Setup

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Setup.sync(context)
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) Engine.fire(context, "boot")
    }
}
