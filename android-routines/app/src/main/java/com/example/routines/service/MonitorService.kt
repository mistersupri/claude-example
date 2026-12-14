package com.example.routines.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import com.example.routines.MainActivity
import com.example.routines.R
import com.example.routines.data.Store
import com.example.routines.engine.Engine
import com.example.routines.model.Catalog

/**
 * Foreground service that keeps dynamic receivers alive for triggers Android won't deliver to
 * manifest receivers (charger, screen, headset, Bluetooth, Wi‑Fi, battery, airplane mode).
 */
class MonitorService : Service() {
    private var lastBattery = 100
    private var cm: ConnectivityManager? = null
    private var netCb: ConnectivityManager.NetworkCallback? = null
    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_POWER_CONNECTED -> Engine.fire(c, "charger_on")
                Intent.ACTION_POWER_DISCONNECTED -> Engine.fire(c, "charger_off")
                Intent.ACTION_SCREEN_ON -> Engine.fire(c, "screen_on")
                Intent.ACTION_SCREEN_OFF -> Engine.fire(c, "screen_off")
                Intent.ACTION_USER_PRESENT -> Engine.fire(c, "unlocked")
                Intent.ACTION_HEADSET_PLUG -> Engine.fire(c, "headset", mapOf("state" to if (i.getIntExtra("state", 0) == 1) "in" else "out"))
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> Engine.fire(c, "airplane", mapOf("state" to if (i.getBooleanExtra("state", false)) "on" else "off"))
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val dev = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    else @Suppress("DEPRECATION") i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    val name = runCatching { dev?.name }.getOrNull().orEmpty()
                    Engine.fire(c, if (i.action == BluetoothDevice.ACTION_ACL_CONNECTED) "bt_on" else "bt_off", mapOf("name" to name))
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                    if (level >= 0 && level != lastBattery) {
                        Engine.fire(c, "battery_low", mapOf("level" to "$level", "prev" to "$lastBattery"))
                        lastBattery = level
                    }
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Store.init(this)
        startInForeground()
        if (!registered) register()
        return START_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("monitor", "Background monitor", NotificationManager.IMPORTANCE_MIN))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "monitor")
            .setSmallIcon(R.drawable.ic_stat).setContentTitle("Routines are active")
            .setContentText("Watching for your triggers").setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
    }

    private fun register() {
        registered = true
        val f = IntentFilter().apply {
            listOf(
                Intent.ACTION_POWER_CONNECTED, Intent.ACTION_POWER_DISCONNECTED, Intent.ACTION_SCREEN_ON, Intent.ACTION_SCREEN_OFF,
                Intent.ACTION_USER_PRESENT, Intent.ACTION_HEADSET_PLUG, Intent.ACTION_AIRPLANE_MODE_CHANGED,
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED, Intent.ACTION_BATTERY_CHANGED,
            ).forEach(::addAction)
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, RECEIVER_EXPORTED) else registerReceiver(receiver, f)

        cm = getSystemService(ConnectivityManager::class.java)
        netCb = object : ConnectivityManager.NetworkCallback() {
            private val wifi = mutableSetOf<Network>()
            override fun onAvailable(network: Network) {
                if (wifi.add(network) && wifi.size == 1) Engine.fire(this@MonitorService, "wifi_on")
            }
            override fun onLost(network: Network) {
                if (wifi.remove(network) && wifi.isEmpty()) Engine.fire(this@MonitorService, "wifi_off")
            }
        }
        cm?.registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(), netCb!!)
    }

    override fun onDestroy() {
        if (registered) {
            runCatching { unregisterReceiver(receiver) }
            netCb?.let { runCatching { cm?.unregisterNetworkCallback(it) } }
            registered = false
        }
        super.onDestroy()
    }

    companion object {
        /** Start or stop the monitor depending on whether any enabled routine needs it. */
        fun sync(ctx: Context) {
            Store.init(ctx)
            val need = Store.routines.value.any { r -> r.enabled && r.triggers.any { it.type in Catalog.monitored } }
            val i = Intent(ctx, MonitorService::class.java)
            if (need) runCatching { ctx.startForegroundService(i) } else ctx.stopService(i)
        }
    }
}
