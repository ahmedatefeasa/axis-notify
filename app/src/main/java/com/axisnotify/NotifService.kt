package com.axisnotify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.os.Handler
import android.os.Looper

class NotifService : NotificationListenerService() {
    private val h = Handler(Looper.getMainLooper())
    private val beat = object : Runnable {
        override fun run() { Thread { Tg.ping(this@NotifService) }.start(); h.postDelayed(this, 10 * 60 * 1000L) }
    }
    override fun onListenerConnected() { h.removeCallbacks(beat); h.post(beat) }
    override fun onListenerDisconnected() { h.removeCallbacks(beat); requestRebind(android.content.ComponentName(this, NotifService::class.java)) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val filter = Tg.prefs(this).getString("pkg", "axis")!!.trim().lowercase()
        if (filter.isNotEmpty() && !sbn.packageName.lowercase().contains(filter)) return
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return  // bundled summary, not a real transfer
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        if (!Tg.firstTime(this, body)) return

        Tg.send(this, title, body)  // the bot parses, matches and activates
        Store.parse(body)?.let { Store.add(this, it) }
        sendBroadcast(android.content.Intent("com.axisnotify.NEW").setPackage(packageName))
    }
}
