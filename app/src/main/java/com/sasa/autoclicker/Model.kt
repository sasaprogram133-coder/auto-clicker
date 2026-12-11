package com.sasa.autoclicker

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max

/** type 0 = tap, 1 = swipe (x,y -> x2,y2) */
class Act(val type: Int, var x: Float, var y: Float, var x2: Float = 0f, var y2: Float = 0f) {
    fun copy() = Act(type, x, y, x2, y2)
}

data class Script(
    val name: String,
    val acts: List<Act>,
    val intervalMs: Long,
    val swipeMs: Long,
    val stopMode: Int,
    val stopVal: Long
)

object Session {
    val acts = ArrayList<Act>()
    val actCount = MutableStateFlow(0)
    val running = MutableStateFlow(false)
    val cycles = MutableStateFlow(0)
    val overlayOn = MutableStateFlow(false)
    val serviceOn = MutableStateFlow(false)
}

object Store {
    private var sp: SharedPreferences? = null

    val highlights = listOf(
        0xFF2F80FF, 0xFF5B5BE6, 0xFFB45CE8, 0xFFF0476B,
        0xFFE5484D, 0xFFFF9F0A, 0xFFFFD60A, 0xFF30D158
    )
    val highlightNames = listOf("Blue", "Indigo", "Purple", "Pink", "Red", "Orange", "Yellow", "Green")

    var themeMode by mutableIntStateOf(0)      // 0 system, 1 light, 2 dark
    var highlight by mutableIntStateOf(1)
    var animSpeed by mutableIntStateOf(1)      // 0 slow, 1 normal, 2 fast
    var transition by mutableIntStateOf(0)     // 0 slide, 1 fade, 2 scale
    var intervalVal by mutableLongStateOf(100L)
    var intervalUnit by mutableIntStateOf(0)   // 0 ms, 1 s, 2 min
    var swipeVal by mutableLongStateOf(350L)
    var swipeUnit by mutableIntStateOf(0)
    var stopMode by mutableIntStateOf(0)       // 0 never, 1 cycles, 2 seconds
    var stopVal by mutableLongStateOf(100L)
    var antiDetect by mutableStateOf(true)
    var uiSize by mutableIntStateOf(100)
    val scripts = mutableStateListOf<Script>()

    fun ms(base: Int): Int = (base * when (animSpeed) { 0 -> 1.7f; 2 -> 0.6f; else -> 1f }).toInt()
    private fun mult(u: Int) = when (u) { 0 -> 1L; 1 -> 1000L; else -> 60000L }
    fun intervalMs(): Long = max(1L, intervalVal * mult(intervalUnit))
    fun swipeMs(): Long = (swipeVal * mult(swipeUnit)).coerceIn(1L, 60000L)
    fun accentArgb(): Int = highlights[highlight.coerceIn(0, highlights.lastIndex)].toInt()

    fun init(c: Context) {
        val p = c.getSharedPreferences("lumina", Context.MODE_PRIVATE)
        sp = p
        themeMode = p.getInt("theme", 0)
        highlight = p.getInt("hl", 1)
        animSpeed = p.getInt("anim", 1)
        transition = p.getInt("trans", 0)
        intervalVal = p.getLong("iv", 100L)
        intervalUnit = p.getInt("iu", 0)
        swipeVal = p.getLong("sv", 350L)
        swipeUnit = p.getInt("su", 0)
        stopMode = p.getInt("sm", 0)
        stopVal = p.getLong("svl", 100L)
        antiDetect = p.getBoolean("anti", true)
        uiSize = p.getInt("ui", 100)
        scripts.clear()
        try {
            val arr = JSONArray(p.getString("scripts", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val a = o.getJSONArray("a")
                val list = ArrayList<Act>()
                for (k in 0 until a.length()) {
                    val t = a.getJSONArray(k)
                    list.add(Act(t.getInt(0), t.getDouble(1).toFloat(), t.getDouble(2).toFloat(), t.getDouble(3).toFloat(), t.getDouble(4).toFloat()))
                }
                scripts.add(Script(o.getString("n"), list, o.getLong("i"), o.getLong("w"), o.getInt("m"), o.getLong("v")))
            }
        } catch (e: Exception) {
        }
    }

    fun persist() {
        val p = sp ?: return
        val arr = JSONArray()
        scripts.forEach { s ->
            val o = JSONObject()
            o.put("n", s.name); o.put("i", s.intervalMs); o.put("w", s.swipeMs)
            o.put("m", s.stopMode); o.put("v", s.stopVal)
            val a = JSONArray()
            s.acts.forEach { t ->
                a.put(JSONArray().put(t.type).put(t.x.toDouble()).put(t.y.toDouble()).put(t.x2.toDouble()).put(t.y2.toDouble()))
            }
            o.put("a", a)
            arr.put(o)
        }
        p.edit()
            .putInt("theme", themeMode).putInt("hl", highlight).putInt("anim", animSpeed).putInt("trans", transition)
            .putLong("iv", intervalVal).putInt("iu", intervalUnit).putLong("sv", swipeVal).putInt("su", swipeUnit)
            .putInt("sm", stopMode).putLong("svl", stopVal).putBoolean("anti", antiDetect).putInt("ui", uiSize)
            .putString("scripts", arr.toString())
            .apply()
    }
}
