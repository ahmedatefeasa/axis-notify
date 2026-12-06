package com.axisnotify

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifService : NotificationListenerService() {
    private val recent = ArrayDeque<String>()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val p = Tg.prefs(this)
        val ex = sbn.notification.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val body = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val pkg = sbn.packageName

        // Log the last apps seen so the user can find Axis Pay's package name
        val log = (pkg + " | " + title + " | " + body.take(60) + "\n" + p.getString("log", "")).lines().take(15).joinToString("\n")
        p.edit().putString("log", log).apply()

        val filter = p.getString("pkg", "axis")!!.trim().lowercase()
        if (filter.isEmpty() || !pkg.lowercase().contains(filter)) return
        if (body.isBlank()) return

        // Drop duplicates (the same notification often gets re-posted)
        val key = title + body
        if (recent.contains(key)) return
        recent.addLast(key); if (recent.size > 30) recent.removeFirst()

        val text = "$title\n$body"
        val digits = text.replace(Regex("[٠-٩]")) { (it.value[0] - '٠').toString() }
        val phone = Regex("(?:\\+?20)?0?1[0125]\\d{8}").find(digits)?.value ?: "?"
        val amount = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:جنيه|ج\\.?م|EGP|LE)", RegexOption.IGNORE_CASE).find(digits)?.groupValues?.get(1)
            ?: Regex("(?:مبلغ|amount)\\D{0,5}(\\d+(?:[.,]\\d+)?)", RegexOption.IGNORE_CASE).find(digits)?.groupValues?.get(1) ?: "?"

        Tg.send(this, "#تحويل\nالرقم: $phone\nالمبلغ: $amount\n---\n$text")
    }
}
