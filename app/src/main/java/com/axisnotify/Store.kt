package com.axisnotify

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Tx(val name: String, val phone: String, val amount: Double, val time: Long, val raw: String)

object Store {
    fun all(c: Context): List<Tx> {
        val a = JSONArray(Tg.prefs(c).getString("tx", "[]"))
        return (0 until a.length()).map { a.getJSONObject(it) }.map {
            Tx(it.optString("n"), it.optString("p"), it.optDouble("a"), it.optLong("t"), it.optString("r"))
        }
    }

    @Synchronized fun add(c: Context, t: Tx) {
        val a = JSONArray(Tg.prefs(c).getString("tx", "[]"))
        val n = JSONArray().put(JSONObject().put("n", t.name).put("p", t.phone).put("a", t.amount).put("t", t.time).put("r", t.raw))
        for (i in 0 until minOf(a.length(), 499)) n.put(a.get(i))
        Tg.prefs(c).edit().putString("tx", n.toString()).apply()
    }

    /** Parse texts like: "تم استلام 200 جنية من 01099149454 Nageh W Gu" */
    fun parse(text: String): Tx? {
        val t = text.replace(Regex("[٠-٩]")) { (it.value[0] - '٠').toString() }.replace('\n', ' ')
        val amount = Regex("(\\d+(?:[.,]\\d+)?)\\s*(?:جني[هة]|ج\\.?م|EGP)", RegexOption.IGNORE_CASE).find(t)
            ?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        val pm = Regex("01[0125]\\d{8}").find(t)
        val phone = pm?.value ?: ""
        val name = (if (pm != null) t.substring(pm.range.last + 1) else t.substringAfterLast(" من ", ""))
            .split(Regex("\\.\\s|رصيدك|Your balance", RegexOption.IGNORE_CASE))[0].trim().trimEnd('.', '…').trim()
        return Tx(name, phone, amount, System.currentTimeMillis(), text)
    }
}
