/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.protocol

import com.williamsfyi.pixelear.protocol.EarProtocol as P

/** A request without its sequence number (the link numbers them as it sends). */
data class Request(val command: Int, val payload: ByteArray = ByteArray(0)) {
    override fun equals(other: Any?) = other is Request && command == other.command && payload.contentEquals(other.payload)
    override fun hashCode() = 31 * command + payload.contentHashCode()
}

private fun req(command: Int, vararg bytes: Int) = Request(command, ByteArray(bytes.size) { bytes[it].toByte() })
private fun bool(b: Boolean) = if (b) 1 else 0

/** Every request Pixel Ear sends. */
object EarRequests {
    /** Said once after connecting: who are you? */
    val hello = listOf(req(P.PROTOCOL_GET), req(P.PROTOCOL_SET), req(P.MODEL_GET))

    /** Read everything the model has, after it's known. */
    fun readAll(m: EarModel): List<Request> = buildList {
        add(req(P.BATTERY_GET))
        add(req(P.FIRMWARE_GET)); add(req(P.SERIAL_GET))
        add(time(System.currentTimeMillis() / 1000))
        add(req(P.ANC_GET))
        if (m.personalAnc) add(req(P.PERSONAL_ANC_GET))
        add(req(P.EQ_GET)); add(req(P.LISTENING_MODE_GET))
        if (m.customEq) add(req(P.CUSTOM_EQ_GET))
        if (m.ultraBass) add(req(P.BASS_GET))
        if (m.spatialAudio) add(req(P.SPATIAL_GET))
        if (m.inEar) add(req(P.IN_EAR_GET))
        if (m.lowLatency) add(req(P.LATENCY_GET))
        if (m.gestures.isNotEmpty()) add(req(P.GESTURES_GET))
        if (m.dualConnection) { add(req(P.DUAL_GET)); add(req(P.DUAL_DEVICES_GET, 0)) }
    }

    fun time(epochSeconds: Long) = req(P.TIME_SET, (epochSeconds shr 24 and 0xFF).toInt(), (epochSeconds shr 16 and 0xFF).toInt(),
        (epochSeconds shr 8 and 0xFF).toInt(), (epochSeconds and 0xFF).toInt())

    val battery get() = req(P.BATTERY_GET)
    fun noise(mode: NoiseMode) = req(P.ANC_SET, 0x01, mode.byte, 0x00)
    fun personalAnc(on: Boolean) = req(P.PERSONAL_ANC_SET, bool(on))
    fun eq(preset: EqPreset) = req(P.EQ_SET, preset.byte, 0x00)
    fun customEq(eq: CustomEq) = Request(P.CUSTOM_EQ_SET, CustomEqCodec.encode(eq))
    fun ultraBass(on: Boolean, level: Int) = req(P.BASS_SET, bool(on), level.coerceIn(1, 5) * 2)
    fun spatial(on: Boolean) = req(P.SPATIAL_SET, bool(on))
    fun inEar(on: Boolean) = req(P.IN_EAR_SET, 0x01, 0x01, bool(on))
    fun lowLatency(on: Boolean) = req(P.LATENCY_SET, if (on) 1 else 2, 0x00)
    fun ring(part: Int, on: Boolean) = req(P.RING_SET, part, bool(on))
    fun fitTest(start: Boolean) = req(P.FIT_TEST_SET, bool(start))
    fun dual(on: Boolean) = req(P.DUAL_SET, bool(on))
    fun dualDevices(known: Int) = req(P.DUAL_DEVICES_GET, known)
    fun dualDevice(address: String, connect: Boolean): Request {
        val mac = address.split(':').map { it.toInt(16) }
        return req(P.DUAL_DEVICES_SET, bool(connect), *mac.toIntArray())
    }
    fun gesture(part: Int, type: GestureType, action: GestureAction) = req(P.GESTURES_SET, 0x01, part, 0x01, type.byte, action.byte)
}
