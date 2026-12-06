package com.axisnotify

import android.app.Activity
import android.app.AlertDialog
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.widget.*
import java.util.*

class MainActivity : Activity() {
    private val bg = Color.parseColor("#0F1115"); private val card = Color.parseColor("#1A1D24")
    private val accent = Color.parseColor("#22C55E"); private val muted = Color.parseColor("#8B93A7")
    private lateinit var list: LinearLayout; private lateinit var todayTv: TextView
    private lateinit var countTv: TextView; private lateinit var status: TextView
    private val rx = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) = render() }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun box(color: Int, r: Int = 16) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }
    private fun tv(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        window.statusBarColor = bg
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg); setPadding(dp(16), dp(16), dp(16), 0); layoutDirection = View.LAYOUT_DIRECTION_RTL }

        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(tv("التحويلات", 24f, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(tv("⚙", 24f).apply { setPadding(dp(12), 0, dp(4), 0); setOnClickListener { settings() } })
        root.addView(top)
        status = tv("", 13f).apply { setPadding(0, dp(4), 0, dp(12)); setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } }
        root.addView(status)

        val sum = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = box(Color.parseColor("#14532D"), 20); setPadding(dp(20), dp(18), dp(20), dp(18)) }
        sum.addView(tv("إجمالي النهارده", 14f, Color.parseColor("#BBF7D0")))
        todayTv = tv("0 ج", 34f, bold = true); sum.addView(todayTv)
        countTv = tv("", 13f, Color.parseColor("#BBF7D0")); sum.addView(countTv)
        root.addView(sum)
        root.addView(tv("آخر التحويلات", 15f, muted).apply { setPadding(dp(4), dp(18), 0, dp(8)) })

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, 0, dp(16)) }
        root.addView(ScrollView(this).apply { addView(list) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        if (Tg.key(this).isEmpty()) settings()
    }

    override fun onResume() {
        super.onResume(); render()
        val f = IntentFilter("com.axisnotify.NEW")
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(rx, f, RECEIVER_NOT_EXPORTED) else registerReceiver(rx, f)
    }
    override fun onPause() { super.onPause(); unregisterReceiver(rx) }

    /** Force Android to re-bind the listener (Honor often leaves it unbound after updates/freezes). */
    private fun rebind() {
        val cn = ComponentName(this, NotifService::class.java)
        try {
            packageManager.setComponentEnabledSetting(cn, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED, android.content.pm.PackageManager.DONT_KILL_APP)
            packageManager.setComponentEnabledSetting(cn, android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED, android.content.pm.PackageManager.DONT_KILL_APP)
            android.service.notification.NotificationListenerService.requestRebind(cn)
        } catch (e: Exception) { }
        status.postDelayed({ render() }, 8000)
    }

    private fun fmt(a: Double) = if (a % 1.0 == 0.0) "%,d".format(a.toLong()) else "%,.2f".format(a)

    private fun render() {
        val on = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true
        val p = Tg.prefs(this); val net = p.getBoolean("online", false); val pend = p.getInt("pending", 0)
        val alive = System.currentTimeMillis() - p.getLong("svc_beat", 0) < 7 * 60 * 1000L
        if (on && !alive) rebind()
        status.text = when { !on -> "● متوقف — اضغط هنا لتفعيل صلاحية الإشعارات"
            !alive -> "● الخدمة كانت واقفة، بيعاد تشغيلها… لو فضلت كده اقفل صلاحية الإشعارات وافتحها"
            !net -> "● شغال بس البوت مش متوصل" + (if (pend > 0) " ($pend مستني)" else "")
            else -> "● شغال ومتوصل بالبوت" + (if (pend > 0) " ($pend مستني)" else "") }
        status.setTextColor(if (on && net && alive) accent else if (on) Color.parseColor("#FBBF24") else Color.parseColor("#F87171"))

        val txs = Store.all(this)
        val today = txs.filter { DateUtils.isToday(it.time) }
        todayTv.text = fmt(today.sumOf { it.amount }) + " ج"
        countTv.text = "${today.size} تحويل النهارده • ${txs.size} إجمالي"

        list.removeAllViews()
        if (txs.isEmpty()) list.addView(tv("لسه مفيش تحويلات", 14f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(40), 0, 0) })
        for (t in txs.take(200)) {
            val row = LinearLayout(this).apply { background = box(card); setPadding(dp(16), dp(14), dp(16), dp(14)); gravity = Gravity.CENTER_VERTICAL }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(tv(t.name.ifEmpty { "بدون اسم" }, 15f, bold = true).apply { maxLines = 1 })
            info.addView(tv(t.phone.ifEmpty { "-" }, 13f, muted))
            info.addView(tv(DateUtils.getRelativeTimeSpanString(t.time).toString(), 11f, muted))
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(tv("+" + fmt(t.amount), 18f, accent, true))
            row.setOnClickListener {
                (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("phone", t.phone))
                Toast.makeText(this, "اتنسخ الرقم", Toast.LENGTH_SHORT).show()
            }
            list.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
    }

    private fun settings() {
        val p = Tg.prefs(this)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0) }
        fun field(h: String, k: String, d: String) = EditText(this).apply { hint = h; setText(p.getString(k, d)); col.addView(this) }
        val url = field("رابط البوت", "url", Tg.DEF_URL); val key = EditText(this).apply { hint = "Ingest Token (AXIS_INGEST_TOKEN)"; setText(Tg.key(this@MainActivity)); inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD; col.addView(this) }; val pkg = field("فلتر التطبيق", "pkg", "axis")
        fun save() = p.edit().putString("url", url.text.toString().trim()).putString("pkg", pkg.text.toString().trim()).apply().also { Tg.setKey(this, key.text.toString()) }
        fun btn(t: String, f: () -> Unit) = col.addView(Button(this).apply { text = t; isAllCaps = false; setOnClickListener { f() } })
        btn("صلاحية قراءة الإشعارات") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        btn("إلغاء تحسين البطارية") { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))) }
        btn("اختبار الاتصال بالبوت") {
            save(); Thread { val ok = Tg.ping(this); runOnUiThread { render(); val n = Tg.key(this).length
                val msg = when { ok -> "✅ متوصل بالبوت"; n == 0 -> "❌ التوكن فاضي، اكتبه واضغط اختبار تاني"
                    Tg.lastCode == 404 || Tg.lastCode == 401 -> "❌ البوت رفض التوكن (طوله $n حرف). اتأكد إنه نفس AXIS_INGEST_TOKEN بالظبط"
                    Tg.lastCode == -1 -> "❌ مفيش اتصال بالنت أو الرابط غلط"; else -> "❌ البوت رد بكود ${Tg.lastCode}" }
                AlertDialog.Builder(this).setMessage(msg).setPositiveButton("تمام", null).show() } }.start()
        }
        AlertDialog.Builder(this).setTitle("الإعدادات").setView(ScrollView(this).apply { addView(col) })
            .setPositiveButton("حفظ") { _, _ -> save(); render() }.setNegativeButton("إلغاء", null).show()
    }
}
