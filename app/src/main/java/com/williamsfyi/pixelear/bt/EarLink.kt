/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.bt

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import com.williamsfyi.pixelear.protocol.EarProtocol
import com.williamsfyi.pixelear.protocol.Frame
import com.williamsfyi.pixelear.protocol.FrameReader
import com.williamsfyi.pixelear.protocol.Request
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException

/**
 * The control channel to one pair of earbuds: an RFCOMM socket to their Nothing service. Requests go out one at a
 * time, each waiting (briefly) for its answer, as the earbuds expect; everything they send comes to [onFrame].
 */
class EarLink(private val device: BluetoothDevice, private val scope: CoroutineScope, private val onFrame: (Frame) -> Unit, private val onClosed: (IOException?) -> Unit) {
    private var socket: BluetoothSocket? = null
    private val outbox = Channel<Request>(Channel.UNLIMITED)
    private val answers = Channel<Int>(Channel.CONFLATED)
    private var seq = 0
    private var jobs = emptyList<Job>()

    @SuppressLint("MissingPermission")
    fun open() {
        val s = device.createRfcommSocketToServiceRecord(EarProtocol.SERVICE_UUID)
        s.connect()
        socket = s
        jobs = listOf(scope.launch(Dispatchers.IO) { readLoop(s) }, scope.launch(Dispatchers.IO) { writeLoop(s) })
    }

    fun send(r: Request) { outbox.trySend(r) }

    private suspend fun writeLoop(s: BluetoothSocket) {
        val out = s.outputStream
        try {
            for (r in outbox) {
                seq = if (seq >= 250) 1 else seq + 1
                out.write(Frame(r.command, r.payload, seq).encode())
                out.flush()
                val want = seq
                // Wait for the answer with this sequence number, or move on after a moment (sets aren't always answered).
                withTimeoutOrNull(ANSWER_WAIT_MS) { while (answers.receive() != want) Unit }
            }
        } catch (_: IOException) { }
    }

    private fun readLoop(s: BluetoothSocket) {
        val input = s.inputStream
        val reader = FrameReader()
        val buf = ByteArray(1024)
        var error: IOException? = null
        try {
            while (scope.isActive) {
                val n = input.read(buf)
                if (n < 0) break
                for (f in reader.feed(buf, n)) { answers.trySend(f.seq); onFrame(f) }
            }
        } catch (e: IOException) { error = e }
        close()
        onClosed(error)
    }

    fun close() {
        jobs.forEach { it.cancel() }
        outbox.close()
        runCatching { socket?.close() }
        socket = null
    }

    private companion object { const val ANSWER_WAIT_MS = 180L }
}
