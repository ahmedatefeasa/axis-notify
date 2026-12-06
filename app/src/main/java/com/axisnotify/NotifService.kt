package com.axisnotify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.*

class NotifService : NotificationListenerService() {
    private val recent = ArrayDeque<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val filter = Tg.prefs(this).getString("pkg", "axis")!!.trim().lowercase()
        if (filter.isNotEmpty() && !sbn.packageName.lowercase().contains(filter)) return
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: return
        val key = sbn.key + body
        if (recent.contains(key)) return
        recent.addLast(key); if (recent.size > 50) recent.removeFirst()

        val tx = Store.parse(body) ?: return
        Store.add(this, tx)
        val amt = if (tx.amount % 1.0 == 0.0) tx.amount.toLong().toString() else tx.amount.toString()
        val time = SimpleDateFormat("hh:mm a  dd/MM", Locale("ar")).format(Date(tx.time))
        Tg.send(this, "💰 $title\n👤 ${tx.name.ifEmpty { "-" }}\n📱 ${tx.phone.ifEmpty { "-" }}\n💵 $amt جنيه\n🕒 $time\n#TX|${tx.phone}|$amt")
        sendBroadcast(android.content.Intent("com.axisnotify.NEW").setPackage(packageName))
    }
}
