/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.EarProtocol
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.GestureAction
import com.williamsfyi.pixelear.protocol.GestureSlot
import com.williamsfyi.pixelear.protocol.NoiseCycle

private enum class Side(val label: String, val part: Int) { LEFT("Left", EarProtocol.PART_LEFT), RIGHT("Right", EarProtocol.PART_RIGHT), CASE("Case", EarProtocol.PART_CASE) }

/** The action a slot does now (from the earbuds), matched against the slot's own list so shared bytes read right. */
fun EarState.actionOf(slot: GestureSlot): GestureAction? {
    val b = gestures[slot.key] ?: return null
    return slot.actions.firstOrNull { it.byte == b } ?: GestureAction.NOISE.firstOrNull { it.byte == b } ?: GestureAction.entries.firstOrNull { it.byte == b }
}

fun GestureAction.describe(): String = if (isNoiseControl) "Noise control: " + cycle.joinToString(", ") { it.label.lowercase().replaceFirstChar(Char::uppercase) } else label

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ControlsScreen(s: EarState, onBack: () -> Unit) {
    val m = s.model ?: return
    val sides = Side.entries.filter { side -> m.gestures.any { it.part == side.part } }
    var side by rememberSaveable { mutableStateOf(Side.LEFT) }
    var editing by remember { mutableStateOf<GestureSlot?>(null) }
    DetailPage("Controls", onBack) {
        item {
            Choice(sides, side, { it.label }) { side = it }
        }
        item {
            Group {
                m.gestures.filter { it.part == side.part }.forEach { slot ->
                    SettingRow(Icons.Rounded.TouchApp, slot.type.label.let { if (side == Side.CASE) it.replace("Pinch and hold", "Hold the case button") else it },
                        s.actionOf(slot)?.describe() ?: "Not set", enabled = s.connected) { editing = slot }
                }
            }
        }
        item {
            Note(when (side) {
                Side.CASE -> "The button on the case. Talk (Super Mic) turns the case into a microphone for calls."
                else -> "A single pinch plays and pauses, and answers or ends calls. Pinch the flat part of the stem."
            })
        }
    }
    editing?.let { slot ->
        ModalBottomSheet(onDismissRequest = { editing = null }) {
            GestureSheet(s, slot) { editing = null }
        }
    }
}

@Composable
private fun GestureSheet(s: EarState, slot: GestureSlot, done: () -> Unit) {
    val current = s.actionOf(slot)
    // Noise control is one choice in the list; which modes it cycles through is picked below it.
    val noiseInSlot = slot.actions.firstOrNull { it.isNoiseControl }
    val choices = slot.actions.filter { !it.isNoiseControl || it == noiseInSlot }
    var cycle by remember { mutableStateOf(current?.cycle?.takeIf { it.isNotEmpty() } ?: noiseInSlot?.cycle ?: emptySet()) }
    Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(slot.type.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 8.dp))
        choices.forEach { a ->
            val selected = if (a.isNoiseControl) current?.isNoiseControl == true else current == a
            Row(Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton) {
                val pick = if (a.isNoiseControl) GestureAction.noiseFor(cycle) ?: a else a
                Ear.setGesture(slot, pick); if (!a.isNoiseControl) done()
            }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected, onClick = null)
                Text(if (a.isNoiseControl) "Noise control" else a.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
            }
        }
        if (noiseInSlot != null && current?.isNoiseControl == true) {
            Text("Cycle through (pick two or three)", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NoiseCycle.entries.forEach { c ->
                    FilterChip(selected = c in cycle, onClick = {
                        val next = if (c in cycle) cycle - c else cycle + c
                        if (next.size >= 2) { cycle = next; GestureAction.noiseFor(next)?.let { Ear.setGesture(slot, it) } }
                    }, label = { Text(c.label) })
                }
            }
        }
    }
}
