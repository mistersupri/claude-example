package com.example.routines.engine

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.telephony.SmsManager
import android.view.KeyEvent
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.example.routines.R
import com.example.routines.model.Step
import com.example.routines.service.AutomationService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Executes one configured action. Throws with a human-readable message on failure. */
object Actions {
    const val GEMINI_PKG = "com.google.android.apps.bard"

    private var torchOn = false
    private var torchRegistered = false

    suspend fun execute(ctx: Context, step: Step): Result<Unit> = runCatching {
        val p = step.params
        fun str(k: String) = p[k].orEmpty()
        fun int(k: String, d: Int) = p[k]?.toIntOrNull() ?: d

        when (step.type) {
            "open_app" -> openApp(ctx, str("app"))
            "close_app" -> closeApp(ctx, str("app"), str("mode").ifBlank { "force" })
            "open_url" -> start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(str("url"))))
            "flashlight" -> flashlight(ctx, str("state").ifBlank { "toggle" })
            "dnd" -> dnd(ctx, str("state"))
            "ringer" -> ringer(ctx, str("mode"))
            "volume" -> volume(ctx, str("stream"), int("percent", 50))
            "brightness" -> brightness(ctx, int("percent", 50))
            "rotation" -> {
                need(Settings.System.canWrite(ctx), "Allow \"Modify system settings\" in Permissions")
                Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (str("state") == "on") 1 else 0)
            }
            "vibrate" -> {
                val v = ctx.getSystemService(Vibrator::class.java)
                v.vibrate(VibrationEffect.createOneShot(int("ms", 400).toLong().coerceIn(10, 5000), VibrationEffect.DEFAULT_AMPLITUDE))
            }
            "settings" -> openSettings(ctx, str("page"))
            "gemini_open" -> openGemini(ctx)
            "gemini_ask" -> askGemini(ctx, str("prompt"), str("send") != "no")
            "assistant" -> assistant(ctx)
            "global" -> global(str("what"))
            "media" -> media(ctx, str("cmd"))
            "notify" -> notify(ctx, str("title"), str("text"))
            "speak" -> speak(ctx, str("text"))
            "toast" -> Handler(Looper.getMainLooper()).post { Toast.makeText(ctx, str("text"), Toast.LENGTH_LONG).show() }
            "clipboard" -> ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("routine", str("text")))
            "call" -> {
                need(granted(ctx, Manifest.permission.CALL_PHONE), "Allow \"Phone calls\" in Permissions")
                start(ctx, Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(str("number")))))
            }
            "sms" -> {
                need(granted(ctx, Manifest.permission.SEND_SMS), "Allow \"Send SMS\" in Permissions")
                val sms = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else @Suppress("DEPRECATION") SmsManager.getDefault()
                sms.sendMultipartTextMessage(str("number"), null, sms.divideMessage(str("text")), null, null)
            }
            "timer" -> start(ctx, Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, int("seconds", 300))
                .putExtra(AlarmClock.EXTRA_MESSAGE, str("label")).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
            "wait" -> delay(int("seconds", 3) * 1000L)
            else -> error("Unknown action ${step.type}")
        }
        Unit
    }

    private fun need(ok: Boolean, msg: String) { if (!ok) error(msg) }
    private fun granted(ctx: Context, perm: String) = ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

    fun start(ctx: Context, intent: Intent) {
        ctx.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---- apps -------------------------------------------------------------------------------

    private fun openApp(ctx: Context, pkg: String) {
        need(pkg.isNotBlank(), "No app selected")
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: error("$pkg is not installed")
        start(ctx, i)
    }

    private suspend fun closeApp(ctx: Context, pkg: String, mode: String) {
        need(pkg.isNotBlank(), "No app selected")
        val svc = AutomationService.instance
        if (mode == "force" && svc != null) {
            start(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
            delay(900)
            val labels = listOf("Force stop", "Paksa berhenti", "Paksa henti", "Forcer l'arrêt", "Beenden erzwingen")
            val tapped = svc.clickText(labels, 3000)
            if (tapped) {
                delay(500)
                svc.clickText(listOf("OK", "Force stop", "Paksa berhenti", "Paksa henti", "Ya", "Yes"), 2500)
            }
            delay(300)
            svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            need(tapped, "Couldn't find the Force stop button (app may already be stopped)")
        } else {
            svc?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
            delay(500)
            ctx.getSystemService(android.app.ActivityManager::class.java).killBackgroundProcesses(pkg)
        }
    }

    // ---- device -----------------------------------------------------------------------------

    private suspend fun flashlight(ctx: Context, state: String) {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val id = cm.cameraIdList.firstOrNull {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true && c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        } ?: error("No flashlight on this device")
        if (!torchRegistered) {
            torchRegistered = true
            cm.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == id) torchOn = enabled }
            }, Handler(Looper.getMainLooper()))
            delay(150)
        }
        val target = when (state) { "on" -> true; "off" -> false; else -> !torchOn }
        cm.setTorchMode(id, target)
        torchOn = target
    }

    private fun dnd(ctx: Context, state: String) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        need(nm.isNotificationPolicyAccessGranted, "Allow \"Do Not Disturb access\" in Permissions")
        val on = when (state) { "on" -> true; "off" -> false; else -> nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL }
        nm.setInterruptionFilter(if (on) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
    }

    private fun ringer(ctx: Context, mode: String) {
        val am = ctx.getSystemService(AudioManager::class.java)
        if (mode == "silent") need(ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted, "Allow \"Do Not Disturb access\" in Permissions")
        am.ringerMode = when (mode) { "silent" -> AudioManager.RINGER_MODE_SILENT; "vibrate" -> AudioManager.RINGER_MODE_VIBRATE; else -> AudioManager.RINGER_MODE_NORMAL }
    }

    private fun volume(ctx: Context, stream: String, pct: Int) {
        val am = ctx.getSystemService(AudioManager::class.java)
        val s = when (stream) { "ring" -> AudioManager.STREAM_RING; "alarm" -> AudioManager.STREAM_ALARM; "call" -> AudioManager.STREAM_VOICE_CALL; else -> AudioManager.STREAM_MUSIC }
        am.setStreamVolume(s, (am.getStreamMaxVolume(s) * pct.coerceIn(0, 100) / 100f).toInt(), 0)
    }

    private fun brightness(ctx: Context, pct: Int) {
        need(Settings.System.canWrite(ctx), "Allow \"Modify system settings\" in Permissions")
        val cr = ctx.contentResolver
        if (pct <= 0) {
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC)
        } else {
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
            Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, (pct.coerceIn(1, 100) * 255 / 100))
        }
    }

    private fun openSettings(ctx: Context, page: String) {
        val action = when (page) {
            "wifi" -> Settings.Panel.ACTION_WIFI
            "internet" -> Settings.Panel.ACTION_INTERNET_CONNECTIVITY
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "airplane" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            "nfc" -> Settings.ACTION_NFC_SETTINGS
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        start(ctx, Intent(action))
    }

    // ---- gemini -----------------------------------------------------------------------------

    private fun openGemini(ctx: Context) {
        val i = ctx.packageManager.getLaunchIntentForPackage(GEMINI_PKG)
        start(ctx, i ?: Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app")))
    }

    /**
     * Opens the default digital assistant overlay (Gemini's "Ask Gemini" bar with mic / Live) the same way
     * the power-button long-press does. Tries the assist intents in order of fidelity.
     * Gemini must be selected under Settings > Apps > Default apps > Digital assistant app.
     */
    private fun assistant(ctx: Context) {
        val attempts = listOf(Intent.ACTION_ASSIST, "android.intent.action.VOICE_ASSIST", Intent.ACTION_VOICE_COMMAND, Intent.ACTION_SEARCH_LONG_PRESS)
        for (action in attempts) {
            try { start(ctx, Intent(action)); return } catch (_: Exception) { /* try next */ }
        }
        error("No assistant handled the request. Set Gemini as the digital assistant app in Settings")
    }

    private suspend fun askGemini(ctx: Context, prompt: String, autoSend: Boolean) {
        need(prompt.isNotBlank(), "Prompt is empty")
        val installed = ctx.packageManager.getLaunchIntentForPackage(GEMINI_PKG) != null
        if (installed) {
            start(ctx, Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(GEMINI_PKG).putExtra(Intent.EXTRA_TEXT, prompt))
            val svc = AutomationService.instance
            if (autoSend && svc != null) {
                delay(2200)
                svc.clickText(listOf("Send", "Kirim", "Submit", "Send message"), 5000)
            }
        } else {
            start(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://gemini.google.com/app?q=" + Uri.encode(prompt))))
        }
    }

    // ---- system / media / output --------------------------------------------------------------

    private fun global(what: String) {
        val svc = AutomationService.instance ?: error("Enable the Accessibility service in Permissions")
        val action = when (what) {
            "back" -> AccessibilityService.GLOBAL_ACTION_BACK
            "recents" -> AccessibilityService.GLOBAL_ACTION_RECENTS
            "notifications" -> AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            "quick" -> AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
            "lock" -> AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN
            "screenshot" -> AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT
            "power" -> AccessibilityService.GLOBAL_ACTION_POWER_DIALOG
            else -> AccessibilityService.GLOBAL_ACTION_HOME
        }
        need(svc.performGlobalAction(action), "System refused the button press")
    }

    private fun media(ctx: Context, cmd: String) {
        val code = when (cmd) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val am = ctx.getSystemService(AudioManager::class.java)
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
    }

    private var notifId = 100

    private fun notify(ctx: Context, title: String, text: String) {
        need(Build.VERSION.SDK_INT < 33 || granted(ctx, Manifest.permission.POST_NOTIFICATIONS), "Allow \"Notifications\" in Permissions")
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("routine_msgs", "Routine messages", NotificationManager.IMPORTANCE_DEFAULT))
        val n = android.app.Notification.Builder(ctx, "routine_msgs")
            .setSmallIcon(R.drawable.ic_stat).setContentTitle(title).setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build()
        nm.notify(notifId++, n)
    }

    private suspend fun speak(ctx: Context, text: String) {
        val ready = CompletableDeferred<Boolean>()
        var tts: TextToSpeech? = null
        tts = TextToSpeech(ctx.applicationContext) { ready.complete(it == TextToSpeech.SUCCESS) }
        try {
            need(withTimeoutOrNull(5000) { ready.await() } == true, "Text-to-speech unavailable")
            val done = CompletableDeferred<Unit>()
            tts.language = Locale.getDefault()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(id: String?) {}
                override fun onDone(id: String?) { done.complete(Unit) }
                @Deprecated("Deprecated in Java") override fun onError(id: String?) { done.complete(Unit) }
            })
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "routine")
            withTimeoutOrNull(30_000) { done.await() }
        } finally {
            tts.shutdown()
        }
    }
}
