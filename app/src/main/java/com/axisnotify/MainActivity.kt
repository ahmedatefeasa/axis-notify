package com.axisnotify

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private lateinit var logView: TextView

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        val p = Tg.prefs(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40) }
        fun field(hint: String, key: String, def: String) = EditText(this).apply {
            this.hint = hint; setText(p.getString(key, def)); col.addView(this)
        }
        fun btn(t: String, f: () -> Unit) = col.addView(Button(this).apply { text = t; setOnClickListener { f() } })

        col.addView(TextView(this).apply { text = "Axis Pay → Telegram"; textSize = 22f })
        val token = field("Bot Token", "token", "")
        val chat = field("Chat ID", "chat", "")
        val pkg = field("App package filter (e.g. axis)", "pkg", "axis")
        btn("حفظ") {
            p.edit().putString("token", token.text.toString().trim()).putString("chat", chat.text.toString().trim())
                .putString("pkg", pkg.text.toString().trim()).apply()
            Toast.makeText(this, "تم الحفظ", Toast.LENGTH_SHORT).show()
        }
        btn("1) تفعيل صلاحية قراءة الإشعارات") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        btn("2) إلغاء تحسين البطارية") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }
        btn("إرسال رسالة تجربة") { Tg.send(this, "✅ تجربة من Axis Notify") }
        btn("تحديث السجل") { refresh() }
        col.addView(TextView(this).apply { text = "آخر الإشعارات (التطبيق | العنوان | النص):" })
        logView = TextView(this).apply { textSize = 11f }
        col.addView(logView)
        setContentView(ScrollView(this).apply { addView(col) })
        refresh()
    }

    private fun refresh() { logView.text = Tg.prefs(this).getString("log", "") }
    override fun onResume() { super.onResume(); if (::logView.isInitialized) refresh() }
}
