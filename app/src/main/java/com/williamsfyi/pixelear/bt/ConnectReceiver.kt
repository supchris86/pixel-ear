/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.williamsfyi.pixelear.Ear
import com.williamsfyi.pixelear.protocol.EarProtocol

/**
 * When Nothing earbuds connect, read their battery for a moment so the widget and tile are up to date, then let go
 * (another app, or the earbuds' own pairing, may want the control channel).
 */
class ConnectReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        val device = intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java) ?: return
        val name = runCatching { device.name }.getOrNull().orEmpty()
        val ours = runCatching { device.uuids?.any { it.uuid == EarProtocol.SERVICE_UUID } == true }.getOrDefault(false)
        if (!ours && !name.startsWith("Nothing ") && !name.startsWith("CMF ")) return
        val pending = goAsync()
        Ear.init(context)
        // Give the earbuds a few seconds to finish connecting audio first.
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ Ear.hold(); Ear.release(20_000); pending.finish() }, 4_000)
    }
}
