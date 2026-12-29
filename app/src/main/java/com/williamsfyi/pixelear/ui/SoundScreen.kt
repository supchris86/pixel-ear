/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.CustomEq
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.EqPreset
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SoundScreen(s: EarState, onBack: () -> Unit) {
    val m = s.model
    DetailPage("Sound", onBack) {
        item {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Equaliser", style = MaterialTheme.typography.titleMedium)
                    val presets = (m?.eqPresets ?: emptyList()) + listOfNotNull(EqPreset.ADVANCED.takeIf { s.eq == EqPreset.ADVANCED })
                    presets.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { p -> FilterChip(selected = s.eq == p, enabled = s.connected && p != EqPreset.ADVANCED, onClick = { Ear.setEq(p) }, label = { Text(p.label) }) }
                        }
                    }
                    if (s.eq == EqPreset.ADVANCED) Text("An Advanced EQ profile from Nothing X is playing. Pick another profile here to replace it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (m?.customEq == true) item { CustomEqCard(s) }
        if (m?.customEq == true) item { MyEqCard(s, s.customEq ?: CustomEq()) }
        if (m?.ultraBass == true || m?.spatialAudio == true) item {
            Group {
                if (m.ultraBass) {
                    SwitchRow(Icons.Rounded.Speaker, "Ultra Bass", s.offline("Deeper, fuller bass"), s.ultraBass == true, s.connected) { Ear.setUltraBass(it) }
                    if (s.ultraBass == true) Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(4.dp)) {
                        Column(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp)) {
                            var level by remember(s.ultraBassLevel) { mutableStateOf(s.ultraBassLevel.toFloat()) }
                            Text("Level ${level.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                            Slider(level, { level = it }, valueRange = 1f..5f, steps = 3, onValueChangeFinished = { Ear.setUltraBass(true, level.roundToInt()) })
                        }
                    }
                }
                if (m.spatialAudio) SwitchRow(Icons.Rounded.SurroundSound, "Spatial audio", s.offline("Sound that seems to come from around you"), s.spatial == true, s.connected) { Ear.setSpatial(it) }
            }
        }
    }
}

@Composable
private fun CustomEqCard(s: EarState) {
    var eq by remember { mutableStateOf(s.customEq ?: CustomEq()) }
    LaunchedEffect(s.customEq) { s.customEq?.let { eq = it } }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Custom", style = MaterialTheme.typography.titleMedium)
                    Text(if (s.eq == EqPreset.CUSTOM) "Playing now" else "Moving a slider switches to Custom", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { eq = CustomEq(); Ear.setCustomEq(eq) }, enabled = s.connected) { Text("Reset") }
            }
            EqCurve(eq, Modifier.fillMaxWidth().height(120.dp))
            Band("Bass", eq.bass, s.connected) { eq = eq.copy(bass = it) }
            Band("Mid", eq.mid, s.connected) { eq = eq.copy(mid = it) }
            Band("Treble", eq.treble, s.connected) { eq = eq.copy(treble = it) }
            LaunchedEffect(eq) {
                if (eq != s.customEq && s.connected) { kotlinx.coroutines.delay(250); Ear.setCustomEq(eq) }
            }
        }
    }
}

@Composable
private fun Band(name: String, value: Float, enabled: Boolean, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(56.dp))
        Slider(value, { onChange((it * 2).roundToInt() / 2f) }, valueRange = -6f..6f, enabled = enabled, modifier = Modifier.weight(1f))
        Text("%+.1f dB".format(value), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(64.dp).padding(start = 8.dp))
    }
}

/** The shape of the custom EQ: low shelf at 140 Hz, a peak at 980 Hz and a high shelf at 3.4 kHz, drawn on a log scale. */
@Composable
private fun EqCurve(eq: CustomEq, modifier: Modifier) {
    val line = MaterialTheme.colorScheme.primary
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val fmin = 20.0; val fmax = 20000.0
        fun gain(f: Double): Float {
            val lf = ln(f)
            fun sig(c: Double, w: Double) = 1 / (1 + exp(-(lf - ln(c)) / w))
            val bass = eq.bass * (1 - sig(140.0, 0.35))
            val treble = eq.treble * sig(3400.0, 0.35)
            val mid = eq.mid * exp(-((lf - ln(980.0)) * (lf - ln(980.0))) / (2 * 0.55 * 0.55))
            return (bass + treble + mid).toFloat()
        }
        val mid = size.height / 2
        drawLine(grid, Offset(0f, mid), Offset(size.width, mid), 1.dp.toPx())
        val path = Path()
        val n = 80
        for (i in 0..n) {
            val f = fmin * Math.pow(fmax / fmin, i / n.toDouble())
            val y = mid - gain(f) / 7f * mid
            val x = size.width * i / n
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val fill = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
        drawPath(fill, Brush.verticalGradient(listOf(line.copy(alpha = 0.25f), line.copy(alpha = 0f))))
        drawPath(path, line, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}
