package com.axisnotify

import android.content.Context
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object Tg {
    fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    /** Send a message; on failure queue it and retry later. */
    fun send(c: Context, text: String) = Thread {
        val p = prefs(c)
        val queue = JSONArray(p.getString("queue", "[]"))
        queue.put(text)
        val left = JSONArray()
        for (i in 0 until queue.length()) {
            val m = queue.getString(i)
            if (!post(p.getString("token", "")!!, p.getString("chat", "")!!, m)) left.put(m)
        }
        p.edit().putString("queue", left.toString()).apply()
    }.start()

    private fun post(token: String, chat: String, text: String): Boolean = try {
        val con = URL("https://api.telegram.org/bot$token/sendMessage").openConnection() as HttpURLConnection
        con.requestMethod = "POST"; con.doOutput = true; con.connectTimeout = 15000; con.readTimeout = 15000
        val body = "chat_id=" + URLEncoder.encode(chat, "UTF-8") + "&text=" + URLEncoder.encode(text, "UTF-8")
        con.outputStream.use { it.write(body.toByteArray()) }
        val ok = con.responseCode == 200
        con.disconnect(); ok
    } catch (e: Exception) { false }
}
