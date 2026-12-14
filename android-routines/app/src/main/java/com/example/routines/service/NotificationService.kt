package com.example.routines.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.routines.engine.Engine

/** Feeds the "Notification received" trigger. */
class NotificationService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val e = sbn.notification.extras
        Engine.fire(
            this, "notification",
            mapOf(
                "app" to sbn.packageName,
                "title" to e.getCharSequence("android.title")?.toString().orEmpty(),
                "text" to e.getCharSequence("android.text")?.toString().orEmpty(),
            ),
        )
    }
}
