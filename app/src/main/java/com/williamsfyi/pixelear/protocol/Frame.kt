/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 *
 * The protocol was worked out by the community; credits: radiance-project/ear-web, DaanHessen/earctl and
 * maniacx/BudsLink (GPL-3.0), whose command table and model data this follows.
 */
package com.williamsfyi.pixelear.protocol

import java.io.ByteArrayOutputStream

/**
 * One message on the earbuds' control channel (an RFCOMM socket, [EarProtocol.SERVICE_UUID]).
 *
 * On the wire: `55` · control `60 01` · command (u16, little-endian) · payload length (u16) · sequence · payload ·
 * CRC-16 (u16, little-endian, over everything before it). Requests have the high nibble C (get) or F (set);
 * answers come back as 4xxx, and changes the earbuds report on their own (a button press, the case opening) as
 * Exxx or 7xxx.
 */
data class Frame(val command: Int, val payload: ByteArray = ByteArray(0), val seq: Int = 0) {
    fun encode(): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x55); out.write(0x60); out.write(0x01)
        out.write(command and 0xFF); out.write(command shr 8 and 0xFF)
        out.write(payload.size and 0xFF); out.write(payload.size shr 8 and 0xFF)
        out.write(seq and 0xFF)
        out.write(payload)
        val body = out.toByteArray()
        val crc = crc16(body)
        return body + byteArrayOf((crc and 0xFF).toByte(), (crc shr 8 and 0xFF).toByte())
    }

    /** Payload byte [i] as 0..255, or -1 when the payload is shorter. */
    fun u(i: Int): Int = if (i < payload.size) payload[i].toInt() and 0xFF else -1

    override fun equals(other: Any?) = other is Frame && command == other.command && seq == other.seq && payload.contentEquals(other.payload)
    override fun hashCode() = 31 * (31 * command + seq) + payload.contentHashCode()
    override fun toString() = "Frame(%04X seq=%d [%s])".format(command, seq, payload.joinToString(" ") { "%02X".format(it) })

    companion object {
        /** CRC-16/MODBUS: reflected 0x8005 (0xA001), starting at 0xFFFF. */
        fun crc16(data: ByteArray, length: Int = data.size): Int {
            var crc = 0xFFFF
            for (i in 0 until length) {
                crc = crc xor (data[i].toInt() and 0xFF)
                repeat(8) { crc = if (crc and 1 != 0) (crc ushr 1) xor 0xA001 else crc ushr 1 }
            }
            return crc and 0xFFFF
        }
    }
}

/**
 * Turns the byte stream from the socket back into [Frame]s. One read can hold half a message or several, so bytes
 * are kept until a whole message is there. Garbage before a `55` is skipped; a message whose CRC doesn't match is
 * dropped.
 */
class FrameReader {
    private var buf = ByteArray(0)

    fun feed(bytes: ByteArray, count: Int = bytes.size): List<Frame> {
        buf += bytes.copyOf(count)
        val out = mutableListOf<Frame>()
        while (true) {
            val start = buf.indexOfFirst { it == 0x55.toByte() }
            if (start < 0) { buf = ByteArray(0); break }
            if (start > 0) buf = buf.copyOfRange(start, buf.size)
            if (buf.size < HEADER) break
            val control = u(1) or (u(2) shl 8)
            val hasCrc = control and 0x20 != 0
            val length = u(5) or (u(6) shl 8)
            if (length > MAX_PAYLOAD) { buf = buf.copyOfRange(1, buf.size); continue }
            val total = HEADER + length + if (hasCrc) 2 else 0
            if (buf.size < total) break
            val raw = buf.copyOfRange(0, total)
            buf = buf.copyOfRange(total, buf.size)
            if (hasCrc) {
                val want = (raw[total - 2].toInt() and 0xFF) or ((raw[total - 1].toInt() and 0xFF) shl 8)
                if (Frame.crc16(raw, total - 2) != want) continue
            }
            out += Frame(u(raw, 3) or (u(raw, 4) shl 8), raw.copyOfRange(HEADER, HEADER + length), u(raw, 7))
        }
        if (buf.size > 4096) buf = ByteArray(0)
        return out
    }

    private fun u(i: Int) = buf[i].toInt() and 0xFF
    private fun u(a: ByteArray, i: Int) = a[i].toInt() and 0xFF

    private companion object {
        const val HEADER = 8
        const val MAX_PAYLOAD = 2048
    }
}
