/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.MyEq
import com.williamsfyi.pixelear.SavedEq
import com.williamsfyi.pixelear.protocol.CustomEq
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.EqPreset

/** Sound → My EQ: saved custom EQs, saving the current one, sharing by QR code or link, and scanning a shared one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MyEqCard(s: EarState, current: CustomEq) {
    val list by MyEq.list.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val playing = if (s.eq == EqPreset.CUSTOM) MyEq.playing(s.customEq) else null
    var saving by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<SavedEq?>(null) }
    var sharing by remember { mutableStateOf<SavedEq?>(null) }
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("My EQ", style = MaterialTheme.typography.titleMedium)
            Text(if (list.isEmpty()) "Save your custom EQ to come back to it, or scan one someone shared with you." else "Your saved custom EQs. Share one with a QR code or a link.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (list.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { e -> FilterChip(selected = playing?.id == e.id, enabled = s.connected, onClick = { Ear.setCustomEq(e.eq) }, label = { Text(e.name) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledTonalButton(onClick = { saving = true }, enabled = s.connected) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Save current")
                }
                TextButton(onClick = { scan(context) }) {
                    Icon(Icons.Rounded.QrCodeScanner, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Scan a code")
                }
            }
            playing?.let { e ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${e.name} · Bass ${db(e.eq.bass)}, Mid ${db(e.eq.mid)}, Treble ${db(e.eq.treble)}", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    IconButton(onClick = { sharing = e }) { Icon(Icons.Rounded.Share, "Share") }
                    IconButton(onClick = { renaming = e }) { Icon(Icons.Rounded.Edit, "Rename") }
                    IconButton(onClick = { MyEq.delete(e.id) }) { Icon(Icons.Rounded.Delete, "Delete") }
                }
            }
        }
    }
    if (saving) NameDialog("Save this EQ", "") { name ->
        if (name == null) { saving = false; null } else runCatching { MyEq.save(name, current) }.fold({ saving = false; null }, { it.message })
    }
    renaming?.let { e ->
        NameDialog("Rename", e.name) { name ->
            if (name == null) { renaming = null; null } else runCatching { MyEq.rename(e.id, name) }.fold({ renaming = null; null }, { it.message })
        }
    }
    sharing?.let { e -> ShareDialog(e) { sharing = null } }
}

private fun db(v: Float) = (if (v > 0) "+" else "") + (if (v == v.toInt().toFloat()) v.toInt().toString() else v.toString())

/** Google's code scanner: no camera permission needed, and it downloads its part on first use. */
private fun scan(context: Context) {
    val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    GmsBarcodeScanning.getClient(context, options).startScan()
        .addOnSuccessListener { code ->
            val shared = MyEq.parse(code.rawValue)
            if (shared != null) MyEq.pending.value = shared
            else Toast.makeText(context, "That isn't a Pixel Ear EQ code.", Toast.LENGTH_SHORT).show()
        }
        .addOnFailureListener { Toast.makeText(context, "The code scanner isn't available on this phone right now.", Toast.LENGTH_SHORT).show() }
}

/** Asks for a name. [onDone] gets the name (or null for Cancel) and returns an error to show, or null to close. */
@Composable
private fun NameDialog(title: String, initial: String, onDone: (String?) -> String?) {
    var name by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { onDone(null) },
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(MyEq.NAME_MAX); error = null }, singleLine = true, label = { Text("Name") },
                placeholder = { Text("Night drive") }, isError = error != null, supportingText = error?.let { { Text(it) } })
        },
        confirmButton = { TextButton(onClick = { error = onDone(name) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = { onDone(null) }) { Text("Cancel") } },
    )
}

@Composable
private fun ShareDialog(e: SavedEq, onClose: () -> Unit) {
    val context = LocalContext.current
    val link = MyEq.link(e)
    val qr = remember(link) { qrBitmap(link, 640) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Share ${e.name}") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Scan this in Pixel Ear on another phone, or with Pixel Ear for Windows' link. Or send the link.",
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Box(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(10.dp)) {
                    Image(qr.asImageBitmap(), "QR code for ${e.name}", Modifier.size(220.dp))
                }
                Text(link, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, "${e.name}: my EQ for Nothing earbuds in Pixel Ear\n$link"), "Share ${e.name}"))
            }) { Text("Share link") }
        },
        dismissButton = {
            TextButton(onClick = {
                (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Pixel Ear EQ", link))
                onClose()
            }) { Text("Copy") }
        },
    )
}

private fun qrBitmap(text: String, size: Int): Bitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, mapOf(EncodeHintType.MARGIN to 1))
    val px = IntArray(size * size) { i -> if (m[i % size, i / size]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, size, size, Bitmap.Config.ARGB_8888)
}

/** Shown over any screen when a shared EQ was opened: add it to My EQ (and play it if the earbuds are connected). */
@Composable
fun SharedEqPrompt(s: EarState, onAdded: () -> Unit) {
    val shared by MyEq.pending.collectAsStateWithLifecycle()
    val e = shared ?: return
    AlertDialog(
        onDismissRequest = { MyEq.pending.value = null },
        title = { Text("Add ${e.name}?") },
        text = { Text("A custom EQ someone shared: Bass ${db(e.eq.bass)} dB, Mid ${db(e.eq.mid)} dB, Treble ${db(e.eq.treble)} dB. It goes in Sound → My EQ" +
            (if (s.connected && s.model?.customEq == true) " and starts playing." else ".")) },
        confirmButton = {
            TextButton(onClick = {
                val added = MyEq.import(e)
                if (s.connected && s.model?.customEq == true) Ear.setCustomEq(added.eq)
                MyEq.pending.value = null
                onAdded()
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = { MyEq.pending.value = null }) { Text("Cancel") } },
    )
}
