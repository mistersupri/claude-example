package com.example.routines.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.routines.model.Perm

/** Checks and requests every permission/special access the catalog can need. */
object Perms {
    private fun runtime(p: Perm): String? = when (p) {
        Perm.NOTIFICATIONS -> if (Build.VERSION.SDK_INT >= 33) Manifest.permission.POST_NOTIFICATIONS else null
        Perm.BLUETOOTH -> if (Build.VERSION.SDK_INT >= 31) Manifest.permission.BLUETOOTH_CONNECT else null
        Perm.CALL -> Manifest.permission.CALL_PHONE
        Perm.SMS -> Manifest.permission.SEND_SMS
        else -> null
    }

    fun isGranted(ctx: Context, p: Perm): Boolean = when (p) {
        Perm.NOTIFICATIONS, Perm.BLUETOOTH, Perm.CALL, Perm.SMS ->
            runtime(p)?.let { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED } ?: true
        Perm.EXACT_ALARM -> Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
        Perm.OVERLAY -> Settings.canDrawOverlays(ctx)
        Perm.WRITE_SETTINGS -> Settings.System.canWrite(ctx)
        Perm.DND -> ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        Perm.ACCESSIBILITY -> Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().contains("${ctx.packageName}/") && Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().contains("AutomationService")
        Perm.NOTIF_LISTENER -> NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)
        Perm.BATTERY -> ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
    }

    /** Runtime permission string to ask via the system dialog, or null if this one needs a settings screen. */
    fun runtimePermission(p: Perm) = runtime(p)

    /** The Settings screen where the user grants a special permission. */
    fun settingsIntent(ctx: Context, p: Perm): Intent {
        val pkg = Uri.parse("package:${ctx.packageName}")
        return when (p) {
            Perm.EXACT_ALARM -> Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg)
            Perm.OVERLAY -> Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, pkg)
            Perm.WRITE_SETTINGS -> Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg)
            Perm.DND -> Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
            Perm.ACCESSIBILITY -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            Perm.NOTIF_LISTENER -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            Perm.BATTERY -> Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg)
            else -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkg) // runtime perms fallback
        }
    }
}
