/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.Link
import com.williamsfyi.pixelear.protocol.NoiseMode

/** The three noise control choices on the home screen; noise cancellation then has its levels. */
private enum class Noise(val label: String) { OFF("Off"), TRANSPARENCY("Transparency"), ANC("Cancel noise") }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(s: EarState, open: (Page) -> Unit, requestPermission: () -> Unit) {
    val m = s.model
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { Hero(s, requestPermission) }
        if (s.connected && m != null) {
            if (m.noiseModes.isNotEmpty()) item { NoiseCard(s) }
            item {
                Group {
                    SettingRow(Icons.Rounded.GraphicEq, "Sound", buildString {
                        append(s.eq?.label ?: "Equaliser"); if (s.ultraBass == true) append(" · Ultra Bass"); if (s.spatial == true) append(" · Spatial audio")
                    }) { open(Page.SOUND) }
                    if (m.gestures.isNotEmpty()) SettingRow(Icons.Rounded.TouchApp, "Controls", "What pinches do") { open(Page.CONTROLS) }
                    if (m.ring) SettingRow(Icons.Rounded.Campaign, "Find my earbuds", "Play a sound from either earbud") { open(Page.FIND) }
                    if (m.fitTest) SettingRow(Icons.Rounded.Straighten, "Ear tip fit test", "Check you're wearing the right size") { open(Page.FIT) }
                    SettingRow(Icons.Rounded.Bluetooth, "Connection", listOfNotNull(
                        "Low lag on".takeIf { s.lowLatency == true }, "In-ear detection".takeIf { s.inEar == true }, "Dual connection".takeIf { s.dual == true },
                    ).joinToString(" · ").ifEmpty { "Low lag, in-ear detection, dual connection" }) { open(Page.CONNECTION) }
                    SettingRow(Icons.Rounded.Info, "About these earbuds", s.firmware?.let { "Firmware $it" }) { open(Page.ABOUT) }
                }
            }
            if (!m.fullySupported) item { Note("${m.name} isn't fully known to Pixel Ear yet, so some controls are hidden. Ear (3) and Ear (3a) have everything.") }
        } else if (s.link != Link.NO_PERMISSION) item {
            Group { SettingRow(Icons.Rounded.Info, "About Pixel Ear", "Version, credits, demo") { open(Page.ABOUT) } }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero(s: EarState, requestPermission: () -> Unit) {
    val context = LocalContext.current
    Surface(shape = RoundedCornerShape(36.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(s.model?.shortName ?: s.deviceName ?: "Pixel Ear", style = MaterialTheme.typography.headlineMedium)
            Text(status(s), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                BudsArt(Modifier.size(170.dp), body = MaterialTheme.colorScheme.surfaceContainerHighest, accent = MaterialTheme.colorScheme.primary,
                    outline = MaterialTheme.colorScheme.outline, left = s.left != null || !s.connected, right = s.right != null || !s.connected,
                    case = s.model?.caseBattery != false)
                if (s.link == Link.CONNECTING) LoadingIndicator(Modifier.size(64.dp))
            }
            Spacer(Modifier.height(16.dp))
            when (s.link) {
                Link.CONNECTED, Link.CONNECTING, Link.DISCONNECTED -> if (s.left != null || s.right != null || s.case != null || s.connected) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        BatteryRing("Left", s.left); BatteryRing("Right", s.right)
                        if (s.model?.caseBattery != false) BatteryRing("Case", s.case, stale = s.caseStale || !s.connected || s.case == null, staleLabel = if (s.case == null) "Open the case to see it" else "Last seen · open the case")
                    }
                }
                else -> Unit
            }
            val (text, action) = when (s.link) {
                Link.NO_PERMISSION -> "Pixel Ear needs permission to talk to your earbuds over Bluetooth." to ("Allow" to requestPermission)
                Link.BLUETOOTH_OFF -> "Bluetooth is off." to ("Bluetooth settings" to { openBluetoothSettings(context) })
                Link.NOT_PAIRED -> "Pair your Nothing earbuds in Bluetooth settings first: open the case and hold its button until the light flashes." to ("Bluetooth settings" to { openBluetoothSettings(context) })
                Link.DISCONNECTED -> (s.error ?: "Not connected. Take your earbuds out of the case.") to ("Try again" to { Ear.retry() })
                else -> null to null
            }
            if (text != null) {
                Spacer(Modifier.height(16.dp))
                Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                action?.let { (label, go) ->
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(onClick = go) {
                        Icon(if (s.link == Link.DISCONNECTED) Icons.Rounded.Refresh else Icons.Rounded.BluetoothDisabled, null, Modifier.size(18.dp))
                        Spacer(Modifier.size(8.dp)); Text(label)
                    }
                }
            }
        }
    }
}

private fun status(s: EarState) = when (s.link) {
    Link.CONNECTED -> "Connected"
    Link.CONNECTING -> "Connecting…"
    Link.DISCONNECTED -> if (s.left != null || s.right != null) "Not connected · last seen levels" else "Not connected"
    Link.BLUETOOTH_OFF -> "Bluetooth is off"
    Link.NOT_PAIRED -> "No earbuds paired"
    Link.NO_PERMISSION -> "Permission needed"
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun NoiseCard(s: EarState) {
    val m = s.model ?: return
    val current = when { s.noise == null -> null; s.noise == NoiseMode.OFF -> Noise.OFF; s.noise == NoiseMode.TRANSPARENCY -> Noise.TRANSPARENCY; else -> Noise.ANC }
    var lastAnc = s.noise?.takeIf { it.isAnc } ?: NoiseMode.ADAPTIVE
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Noise control", style = MaterialTheme.typography.titleMedium)
            Choice(Noise.entries, current, { it.label }, icon = { when (it) { Noise.OFF -> Icons.Rounded.NoiseControlOff; Noise.TRANSPARENCY -> Icons.Rounded.Hearing; Noise.ANC -> Icons.Rounded.NoiseAware } }) {
                Ear.setNoise(when (it) { Noise.OFF -> NoiseMode.OFF; Noise.TRANSPARENCY -> NoiseMode.TRANSPARENCY; Noise.ANC -> lastAnc })
            }
            AnimatedVisibility(current == Noise.ANC, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(NoiseMode.ADAPTIVE, NoiseMode.ANC_HIGH, NoiseMode.ANC_MID, NoiseMode.ANC_LOW).filter { it in m.noiseModes }.forEach { mode ->
                            FilterChip(selected = s.noise == mode, onClick = { lastAnc = mode; Ear.setNoise(mode) }, label = { Text(mode.label) })
                        }
                    }
                    Text(if (s.noise == NoiseMode.ADAPTIVE) "Adjusts to the noise around you." else "A fixed level of noise cancellation.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.personalAnc && s.personalAnc != null) SwitchRow(Icons.Rounded.Person, "Personalised ANC", "Tuned to the shape of your ears", s.personalAnc) { Ear.setPersonalAnc(it) }
                }
            }
        }
    }
}
