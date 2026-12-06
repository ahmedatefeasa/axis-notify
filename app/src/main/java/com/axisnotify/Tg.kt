package com.axisnotify

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Relays notifications to the Cloudflare bot (/axis-notify), queueing them when offline. */
object Tg {
    const val DEF_URL = "https://telegram-reply-bot.ahmadatefeasa2006.workers.dev"
    fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    private fun base(c: Context) = prefs(c).getString("url", DEF_URL)!!.trim().trimEnd('/')
    fun key(c: Context) = Sec.dec(prefs(c).getString("key_enc", "")!!).trim()
    fun setKey(c: Context, v: String) = prefs(c).edit().putString("key_enc", Sec.enc(v.trim())).remove("key").apply()
    private const val MAX_QUEUE = 500

    @Synchronized private fun flush(c: Context, add: JSONObject?) {
        val p = prefs(c)
        val q = JSONArray(p.getString("queue", "[]")); if (add != null) q.put(add)
        val left = JSONArray()
        for (i in maxOf(0, q.length() - MAX_QUEUE) until q.length()) {  // cap: keep newest 500
            val o = q.getJSONObject(i)
            if (!post(c, "/axis-notify", "text=" + enc(o.optString("text")) + "&title=" + enc(o.optString("title")) + "&ts=" + enc(o.optString("ts")))) left.put(o)
        }
        p.edit().putString("queue", left.toString()).putInt("pending", left.length()).apply()
    }

    /** Persistent de-dup (survives restarts): same text within 3 days is sent once. */
    @Synchronized fun firstTime(c: Context, text: String): Boolean {
        val p = prefs(c); val now = System.currentTimeMillis(); val h = text.trim().hashCode().toString()
        val seen = org.json.JSONObject(p.getString("seen", "{}"))
        if (seen.has(h)) return false
        val keep = org.json.JSONObject()
        seen.keys().asSequence().filter { now - seen.getLong(it) < 3 * 86400000L }.toList().takeLast(400).forEach { keep.put(it, seen.getLong(it)) }
        keep.put(h, now); p.edit().putString("seen", keep.toString()).commit()
        return true
    }

    fun send(c: Context, title: String, text: String) = Thread {
        flush(c, JSONObject().put("title", title).put("text", text).put("ts", System.currentTimeMillis().toString()))
    }.start()

    /** Heartbeat + retry anything queued. Returns true if the bot answered. */
    var lastCode = 0
    fun ping(c: Context): Boolean {
        val ok = post(c, "/axis-heartbeat", "")
        prefs(c).edit().putBoolean("online", ok).apply()
        if (ok) flush(c, null)
        return ok
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun post(c: Context, path: String, body: String): Boolean = try {
        val con = URL(base(c) + path).openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 20000
        con.setRequestProperty("X-Ingest-Token", key(c))
        con.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        con.outputStream.use { it.write(body.toByteArray()) }
        lastCode = con.responseCode
        val ok = lastCode in 200..299
        con.disconnect(); ok
    } catch (e: Exception) { lastCode = -1; false }
}
