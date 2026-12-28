/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.williamsfyi.pixelear.protocol.Battery

/** A rounded group of rows, Pixel-settings style: the first and last rows get the big corners. */
@Composable
fun Group(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        title?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp, top = 8.dp)) }
        Column(Modifier.clip(RoundedCornerShape(28.dp)), verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

/** One row in a [Group]. */
@Composable
fun SettingRow(icon: ImageVector?, title: String, subtitle: String? = null, enabled: Boolean = true, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(4.dp), modifier = Modifier.fillMaxWidth()
        .let { if (onClick != null && enabled) it.clickable(onClick = onClick) else it }) {
        androidx.compose.foundation.layout.Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            icon?.let {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(it, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp)) }
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f))
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 1f else 0.38f)) }
            }
            trailing?.invoke() ?: if (onClick != null) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) else Unit
        }
    }
}

@Composable
fun SwitchRow(icon: ImageVector?, title: String, subtitle: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) =
    SettingRow(icon, title, subtitle, enabled, trailing = { Switch(checked, onChange, enabled = enabled) }) { onChange(!checked) }

/** A wavy ring (Material 3 Expressive) with the level inside and a bolt when charging. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BatteryRing(label: String, battery: Battery?, modifier: Modifier = Modifier, stale: Boolean = false, staleLabel: String = "last seen") {
    val desc = battery?.let { "$label ${it.level}%" + (if (it.charging && !stale) ", charging" else "") + (if (stale) ", $staleLabel" else "") } ?: "$label not connected"
    Column(modifier.semantics { contentDescription = desc }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
            val low = (battery?.level ?: 100) <= 15
            CircularWavyProgressIndicator(
                progress = { (battery?.level ?: 0) / 100f }, modifier = Modifier.size(84.dp),
                color = (if (low) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary).copy(alpha = if (stale) 0.45f else 1f),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            )
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                if (battery?.charging == true && !stale) Icon(Icons.Rounded.Bolt, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                Text(battery?.let { "${it.level}" } ?: "–", style = MaterialTheme.typography.titleLarge)
                if (battery != null) Text("%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.size(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (stale && staleLabel.isNotEmpty()) Text(staleLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Connected toggle buttons (Material 3 Expressive): one choice out of a few. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> Choice(options: List<T>, selected: T?, label: (T) -> String, icon: ((T) -> ImageVector)? = null, enabled: Boolean = true, onSelect: (T) -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        options.forEachIndexed { i, o ->
            ToggleButton(
                checked = o == selected, onCheckedChange = { onSelect(o) }, enabled = enabled,
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 6.dp)) {
                    icon?.let { Icon(it(o), null, Modifier.size(22.dp)) }
                    Text(label(o), style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
                }
            }
        }
    }
}
