/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.protocol

import java.util.UUID

/** The commands Pixel Ear uses. Gets are Cxxx, sets Fxxx, answers 4xxx, and things the earbuds report Exxx / 7xxx. */
object EarProtocol {
    val SERVICE_UUID: UUID = UUID.fromString("aeac4a03-dff5-498f-843a-34487cf133eb")

    const val PROTOCOL_GET = 0xC001
    const val PROTOCOL_SET = 0xF001
    const val SERIAL_GET = 0xC006
    const val SERIAL_RET = 0x4006
    const val FIRMWARE_GET = 0xC042
    const val FIRMWARE_RET = 0x4042
    const val MODEL_GET = 0xC01C
    const val MODEL_RET = 0x401C
    const val PROTOCOL_RET = 0x4001
    const val TIME_SET = 0xF00A

    const val BATTERY_GET = 0xC007
    const val BATTERY_RET = 0x4007
    const val BATTERY_NTFY = 0xE001

    const val GESTURES_GET = 0xC018
    const val GESTURES_SET = 0xF003
    const val GESTURES_RET = 0x4018

    const val ANC_GET = 0xC01E
    const val ANC_SET = 0xF00F
    const val ANC_RET = 0x401E
    const val ANC_NTFY = 0xE003

    const val PERSONAL_ANC_GET = 0xC020
    const val PERSONAL_ANC_SET = 0xF011
    const val PERSONAL_ANC_RET = 0x4020

    const val EQ_GET = 0xC01F
    const val EQ_SET = 0xF010
    const val EQ_RET = 0x401F
    const val LISTENING_MODE_GET = 0xC050
    const val LISTENING_MODE_RET = 0x4050

    const val CUSTOM_EQ_GET = 0xC044
    const val CUSTOM_EQ_SET = 0xF041
    const val CUSTOM_EQ_RET = 0x4044

    const val BASS_GET = 0xC04E
    const val BASS_SET = 0xF051
    const val BASS_RET = 0x404E
    const val BASS_NTFY = 0x7051

    const val SPATIAL_GET = 0xC04F
    const val SPATIAL_SET = 0xF052
    const val SPATIAL_RET = 0x404F

    const val IN_EAR_GET = 0xC00E
    const val IN_EAR_SET = 0xF004
    const val IN_EAR_RET = 0x400E

    const val LATENCY_GET = 0xC041
    const val LATENCY_SET = 0xF040
    const val LATENCY_RET = 0x4041
    const val LATENCY_NTFY = 0x7040

    const val RING_SET = 0xF002
    const val FIT_TEST_SET = 0xF014
    const val FIT_TEST_NTFY = 0xE00D

    const val DUAL_GET = 0xC027
    const val DUAL_SET = 0xF01A
    const val DUAL_RET = 0x4027
    const val DUAL_NTFY = 0xE006
    const val DUAL_DEVICES_GET = 0xC028
    const val DUAL_DEVICES_SET = 0xF01B
    const val DUAL_DEVICES_RET = 0x4028
    const val DUAL_DEVICES_NTFY = 0xE00E

    /** Which part of the earbuds a battery reading or a gesture belongs to. */
    const val PART_LEFT = 0x02
    const val PART_RIGHT = 0x03
    const val PART_CASE = 0x04
    const val PART_SINGLE = 0x06
}
