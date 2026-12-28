/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder

enum class Link { NO_PERMISSION, BLUETOOTH_OFF, NOT_PAIRED, DISCONNECTED, CONNECTING, CONNECTED }

data class Battery(val level: Int, val charging: Boolean)

enum class Fit(val label: String) { GOOD("Good seal"), POOR("Try another ear tip size"), ERROR("Couldn't measure") }

data class FitTest(val running: Boolean, val left: Fit? = null, val right: Fit? = null)

data class OtherDevice(val address: String, val name: String, val connected: Boolean)

/** Bass, mid and treble, each −6…+6 dB. */
data class CustomEq(val bass: Float = 0f, val mid: Float = 0f, val treble: Float = 0f)

/** Everything known about the earbuds right now. Null means "not heard yet". */
data class EarState(
    val link: Link = Link.DISCONNECTED,
    val deviceName: String? = null,
    val address: String? = null,
    val modelId: String? = null,
    val model: EarModel? = null,
    val left: Battery? = null,
    val right: Battery? = null,
    val case: Battery? = null,
    /** The case only reports while it's open or a bud is in it; otherwise [case] is the last level it gave. */
    val caseStale: Boolean = false,
    val noise: NoiseMode? = null,
    val personalAnc: Boolean? = null,
    val eq: EqPreset? = null,
    val customEq: CustomEq? = null,
    val ultraBass: Boolean? = null,
    val ultraBassLevel: Int = 3,
    val spatial: Boolean? = null,
    val inEar: Boolean? = null,
    val lowLatency: Boolean? = null,
    val dual: Boolean? = null,
    val otherDevices: List<OtherDevice> = emptyList(),
    val gestures: Map<Pair<Int, Int>, Int> = emptyMap(),
    val firmware: String? = null,
    val serial: String? = null,
    val fitTest: FitTest? = null,
    val ringing: Set<Int> = emptySet(),
    val error: String? = null,
) {
    val connected get() = link == Link.CONNECTED
    /** The lower of the two earbuds, for a single number (the tile, the widget). */
    val budsLevel: Int? get() = listOfNotNull(left?.level, right?.level).minOrNull()
}

/** Folds what the earbuds send into [EarState]. Pure, so every packet shape is covered by tests. */
object EarParser {
    fun apply(s: EarState, f: Frame): EarState = when (f.command) {
        EarProtocol.MODEL_RET, EarProtocol.PROTOCOL_RET -> {
            if (f.payload.size < 2 || s.modelId != null) s else {
                val id = "%X".format(f.u(1) shl 8 or f.u(0))
                s.copy(modelId = id, model = EarModel.find(id, s.deviceName) ?: s.model ?: EarModel.other(id, s.deviceName ?: "Nothing earbuds"))
            }
        }
        EarProtocol.FIRMWARE_RET -> s.copy(firmware = String(f.payload, Charsets.US_ASCII).trim { it <= ' ' || it == '\u0000' }.ifEmpty { null })
        EarProtocol.SERIAL_RET -> s.copy(serial = serial(f.payload) ?: s.serial)
        EarProtocol.BATTERY_RET, EarProtocol.BATTERY_NTFY -> battery(s, f)
        EarProtocol.ANC_RET, EarProtocol.ANC_NTFY -> NoiseMode.of(f.u(1))?.let { s.copy(noise = it) } ?: s
        EarProtocol.PERSONAL_ANC_RET -> f.u(0).takeIf { it == 0 || it == 1 }?.let { s.copy(personalAnc = it == 1) } ?: s
        EarProtocol.EQ_RET, EarProtocol.LISTENING_MODE_RET -> EqPreset.of(f.u(0))?.let { s.copy(eq = it) } ?: s
        EarProtocol.CUSTOM_EQ_RET -> CustomEqCodec.decode(f.payload)?.let { s.copy(customEq = it) } ?: s
        EarProtocol.BASS_RET, EarProtocol.BASS_NTFY -> if (f.payload.size < 2) s else
            s.copy(ultraBass = f.u(0) == 1, ultraBassLevel = (f.u(1) / 2).coerceIn(1, 5))
        EarProtocol.SPATIAL_RET -> if (f.payload.isEmpty()) s else s.copy(spatial = f.u(0) == 1)
        EarProtocol.IN_EAR_RET -> if (f.payload.size < 3) s else s.copy(inEar = f.u(2) == 1)
        EarProtocol.LATENCY_RET, EarProtocol.LATENCY_NTFY -> if (f.payload.isEmpty()) s else s.copy(lowLatency = f.u(0) == 1)
        EarProtocol.DUAL_RET, EarProtocol.DUAL_NTFY -> if (f.payload.isEmpty()) s else s.copy(dual = f.u(0) == 1)
        EarProtocol.DUAL_DEVICES_RET -> s.copy(otherDevices = mergeDevices(s.otherDevices, devices(f.payload)))
        EarProtocol.DUAL_DEVICES_NTFY -> deviceEvent(s, f)
        EarProtocol.GESTURES_RET -> gestures(s, f)
        EarProtocol.FIT_TEST_NTFY -> if (f.payload.size < 2) s else s.copy(fitTest = FitTest(false, fit(f.u(0)), fit(f.u(1))))
        else -> s
    }

