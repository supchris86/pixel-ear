/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.williamsfyi.pixelear.BuildConfig
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.EarProtocol
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.Fit

// ----- Find my earbuds -----

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FindScreen(s: EarState, onBack: () -> Unit) {
    DetailPage("Find my earbuds", onBack) {
        item {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text("Take your earbuds out first: the sound is loud.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(start = 16.dp))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf("Left" to EarProtocol.PART_LEFT, "Right" to EarProtocol.PART_RIGHT).forEach { (name, part) ->
                    val ringing = part in s.ringing
                    val present = if (part == EarProtocol.PART_LEFT) s.left != null else s.right != null
                    Surface(shape = RoundedCornerShape(32.dp), color = if (ringing) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.weight(1f)) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                                if (ringing) LoadingIndicator(Modifier.size(96.dp)) else Icon(Icons.Rounded.Campaign, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Text(name, style = MaterialTheme.typography.titleLarge)
                            Text(if (!present) "Not in range" else if (ringing) "Playing a sound" else "Ready", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { Ear.ring(part, !ringing) }, enabled = s.connected && present,
                                colors = if (ringing) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()) {
                                Icon(if (ringing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.size(6.dp))
                                Text(if (ringing) "Stop" else "Play")
                            }
                        }
                    }
                }
            }
        }
        item { Note("Only earbuds that are out of the case and connected to this phone can play a sound.") }
    }
}

// ----- Ear tip fit test -----

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FitScreen(s: EarState, onBack: () -> Unit) {
    val t = s.fitTest
    DetailPage("Ear tip fit test", onBack) {
        item {
            Surface(shape = RoundedCornerShape(32.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    when {
                        t?.running == true -> {
                            LoadingIndicator(Modifier.size(120.dp))
                            Text("Listening…", style = MaterialTheme.typography.titleLarge)
                            Text("Keep still and quiet for about ${s.model?.fitTestSeconds ?: 10} seconds.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(onClick = { Ear.stopFitTest() }) { Text("Cancel") }
                        }
                        t?.left != null || t?.right != null -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(32.dp)) { FitResult("Left", t?.left); FitResult("Right", t?.right) }
                            val good = t?.left == Fit.GOOD && t.right == Fit.GOOD
                            Text(if (good) "Both ear tips fit well." else "Try a different ear tip size on the side that didn't seal, then test again.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilledTonalButton(onClick = { Ear.startFitTest() }, enabled = s.connected) { Text("Test again") }
                        }
                        else -> {
                            Icon(Icons.Rounded.Hearing, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("Put both earbuds in and press Start. A short sound plays while your earbuds check how well each ear tip seals.",
                                style = MaterialTheme.typography.bodyLarge)
                            Button(onClick = { Ear.startFitTest() }, enabled = s.connected && s.left != null && s.right != null) { Text("Start") }
                        }
                    }
                }
            }
        }
        item { Note("A good seal gives the best bass and noise cancellation. Your earbuds came with ear tips in three sizes.") }
    }
}

@Composable
private fun FitResult(name: String, fit: Fit?) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(if (fit == Fit.GOOD) Icons.Rounded.CheckCircle else Icons.Rounded.Error, null, Modifier.size(56.dp),
            tint = if (fit == Fit.GOOD) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Text(name, style = MaterialTheme.typography.titleMedium)
        Text(fit?.label ?: "–", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ----- Connection -----

@Composable
fun ConnectionScreen(s: EarState, onBack: () -> Unit) {
    val m = s.model
    LaunchedEffect(s.dual) { if (s.dual == true) Ear.refreshOthers() }
    DetailPage("Connection", onBack) {
        item {
            Group {
                if (m?.lowLatency != false) SwitchRow(Icons.Rounded.Speed, "Low lag mode", s.offline("Less delay for games and video; uses a little more battery"), s.lowLatency == true, s.connected) { Ear.setLowLatency(it) }
                if (m?.inEar != false) SwitchRow(Icons.Rounded.Hearing, "In-ear detection", s.offline("Pause when you take an earbud out, play when you put it back"), s.inEar == true, s.connected) { Ear.setInEar(it) }
                if (m?.dualConnection != false) SwitchRow(Icons.Rounded.Devices, "Dual connection", s.offline("Stay connected to two devices at once"), s.dual == true, s.connected) { Ear.setDual(it) }
            }
        }
        if (s.dual == true && s.otherDevices.isNotEmpty()) item {
            Group("Devices") {
                s.otherDevices.forEach { d ->
                    SettingRow(Icons.Rounded.PhoneAndroid, d.name.ifBlank { d.address }, if (d.connected) "Connected" else "Not connected", s.connected,
                        trailing = { Switch(d.connected, { Ear.connectOther(d, it) }, enabled = s.connected && d.address != s.address) })
                }
            }
        }
    }
}

// ----- About -----

@Composable
fun AboutScreen(s: EarState, onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
    DetailPage("About", onBack) {
        if (s.model != null || s.deviceName != null) item {
            Group("These earbuds") {
                SettingRow(Icons.Rounded.Info, "Model", listOfNotNull(s.model?.name ?: s.deviceName, s.modelId?.takeIf { it.isNotEmpty() }).joinToString(" · "))
                SettingRow(Icons.Rounded.Memory, "Firmware", s.firmware ?: "–")
                SettingRow(Icons.Rounded.Tag, "Serial number", s.serial ?: "–")
                SettingRow(Icons.Rounded.SystemUpdate, "Firmware updates",
                    "Pixel Ear shows the firmware version but doesn't install updates yet. Updates come through Nothing X; a failed update can leave earbuds unusable, so that stays with Nothing's app for now.") {
                    open("https://play.google.com/store/apps/details?id=com.nothing.smartcenter")
                }
            }
        }
        item {
            Group("Pixel Ear") {
                SettingRow(Icons.Rounded.Info, "Version", BuildConfig.VERSION_NAME)
                SettingRow(Icons.AutoMirrored.Rounded.OpenInNew, "Source code", "github.com/supchris86/pixel-ear (GPL-3.0)") { open("https://github.com/supchris86/pixel-ear") }
                SettingRow(Icons.Rounded.Science, "Demo", if (Ear.isDemo) "Showing made-up earbuds. Tap to stop." else "Look around without earbuds") { Ear.demo(!Ear.isDemo); if (!Ear.isDemo) Ear.retry() }
            }
        }
        item {
            Note("Pixel Ear is an independent app. It isn't made by or affiliated with Nothing Technology or Google. The earbuds' protocol was worked out by the community: radiance-project (ear-web), DaanHessen (earctl) and maniacx (BudsLink).")
        }
    }
}
