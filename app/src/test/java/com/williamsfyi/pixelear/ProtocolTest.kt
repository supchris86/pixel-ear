/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import com.williamsfyi.pixelear.protocol.Battery
import com.williamsfyi.pixelear.protocol.CustomEq
import com.williamsfyi.pixelear.protocol.CustomEqCodec
import com.williamsfyi.pixelear.protocol.EarModel
import com.williamsfyi.pixelear.protocol.EarParser
import com.williamsfyi.pixelear.protocol.EarProtocol
import com.williamsfyi.pixelear.protocol.EarRequests
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.EqPreset
import com.williamsfyi.pixelear.protocol.Fit
import com.williamsfyi.pixelear.protocol.Frame
import com.williamsfyi.pixelear.protocol.FrameReader
import com.williamsfyi.pixelear.protocol.GestureAction
import com.williamsfyi.pixelear.protocol.GestureType
import com.williamsfyi.pixelear.protocol.NoiseCycle
import com.williamsfyi.pixelear.protocol.NoiseMode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtocolTest {
    private fun bytes(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }
    private fun hex(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private val ear3 = EarState(model = EarModel.EAR_3, modelId = "B173")

    @Test fun encodesTheBatteryRequest() {
        // 55 60 01 | 07 C0 | 00 00 | seq 01 | CRC-16/MODBUS little-endian.
        val f = Frame(EarProtocol.BATTERY_GET, seq = 1).encode()
        assertArrayEquals(bytes(0x55, 0x60, 0x01, 0x07, 0xC0, 0x00, 0x00, 0x01), f.copyOf(8))
        assertEquals(Frame.crc16(f, 8), (f[8].toInt() and 0xFF) or ((f[9].toInt() and 0xFF) shl 8))
        assertEquals(0x4B37, Frame.crc16("123456789".toByteArray()))  // the CRC-16/MODBUS check value
    }

    @Test fun readsSplitAndJoinedFrames() {
        val a = Frame(EarProtocol.ANC_NTFY, bytes(0x01, 0x04, 0x00), 9).encode()
        val b = Frame(EarProtocol.BATTERY_NTFY, bytes(0x01, 0x02, 0x50), 10).encode()
        val r = FrameReader()
        assertTrue(r.feed(bytes(0x00, 0x13) + a.copyOf(5)).isEmpty())
        val got = r.feed(a.copyOfRange(5, a.size) + b)
        assertEquals(listOf(EarProtocol.ANC_NTFY, EarProtocol.BATTERY_NTFY), got.map { it.command })
        assertEquals(9, got[0].seq)
        // A corrupted frame is dropped.
        val bad = b.copyOf().also { it[9] = (it[9] + 1).toByte() }
        assertTrue(r.feed(bad).isEmpty())
    }

    @Test fun parsesModelBatteryAndModes() {
        var s = EarParser.apply(EarState(deviceName = "Nothing Ear (3)"), Frame(EarProtocol.MODEL_RET, bytes(0x73, 0xB1)))
        assertEquals("B173", s.modelId); assertEquals(EarModel.EAR_3, s.model)
        s = EarParser.apply(s, Frame(EarProtocol.BATTERY_RET, bytes(0x03, 0x02, 0x55, 0x03, 0x52, 0x04, 0xC0)))
        assertEquals(Battery(85, false), s.left); assertEquals(Battery(82, false), s.right); assertEquals(Battery(64, true), s.case)
        // The case closed: only the buds are listed.
        s = EarParser.apply(s, Frame(EarProtocol.BATTERY_NTFY, bytes(0x02, 0x02, 0x54, 0x03, 0x52)))
        assertEquals(64, s.case?.level); assertTrue(s.caseStale); assertEquals(84, s.left?.level)
        s = EarParser.apply(s, Frame(EarProtocol.ANC_NTFY, bytes(0x01, 0x04, 0x00)))
        assertEquals(NoiseMode.ADAPTIVE, s.noise)
        s = EarParser.apply(s, Frame(EarProtocol.EQ_RET, bytes(0x03)))
        assertEquals(EqPreset.MORE_BASS, s.eq)
        s = EarParser.apply(s, Frame(EarProtocol.IN_EAR_RET, bytes(0x01, 0x01, 0x00)))
        assertEquals(false, s.inEar)
        s = EarParser.apply(s, Frame(EarProtocol.LATENCY_RET, bytes(0x01)))
        assertEquals(true, s.lowLatency)
        s = EarParser.apply(s, Frame(EarProtocol.FIT_TEST_NTFY, bytes(0x00, 0x01)))
        assertEquals(Fit.GOOD, s.fitTest?.left); assertEquals(Fit.POOR, s.fitTest?.right)
        s = EarParser.apply(s, Frame(EarProtocol.FIRMWARE_RET, "1.0.4.21".toByteArray()))
        assertEquals("1.0.4.21", s.firmware)
        s = EarParser.apply(s, Frame(EarProtocol.SERIAL_RET, byteArrayOf(0) + "1,2,xx\n1,4,SH1023500000001\n".toByteArray()))
        assertEquals("SH1023500000001", s.serial)
    }

    @Test fun parsesTheDefaultGestures() {
        // Ear (3)'s default controls, as Nothing X lists them.
        val s = EarParser.apply(ear3, Frame(EarProtocol.GESTURES_RET, hex("0902010209030102090201030803010308020107160301071602010901030109010401070B")))
        assertEquals(9, s.gestures.size)
        assertEquals(GestureAction.SKIP_FORWARD.byte, s.gestures[EarProtocol.PART_LEFT to GestureType.DOUBLE.byte])
        assertEquals(GestureAction.NOISE_ANC_TRANSPARENCY.byte, s.gestures[EarProtocol.PART_RIGHT to GestureType.HOLD.byte])
        assertEquals(GestureAction.ASSISTANT.byte, s.gestures[EarProtocol.PART_CASE to GestureType.HOLD.byte])
        // Every default in the model matches what the earbuds report.
        EarModel.EAR_3.gestures.forEach { assertEquals(it.default.byte, s.gestures[it.key]) }
    }

    @Test fun noiseControlCycles() {
        assertEquals(GestureAction.NOISE_ANC_TRANSPARENCY, GestureAction.noiseFor(setOf(NoiseCycle.ANC, NoiseCycle.TRANSPARENCY)))
        assertEquals(GestureAction.NOISE_ALL, GestureAction.noiseFor(NoiseCycle.entries.toSet()))
        assertEquals(0x15, GestureAction.noiseFor(setOf(NoiseCycle.OFF, NoiseCycle.TRANSPARENCY))?.byte)
    }

    @Test fun buildsRequests() {
        assertArrayEquals(bytes(0x01, 0x07, 0x00), EarRequests.noise(NoiseMode.TRANSPARENCY).payload)
        assertEquals(EarProtocol.ANC_SET, EarRequests.noise(NoiseMode.OFF).command)
        assertArrayEquals(bytes(0x02, 0x00), EarRequests.lowLatency(false).payload)
        assertArrayEquals(bytes(0x01, 0x01, 0x01), EarRequests.inEar(true).payload)
        assertArrayEquals(bytes(0x03, 0x01), EarRequests.ring(EarProtocol.PART_RIGHT, true).payload)
        assertArrayEquals(bytes(0x01, 0x02, 0x01, 0x07, 0x13), EarRequests.gesture(EarProtocol.PART_LEFT, GestureType.HOLD, GestureAction.VOLUME_DOWN).payload)
        assertArrayEquals(bytes(0x01, 0xAA, 0xBB, 0xCC, 0x01, 0x02, 0x03), EarRequests.dualDevice("AA:BB:CC:01:02:03", true).payload)
        assertArrayEquals(bytes(0x01, 0x06), EarRequests.ultraBass(true, 3).payload)
        assertArrayEquals(bytes(0x65, 0x4F, 0x1A, 0x80), EarRequests.time(0x654F1A80L).payload)
    }

    @Test fun customEqRoundTrips() {
        val eq = CustomEq(bass = 3f, mid = -2.5f, treble = 1f)
        val p = CustomEqCodec.encode(eq)
        assertEquals(eq, CustomEqCodec.decode(p))
        assertEquals(CustomEq(), CustomEqCodec.decode(CustomEqCodec.encode(CustomEq())))
        val s = EarParser.apply(ear3, Frame(EarProtocol.CUSTOM_EQ_RET, p))
        assertEquals(eq, s.customEq)
    }

    @Test fun readsDualConnectionDevices() {
        val name = "Pixel 11".toByteArray()
        val p = bytes(0x00, 0x00, 0x01, 0x01, 0xAA, 0xBB, 0xCC, 0x01, 0x02, 0x03, name.size) + name
        val s = EarParser.apply(ear3, Frame(EarProtocol.DUAL_DEVICES_RET, p))
        assertEquals("AA:BB:CC:01:02:03", s.otherDevices.single().address)
        assertEquals("Pixel 11", s.otherDevices.single().name); assertTrue(s.otherDevices.single().connected)
        val off = EarParser.apply(s, Frame(EarProtocol.DUAL_DEVICES_NTFY, bytes(0x00, 0xAA, 0xBB, 0xCC, 0x01, 0x02, 0x03, 0x00)))
        assertEquals(false, off.otherDevices.single().connected)
    }

    @Test fun findsModels() {
        assertEquals(EarModel.EAR_3A, EarModel.find("B190", null))
        assertEquals(EarModel.EAR_3, EarModel.find(null, "Nothing Ear (3)"))
        assertNull(EarModel.find("B999", "CMF Buds 2"))
    }
}