    private fun battery(s: EarState, f: Frame): EarState {
        val count = f.u(0)
        if (count <= 0) return s
        var out = s
        for (i in 0 until count) {
            val part = f.u(1 + i * 2); val raw = f.u(2 + i * 2)
            if (part < 0 || raw < 0) break
            val b = Battery(raw and 0x7F, raw and 0x80 != 0)
            out = when (part) {
                EarProtocol.PART_LEFT, EarProtocol.PART_SINGLE -> out.copy(left = b)
                EarProtocol.PART_RIGHT -> out.copy(right = b)
                EarProtocol.PART_CASE -> out.copy(case = b, caseStale = false)
                else -> out
            }
        }
        // A part that isn't listed is out of range (a bud in the closed case, the case lid shut).
        val listed = (0 until count).map { f.u(1 + it * 2) }.toSet()
        if (EarProtocol.PART_SINGLE !in listed) {
            if (EarProtocol.PART_LEFT !in listed) out = out.copy(left = null)
            if (EarProtocol.PART_RIGHT !in listed) out = out.copy(right = null)
        }
        // The closed case stops reporting: keep its last level, marked as such.
        if (EarProtocol.PART_CASE !in listed && out.case != null) out = out.copy(caseStale = true)
        return out
    }

    /** The serial is the line "x,4,<serial>" in a small CSV the earbuds send. */
    private fun serial(p: ByteArray): String? {
        if (p.size < 2) return null
        return String(p, 1, p.size - 1, Charsets.UTF_8).trim().lines().firstNotNullOfOrNull { line ->
            val parts = line.split(','); if (parts.size == 3 && parts[1].trim() == "4" && parts[2].isNotBlank()) parts[2].trim() else null
        }
    }

    private fun gestures(s: EarState, f: Frame): EarState {
        val count = f.u(0)
        if (count <= 0) return s
        val map = s.gestures.toMutableMap()
        for (i in 0 until count) {
            val o = 1 + i * 4
            if (f.u(o + 3) < 0) break
            map[f.u(o) to f.u(o + 2)] = f.u(o + 3)
        }
        return s.copy(gestures = map)
    }

    private fun fit(b: Int) = when (b) { 0 -> Fit.GOOD; 1 -> Fit.POOR; else -> Fit.ERROR }

    private fun hex(p: ByteArray, from: Int) = (from until from + 6).joinToString(":") { "%02X".format(p[it]) }

    fun devices(p: ByteArray): List<OtherDevice> {
        if (p.size < 3) return emptyList()
        var left = p[2].toInt() and 0xFF
        var i = 3
        val out = mutableListOf<OtherDevice>()
        while (left > 0 && i + 8 <= p.size) {
            val flags = p[i].toInt() and 0xFF
            val mac = hex(p, i + 1)
            val lenByte = p[i + 7].toInt() and 0xFF
            val clipped = lenByte and 0x80 != 0
            val len = if (clipped) 0x1F else lenByte and 0x7F
            i += 8
            if (i + len > p.size) break
            val name = String(p, i, len, Charsets.UTF_8).replace("\uFFFD", "") + if (clipped) "…" else ""
            i += len; left--
            out += OtherDevice(mac, name, flags and 0x0F == 0x01)
        }
        return out
    }

    private fun mergeDevices(old: List<OtherDevice>, new: List<OtherDevice>) =
        (old.filter { o -> new.none { it.address == o.address } } + new)

    private fun deviceEvent(s: EarState, f: Frame): EarState {
        if (f.payload.size < 7) return s
        val mac = hex(f.payload, 1)
        return s.copy(otherDevices = s.otherDevices.map { if (it.address == mac) it.copy(connected = f.u(0) == 1) else it })
    }
}

/** The custom EQ packet: three bands, each a little-endian float at 6 + 13·band, in the order mid, treble, bass. */
object CustomEqCodec {
    private val TEMPLATE = intArrayOf(
        0x03, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x75, 0x44,
        0xc3, 0xf5, 0x28, 0x3f, 0x02, 0x00, 0x00, 0x00, 0x00, 0x00, 0xc0, 0x5a, 0x45, 0x00,
        0x00, 0x80, 0x3f, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x0c, 0x43, 0xcd, 0xcc,
        0x4c, 0x3f, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
    )

    fun decode(p: ByteArray): CustomEq? {
        if (p.size < 45) return null
        val v = (0 until 3).map { band -> float(p, 6 + band * 13) }.map { it.coerceIn(-6f, 6f) }
        return CustomEq(bass = v[2], mid = v[0], treble = v[1])
    }

    fun encode(eq: CustomEq): ByteArray {
        val p = ByteArray(TEMPLATE.size) { TEMPLATE[it].toByte() }
        val values = listOf(eq.mid, eq.treble, eq.bass).map { it.coerceIn(-6f, 6f) }
        val highest = values.maxOf { kotlin.math.abs(it) }
        // The overall gain lowers everything by the loudest band so nothing clips; 0 is sent as −0.
        put(p, 1, if (highest == 0f) byteArrayOf(0, 0, 0, 0x80.toByte()) else floatBytes(-highest))
        values.forEachIndexed { i, v -> put(p, 6 + i * 13, floatBytes(v)) }
        return p
    }

    private fun float(p: ByteArray, at: Int): Float {
        val b = p.copyOfRange(at, at + 4)
        // A tiny value with the top bit of its last byte set is how the earbuds write a small negative number.
        if (b[0].toInt() == 0 && b[1].toInt() == 0 && b[2].toInt() == 0 && b[3].toInt() and 0x80 != 0) {
            b[3] = (b[3].toInt() and 0x7F).toByte()
            return -ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).float
        }
        return ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).float
    }

    private fun floatBytes(v: Float): ByteArray = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(v).array()

    private fun put(p: ByteArray, at: Int, b: ByteArray) = b.copyInto(p, at)
}
