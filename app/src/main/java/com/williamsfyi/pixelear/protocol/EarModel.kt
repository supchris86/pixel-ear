/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear.protocol

/** Noise control modes, with the byte the earbuds use for each. */
enum class NoiseMode(val byte: Int, val label: String) {
    OFF(0x05, "Off"),
    TRANSPARENCY(0x07, "Transparency"),
    ANC_HIGH(0x01, "High"),
    ANC_MID(0x02, "Mid"),
    ANC_LOW(0x03, "Low"),
    ADAPTIVE(0x04, "Adaptive");

    val isAnc get() = this in ANC

    companion object {
        val ANC = setOf(ANC_HIGH, ANC_MID, ANC_LOW, ADAPTIVE)
        fun of(byte: Int) = entries.firstOrNull { it.byte == byte }
    }
}

/** The earbuds' built-in sound profiles. */
enum class EqPreset(val byte: Int, val label: String) {
    BALANCED(0x00, "Balanced"),
    MORE_BASS(0x03, "More bass"),
    MORE_TREBLE(0x02, "More treble"),
    VOICE(0x01, "Voice"),
    CUSTOM(0x05, "Custom"),
    ADVANCED(0x06, "Advanced");

    companion object { fun of(byte: Int) = entries.firstOrNull { it.byte == byte } }
}

/** How a gesture is made. */
enum class GestureType(val byte: Int, val label: String) {
    DOUBLE(0x02, "Double pinch"),
    TRIPLE(0x03, "Triple pinch"),
    HOLD(0x07, "Pinch and hold"),
    DOUBLE_HOLD(0x09, "Double pinch and hold"),
    BOTH(0x0B, "Pinch both earbuds");

    companion object { fun of(byte: Int) = entries.firstOrNull { it.byte == byte } }
}

/** What a gesture does. Noise control has four bytes: which modes a press cycles through. */
enum class GestureAction(val byte: Int, val label: String) {
    SKIP_FORWARD(0x09, "Skip forward"),
    SKIP_BACK(0x08, "Skip back"),
    ASSISTANT(0x0B, "Voice assistant"),
    NOISE_ANC_TRANSPARENCY(0x16, "Noise control"),
    NOISE_ALL(0x0A, "Noise control"),
    NOISE_ANC_OFF(0x14, "Noise control"),
    NOISE_TRANSPARENCY_OFF(0x15, "Noise control"),
    VOLUME_UP(0x12, "Volume up"),
    VOLUME_DOWN(0x13, "Volume down"),
    MIC(0x1D, "Mic on / off"),
    TALK(0x1D, "Talk (Super Mic)"),
    NEWS(0x1F, "News reader (Nothing phones)"),
    ESSENTIAL_SPACE(0x21, "Essential Space (Nothing phones)"),
    RECORD(0x25, "Record (Nothing phones)"),
    NONE(0x01, "No action");

    val isNoiseControl get() = this in NOISE

    /** For noise control: which modes a press steps through. */
    val cycle: Set<NoiseCycle> get() = when (this) {
        NOISE_ALL -> setOf(NoiseCycle.ANC, NoiseCycle.TRANSPARENCY, NoiseCycle.OFF)
        NOISE_ANC_TRANSPARENCY -> setOf(NoiseCycle.ANC, NoiseCycle.TRANSPARENCY)
        NOISE_ANC_OFF -> setOf(NoiseCycle.ANC, NoiseCycle.OFF)
        NOISE_TRANSPARENCY_OFF -> setOf(NoiseCycle.TRANSPARENCY, NoiseCycle.OFF)
        else -> emptySet()
    }

    companion object {
        val NOISE = setOf(NOISE_ALL, NOISE_ANC_TRANSPARENCY, NOISE_ANC_OFF, NOISE_TRANSPARENCY_OFF)
        fun noiseFor(cycle: Set<NoiseCycle>): GestureAction? = NOISE.firstOrNull { it.cycle == cycle }
    }
}

enum class NoiseCycle(val label: String) { ANC("Noise cancellation"), TRANSPARENCY("Transparency"), OFF("Off") }

/** One customisable gesture: on which part, how it's made, and what it can do. */
data class GestureSlot(val part: Int, val type: GestureType, val actions: List<GestureAction>, val default: GestureAction) {
    val key get() = part to type.byte
}

/**
 * What a model can do. Ear (3) and Ear (3a) are described in full (from Nothing X's own model list); other Nothing
 * and CMF earbuds get the controls nearly all of them share.
 */
