/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import android.content.Context
import com.williamsfyi.pixelear.protocol.Battery
import com.williamsfyi.pixelear.protocol.EarModel
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.NoiseMode

/** The last battery levels and mode, so the widget and tile have something to show while disconnected. */
object Saved {
    private const val PREFS = "saved"

    fun save(c: Context, s: EarState) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            putString("name", s.deviceName); putString("address", s.address); putString("model", s.modelId)
            putInt("left", s.left?.level ?: -1); putBoolean("leftCharging", s.left?.charging == true)
            putInt("right", s.right?.level ?: -1); putBoolean("rightCharging", s.right?.charging == true)
            putInt("case", s.case?.level ?: -1); putBoolean("caseCharging", s.case?.charging == true)
            putInt("noise", s.noise?.byte ?: -1)
            putLong("at", System.currentTimeMillis())
        }.apply()
    }

    fun load(c: Context): EarState? {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val address = p.getString("address", null) ?: return null
        fun b(k: String) = p.getInt(k, -1).takeIf { it >= 0 }?.let { Battery(it, p.getBoolean(k + "Charging", false)) }
        val name = p.getString("name", null)
        return EarState(deviceName = name, address = address, model = EarModel.find(p.getString("model", null), name),
            left = b("left"), right = b("right"), case = b("case"), caseStale = true, noise = NoiseMode.of(p.getInt("noise", -1)))
    }

    fun savedAt(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("at", 0)
}
