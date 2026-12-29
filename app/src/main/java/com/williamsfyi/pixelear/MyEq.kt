/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import android.content.Context
import android.net.Uri
import com.williamsfyi.pixelear.protocol.CustomEq
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

/** A named custom EQ. */
data class SavedEq(val id: String, val name: String, val eq: CustomEq)

/**
 * My EQ: saved custom EQs, and sharing them as a link that also works as a QR code:
 *
 *   pixelear://eq?n=Night%20drive&b=4&m=-1&t=2.5
 *
 * n is the name (up to 32 characters); b, m and t are bass, mid and treble in dB, -6 to 6 in half-dB steps. Pixel Ear
 * for Windows reads and writes the same links (windows/web/core/eq-share.js).
 */
object MyEq {
    const val NAME_MAX = 32
    private const val MAX = 256
    private const val PREFS = "my_eq"

    private val _list = MutableStateFlow<List<SavedEq>>(emptyList())
    val list: StateFlow<List<SavedEq>> = _list.asStateFlow()

    /** A shared EQ that was opened (a scanned code or a tapped link), waiting for the person to add it. */
    val pending = MutableStateFlow<SavedEq?>(null)

    private var prefs: android.content.SharedPreferences? = null

    fun init(c: Context) {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _list.value = try { decode(p.getString("list", null)) } catch (e: Exception) { emptyList() }
    }

    // ---- links ----

    fun link(e: SavedEq): String {
        fun v(x: Float): String { val h = half(x); return if (h == h.toInt().toFloat()) h.toInt().toString() else h.toString() }
        return "pixelear://eq?n=" + Uri.encode(e.name.take(NAME_MAX)) + "&b=" + v(e.eq.bass) + "&m=" + v(e.eq.mid) + "&t=" + v(e.eq.treble)
    }

    /** The first Pixel Ear EQ link in some text, or null. */
    fun parse(text: String?): SavedEq? {
        val m = Regex("""pixelear://eq\?([^\s"'<>]+)""", RegexOption.IGNORE_CASE).find(text ?: return null) ?: return null
        val q = m.groupValues[1].split('&').mapNotNull { part ->
            val i = part.indexOf('=')
            if (i <= 0) null else part.substring(0, i) to (Uri.decode(part.substring(i + 1)) ?: "")
        }.toMap()
        fun band(k: String): Float? {
            val raw = q[k] ?: return null
            if (!Regex("""-?\d+(\.\d+)?""").matches(raw)) return null
            return half(raw.toFloat()).takeIf { it in -6f..6f }
        }
        val eq = CustomEq(band("b") ?: return null, band("m") ?: return null, band("t") ?: return null)
        val name = (q["n"] ?: "").trim().take(NAME_MAX).ifEmpty { "Shared EQ" }
        return SavedEq("", name, eq)
    }

    fun parse(uri: Uri?): SavedEq? = uri?.takeIf { it.scheme == "pixelear" && it.host == "eq" }?.let { parse(it.toString()) }

    private fun half(x: Float) = (x * 2).roundToInt() / 2f

    // ---- library ----

    /** Saves under a new name, or replaces the one with this id. Throws with a message for the screen. */
    fun save(name: String, eq: CustomEq, id: String? = null): SavedEq {
        val clean = name.trim().take(NAME_MAX)
        require(clean.isNotEmpty()) { "Enter a name." }
        require(_list.value.none { it.id != id && it.name.equals(clean, ignoreCase = true) }) { "You already have an EQ with this name." }
        require(id != null || _list.value.size < MAX) { "You have the most saved EQs there can be. Delete one first." }
        val e = SavedEq(id ?: UUID.randomUUID().toString().take(12), clean, CustomEq(half(eq.bass), half(eq.mid), half(eq.treble)))
        _list.value = if (id != null && _list.value.any { it.id == id }) _list.value.map { if (it.id == id) e else it } else _list.value + e
        persist()
        return e
    }

    fun rename(id: String, name: String) { _list.value.find { it.id == id }?.let { save(name, it.eq, id) } }

    fun delete(id: String) { _list.value = _list.value.filter { it.id != id }; persist() }

    /** Adds a shared EQ; a name already used gets a number. */
    fun import(e: SavedEq): SavedEq {
        var name = e.name
        var n = 2
        while (_list.value.any { it.name.equals(name, ignoreCase = true) }) name = "${e.name.take(NAME_MAX - 4)} (${n++})"
        return save(name, e.eq)
    }

    /** The saved EQ that's playing: Custom with the same bands. */
    fun playing(current: CustomEq?): SavedEq? =
        current?.let { c -> _list.value.find { half(it.eq.bass) == half(c.bass) && half(it.eq.mid) == half(c.mid) && half(it.eq.treble) == half(c.treble) } }

    private fun persist() { prefs?.edit()?.putString("list", encode(_list.value))?.apply() }

    internal fun encode(list: List<SavedEq>): String = JSONObject().put("version", 1).put("presets", JSONArray().apply {
        list.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("gains",
            JSONObject().put("bass", it.eq.bass.toDouble()).put("mid", it.eq.mid.toDouble()).put("treble", it.eq.treble.toDouble()))) }
    }).toString()

    internal fun decode(json: String?): List<SavedEq> {
        if (json.isNullOrEmpty()) return emptyList()
        val a = JSONObject(json).optJSONArray("presets") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val g = o.optJSONObject("gains") ?: return@mapNotNull null
            SavedEq(o.optString("id").ifEmpty { return@mapNotNull null }, o.optString("name").ifEmpty { return@mapNotNull null },
                CustomEq(g.optDouble("bass").toFloat(), g.optDouble("mid").toFloat(), g.optDouble("treble").toFloat()))
        }
    }
}
