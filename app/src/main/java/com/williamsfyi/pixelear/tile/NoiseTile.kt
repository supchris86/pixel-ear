/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.tile

import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.R
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.NoiseMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Noise control in Quick Settings: tap to step Off → Transparency → Noise cancelling. The subtitle shows the mode
 * and the battery.
 */
class NoiseTile : TileService() {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var watch: Job? = null
    private var lastAnc = NoiseMode.ADAPTIVE

    override fun onStartListening() {
        Ear.init(this); Ear.hold()
        watch = scope.launch { Ear.state.collect(::draw) }
    }

    override fun onStopListening() { watch?.cancel(); Ear.release(10_000) }

    override fun onClick() {
        val s = Ear.state.value
        if (!s.connected) { Ear.retry(); return }
        s.noise?.takeIf { it.isAnc }?.let { lastAnc = it }
        val modes = s.model?.noiseModes ?: return
        val next = when {
            s.noise == NoiseMode.OFF && NoiseMode.TRANSPARENCY in modes -> NoiseMode.TRANSPARENCY
            s.noise == NoiseMode.TRANSPARENCY || (s.noise == NoiseMode.OFF) -> lastAnc
            else -> NoiseMode.OFF
        }
        Ear.setNoise(next)
    }

    private fun draw(s: EarState) {
        val tile = qsTile ?: return
        tile.label = s.model?.shortName ?: "Noise control"
        val battery = s.budsLevel?.let { "$it%" }
        tile.subtitle = when {
            !s.connected -> "Not connected"
            s.noise == null -> battery ?: "Connected"
            else -> listOfNotNull(name(s.noise), battery).joinToString(" · ")
        }
        tile.state = when { !s.connected -> Tile.STATE_UNAVAILABLE; s.noise == NoiseMode.OFF -> Tile.STATE_INACTIVE; else -> Tile.STATE_ACTIVE }
        tile.icon = Icon.createWithResource(this, when (s.noise) {
            NoiseMode.OFF -> R.drawable.ic_noise_off; NoiseMode.TRANSPARENCY -> R.drawable.ic_transparency; else -> R.drawable.ic_noise_on
        })
        tile.updateTile()
    }

    private fun name(m: NoiseMode) = when (m) { NoiseMode.OFF -> "Off"; NoiseMode.TRANSPARENCY -> "Transparency"; NoiseMode.ADAPTIVE -> "Adaptive ANC"; else -> "ANC ${m.label}" }

    companion object {
        fun refresh(c: Context) { runCatching { requestListeningState(c, ComponentName(c, NoiseTile::class.java)) } }
    }
}