data class EarModel(
    val id: String,
    val name: String,
    val shortName: String,
    val noiseModes: List<NoiseMode> = NoiseMode.entries,
    val personalAnc: Boolean = false,
    val eqPresets: List<EqPreset> = listOf(EqPreset.BALANCED, EqPreset.MORE_BASS, EqPreset.MORE_TREBLE, EqPreset.VOICE, EqPreset.CUSTOM),
    val customEq: Boolean = true,
    val ultraBass: Boolean = false,
    val spatialAudio: Boolean = false,
    val inEar: Boolean = true,
    val lowLatency: Boolean = true,
    val fitTestSeconds: Int = 0,
    val ring: Boolean = true,
    val dualConnection: Boolean = true,
    val caseBattery: Boolean = true,
    val caseButton: Boolean = false,
    val gestures: List<GestureSlot> = emptyList(),
    val fullySupported: Boolean = false,
) {
    val fitTest get() = fitTestSeconds > 0

    companion object {
        private val NC = GestureAction.NOISE_ANC_TRANSPARENCY
        private fun buds(type: GestureType, default: GestureAction, vararg actions: GestureAction) =
            listOf(EarProtocol.PART_LEFT, EarProtocol.PART_RIGHT).map { GestureSlot(it, type, actions.toList(), default) }

        val EAR_3 = EarModel(
            id = "B173", name = "Nothing Ear (3)", shortName = "Ear (3)",
            personalAnc = true, ultraBass = true, spatialAudio = true, fitTestSeconds = 10, caseButton = true, fullySupported = true,
            gestures = buds(GestureType.DOUBLE, GestureAction.SKIP_FORWARD, GestureAction.SKIP_FORWARD, GestureAction.SKIP_BACK, GestureAction.ASSISTANT) +
                buds(GestureType.TRIPLE, GestureAction.SKIP_BACK, GestureAction.SKIP_FORWARD, GestureAction.SKIP_BACK, GestureAction.ASSISTANT, GestureAction.NONE) +
                buds(GestureType.HOLD, NC, NC, GestureAction.ASSISTANT, GestureAction.VOLUME_UP, GestureAction.VOLUME_DOWN, GestureAction.MIC, GestureAction.NONE) +
                buds(GestureType.DOUBLE_HOLD, GestureAction.NONE, NC, GestureAction.ASSISTANT, GestureAction.VOLUME_UP, GestureAction.VOLUME_DOWN, GestureAction.NONE) +
                GestureSlot(EarProtocol.PART_CASE, GestureType.HOLD, listOf(GestureAction.ASSISTANT, GestureAction.TALK, GestureAction.NONE), GestureAction.ASSISTANT),
        )

        val EAR_3A = EarModel(
            id = "B190", name = "Nothing Ear (3a)", shortName = "Ear (3a)",
            spatialAudio = true, fitTestSeconds = 9, fullySupported = true,
            gestures = buds(GestureType.DOUBLE, GestureAction.SKIP_FORWARD, GestureAction.SKIP_FORWARD, GestureAction.SKIP_BACK, GestureAction.ASSISTANT) +
                buds(GestureType.TRIPLE, GestureAction.SKIP_BACK, GestureAction.SKIP_FORWARD, GestureAction.SKIP_BACK, GestureAction.ASSISTANT, GestureAction.NONE) +
                buds(GestureType.HOLD, NC, NC, GestureAction.VOLUME_UP, GestureAction.VOLUME_DOWN, GestureAction.ASSISTANT, GestureAction.MIC, GestureAction.RECORD, GestureAction.NONE) +
                buds(GestureType.DOUBLE_HOLD, GestureAction.RECORD, NC, GestureAction.VOLUME_UP, GestureAction.VOLUME_DOWN, GestureAction.ASSISTANT, GestureAction.RECORD, GestureAction.NONE) +
                listOf(GestureSlot(EarProtocol.PART_LEFT, GestureType.BOTH, listOf(GestureAction.RECORD, GestureAction.NONE), GestureAction.RECORD)),
        )

        /** Other Nothing and CMF earbuds: the controls they nearly all share; gestures aren't offered. */
        fun other(id: String, name: String) = EarModel(id = id, name = name, shortName = name.removePrefix("Nothing ").removePrefix("CMF "))

        val KNOWN = listOf(EAR_3, EAR_3A)

        /** By the model id the earbuds report (e.g. "B173"), else by their Bluetooth name. */
        fun find(id: String?, name: String?): EarModel? {
            id?.let { i -> KNOWN.firstOrNull { it.id.equals(i, true) }?.let { return it } }
            val n = name?.trim() ?: return null
            if (n.endsWith("Ear (3)")) return EAR_3
            if (n.endsWith("Ear (3a)")) return EAR_3A
            return null
        }
    }
}
