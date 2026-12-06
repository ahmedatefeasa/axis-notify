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
    private fun key(c: Context) = prefs(c).getString("key", "")!!.trim()

    @Synchronized private fun flush(c: Context, add: JSONObject?) {
        val p = prefs(c)
        val q = JSONArray(p.getString("queue", "[]")); if (add != null) q.put(add)
        val left = JSONArray()
        for (i in 0 until q.length()) {
            val o = q.getJSONObject(i)
            if (!post(c, "/axis-notify", "text=" + enc(o.optString("text")) + "&title=" + enc(o.optString("title")) + "&ts=" + enc(o.optString("ts")))) left.put(o)
        }
        p.edit().putString("queue", left.toString()).putInt("pending", left.length()).apply()
    }

    fun send(c: Context, title: String, text: String) = Thread {
        flush(c, JSONObject().put("title", title).put("text", text).put("ts", System.currentTimeMillis().toString()))
    }.start()

    /** Heartbeat + retry anything queued. Returns true if the bot answered. */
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
        val ok = con.responseCode in 200..299
        con.disconnect(); ok
    } catch (e: Exception) { false }
}
