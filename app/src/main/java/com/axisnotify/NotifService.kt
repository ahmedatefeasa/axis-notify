package com.axisnotify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifService : NotificationListenerService() {
    private val h = Handler(Looper.getMainLooper())

    // Every 3 min: heartbeat, retry queued sends, and re-scan the shade for anything missed.
    private val beat = object : Runnable {
        override fun run() {
            Tg.prefs(this@NotifService).edit().putLong("svc_beat", System.currentTimeMillis()).apply()
            Thread { Tg.ping(this@NotifService) }.start()
            scan()
            h.postDelayed(this, 3 * 60 * 1000L)
        }
    }

    override fun onListenerConnected() {
        keepAlive()
        h.removeCallbacks(beat); h.post(beat)
    }

    override fun onListenerDisconnected() {
        h.removeCallbacks(beat)
        requestRebind(ComponentName(this, NotifService::class.java))
    }

    /** Foreground mode so aggressive battery managers (Honor/Huawei) don't freeze the app. */
    private fun keepAlive() = try {
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("run", "تشغيل الخدمة", NotificationManager.IMPORTANCE_MIN))
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "run") else Notification.Builder(this)
        val n = b.setSmallIcon(android.R.drawable.ic_dialog_email).setContentTitle("Axis Notify شغال")
            .setContentText("بيتابع تحويلات Axis Pay").setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(1, n)
    } catch (e: Exception) { }

    private fun scan() = try { activeNotifications?.forEach { handle(it) } } catch (e: Exception) { }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val filter = Tg.prefs(this).getString("pkg", "axis")!!.trim().lowercase()
        if (filter.isNotEmpty() && !sbn.packageName.lowercase().contains(filter)) return
        if (sbn.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        if (body.isBlank() || !Tg.firstTime(this, body)) return
        Tg.send(this, title, body)  // the bot parses, matches and activates
        Store.parse(body)?.let { Store.add(this, it.copy(time = sbn.postTime)) }
        sendBroadcast(Intent("com.axisnotify.NEW").setPackage(packageName))
    }
}
