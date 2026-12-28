/*
 * Pixel Ear - a companion app for Nothing earbuds on Android.
 * Copyright (C) 2026 supchris86. Licensed under the GNU GPL v3 (see LICENSE).
 */
package com.williamsfyi.pixelear

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import com.williamsfyi.pixelear.bt.EarLink
import com.williamsfyi.pixelear.protocol.Battery
import com.williamsfyi.pixelear.protocol.CustomEq
import com.williamsfyi.pixelear.protocol.EarModel
import com.williamsfyi.pixelear.protocol.EarParser
import com.williamsfyi.pixelear.protocol.EarProtocol
import com.williamsfyi.pixelear.protocol.EarRequests
import com.williamsfyi.pixelear.protocol.EarState
import com.williamsfyi.pixelear.protocol.EqPreset
import com.williamsfyi.pixelear.protocol.Fit
import com.williamsfyi.pixelear.protocol.FitTest
import com.williamsfyi.pixelear.protocol.Frame
import com.williamsfyi.pixelear.protocol.GestureAction
import com.williamsfyi.pixelear.protocol.GestureSlot
import com.williamsfyi.pixelear.protocol.Link
import com.williamsfyi.pixelear.protocol.NoiseMode
import com.williamsfyi.pixelear.protocol.OtherDevice
import com.williamsfyi.pixelear.protocol.Request
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.resume

/**
 * The earbuds, for the whole app: the screen, the Quick Settings tile and the widget all read [state] and call the
 * setters here. The connection opens while something is using it ([hold] / [release]) and closes a little after the
 * last one lets go, so the earbuds aren't kept busy (only one app can talk to them at a time).
 */
object Ear {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(EarState())
    val state: StateFlow<EarState> = _state

    private lateinit var app: Context
    private var link: EarLink? = null
    private var holders = 0
    private var closeJob: Job? = null
    private var connectJob: Job? = null
    private var pollJob: Job? = null
    private var fitJob: Job? = null
    private var demo = false

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        Saved.load(app)?.let { saved -> _state.value = saved.copy(link = Link.DISCONNECTED) }
    }

    /** Something (the screen, the tile) wants the earbuds: connect if needed. */
    fun hold() {
        holders++
        closeJob?.cancel()
        connect()
    }

    /** It's done; disconnect a little later if nothing else holds on. */
    fun release(afterMs: Long = 15_000) {
        holders = (holders - 1).coerceAtLeast(0)
        if (holders > 0 || demo) return
        closeJob?.cancel()
        closeJob = scope.launch { delay(afterMs); if (holders == 0) disconnect() }
    }

    fun retry() = connect(force = true)

    @SuppressLint("MissingPermission")
    private fun connect(force: Boolean = false) {
        if (demo || !::app.isInitialized) return
        if (link != null || (connectJob?.isActive == true && !force)) return
        connectJob?.cancel()
        connectJob = scope.launch {
            if (app.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                _state.update { it.copy(link = Link.NO_PERMISSION) }; return@launch
            }
            val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
            if (adapter == null || !adapter.isEnabled) { _state.update { it.copy(link = Link.BLUETOOTH_OFF) }; return@launch }
            val candidates = candidates(adapter.bondedDevices.orEmpty())
            if (candidates.isEmpty()) { _state.update { it.copy(link = Link.NOT_PAIRED) }; return@launch }
            _state.update { it.copy(link = Link.CONNECTING, error = null) }
            val playing = connectedAudio()
            val ordered = candidates.sortedByDescending { (it.address in playing).compareTo(false) * 2 + (it.address == _state.value.address).compareTo(false) }
            for (device in ordered.filter { it.address in playing }.ifEmpty { ordered }) {
                val l = EarLink(device, scope, onFrame = ::onFrame, onClosed = { e -> scope.launch { closed(e) } })
                val ok = withContext(Dispatchers.IO) { runCatching { l.open() }.isSuccess }
                if (ok) {
                    link = l
                    val known = _state.value.takeIf { it.address == device.address }
                    val lastCase = (known ?: Saved.load(app)?.takeIf { it.address == device.address })?.case
                    _state.value = (known ?: EarState()).copy(case = lastCase, caseStale = lastCase != null, link = Link.CONNECTED, deviceName = device.name, address = device.address,
                        modelId = null, model = EarModel.find(null, device.name) ?: known?.model, error = null)
                    EarRequests.hello.forEach(l::send)
                    // Earbuds that don't say their model: go by name.
                    scope.launch { delay(2_000); if (_state.value.modelId == null) _state.value.model?.let(::readAll) ?: readAll(EarModel.other("", device.name ?: "Nothing earbuds")) }
                    startPolling()
                    return@launch
                }
            }
            _state.update { it.copy(link = Link.DISCONNECTED, error = "Your earbuds aren't connected. Take them out of the case, or connect them in Bluetooth settings.") }
        }
    }

    @SuppressLint("MissingPermission")
    private fun candidates(bonded: Set<BluetoothDevice>) = bonded.filter { d ->
        d.uuids?.any { it.uuid == EarProtocol.SERVICE_UUID } == true || (d.name ?: "").let { n -> n.startsWith("Nothing ") || n.startsWith("CMF ") }
    }

    /** Addresses of the headphones the phone is playing to right now. */
    private suspend fun connectedAudio(): Set<String> = suspendCancellableCoroutine { cont ->
        val adapter = app.getSystemService(BluetoothManager::class.java)?.adapter
        val asked = adapter?.getProfileProxy(app, object : BluetoothProfile.ServiceListener {
            @SuppressLint("MissingPermission")
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val set = runCatching { proxy.connectedDevices.map { it.address }.toSet() }.getOrDefault(emptySet())
                adapter.closeProfileProxy(profile, proxy)
                if (cont.isActive) cont.resume(set)
            }
            override fun onServiceDisconnected(profile: Int) { if (cont.isActive) cont.resume(emptySet()) }
        }, BluetoothProfile.A2DP) ?: false
        if (!asked && cont.isActive) cont.resume(emptySet())
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch { while (true) { delay(60_000); send(EarRequests.battery) } }
    }

    private fun readAll(m: EarModel) { EarRequests.readAll(m).forEach(::send) }

    private fun onFrame(f: Frame) = scope.launch {
        val before = _state.value
        val after = EarParser.apply(before, f)
        if (before.modelId == null && after.modelId != null) after.model?.let(::readAll)
        if (after.fitTest != null && !after.fitTest.running && before.fitTest?.running == true) fitJob?.cancel()
        _state.value = after
        if (after.left != before.left || after.right != before.right || after.case != before.case || after.noise != before.noise) changed()
    }

    private fun closed(e: IOException?) {
        link = null; pollJob?.cancel()
        _state.update { it.copy(link = Link.DISCONNECTED, ringing = emptySet(), fitTest = null) }
        changed()
        if (holders > 0 && e != null) scope.launch { delay(3_000); if (holders > 0) connect() }
    }

    fun disconnect() {
        link?.close(); link = null; pollJob?.cancel()
        if (!demo) _state.update { it.copy(link = Link.DISCONNECTED, ringing = emptySet(), fitTest = null) }
        changed()
    }

    /** Saves what the widget and tile show, and asks them to redraw. */
    private fun changed() {
        if (!::app.isInitialized || demo) return
        Saved.save(app, _state.value)
        com.williamsfyi.pixelear.widget.BatteryWidget.updateAll(app)
        com.williamsfyi.pixelear.tile.NoiseTile.refresh(app)
    }

    private fun send(r: Request) { if (!demo) link?.send(r) }
    private fun set(r: Request, change: (EarState) -> EarState) { _state.update(change); send(r) }

    // ----- controls -----

    fun setNoise(mode: NoiseMode) = set(EarRequests.noise(mode)) { it.copy(noise = mode) }.also { changed() }
    fun setPersonalAnc(on: Boolean) = set(EarRequests.personalAnc(on)) { it.copy(personalAnc = on) }
    fun setEq(p: EqPreset) {
        set(EarRequests.eq(p)) { it.copy(eq = p) }
        if (p == EqPreset.CUSTOM) send(Request(EarProtocol.CUSTOM_EQ_GET))
    }
    fun setCustomEq(eq: CustomEq) = set(EarRequests.customEq(eq)) { it.copy(customEq = eq, eq = EqPreset.CUSTOM) }
    fun setUltraBass(on: Boolean, level: Int = _state.value.ultraBassLevel) = set(EarRequests.ultraBass(on, level)) { it.copy(ultraBass = on, ultraBassLevel = level) }
    fun setSpatial(on: Boolean) = set(EarRequests.spatial(on)) { it.copy(spatial = on) }
    fun setInEar(on: Boolean) = set(EarRequests.inEar(on)) { it.copy(inEar = on) }
    fun setLowLatency(on: Boolean) = set(EarRequests.lowLatency(on)) { it.copy(lowLatency = on) }
    fun setDual(on: Boolean) = set(EarRequests.dual(on)) { it.copy(dual = on) }
    fun connectOther(d: OtherDevice, connect: Boolean) =
        set(EarRequests.dualDevice(d.address, connect)) { s -> s.copy(otherDevices = s.otherDevices.map { if (it.address == d.address) it.copy(connected = connect) else it }) }
    fun refreshOthers() = send(EarRequests.dualDevices(0))
    fun setGesture(slot: GestureSlot, action: GestureAction) =
        set(EarRequests.gesture(slot.part, slot.type, action)) { it.copy(gestures = it.gestures + (slot.key to action.byte)) }

    fun ring(part: Int, on: Boolean) = set(EarRequests.ring(part, on)) { it.copy(ringing = if (on) it.ringing + part else it.ringing - part) }

    fun startFitTest() {
        val seconds = _state.value.model?.fitTestSeconds ?: 10
        set(EarRequests.fitTest(true)) { it.copy(fitTest = FitTest(true)) }
        fitJob?.cancel()
        fitJob = scope.launch {
            if (demo) { delay(seconds * 1000L); _state.update { it.copy(fitTest = FitTest(false, Fit.GOOD, Fit.POOR)) }; return@launch }
            delay((seconds + 8) * 1000L)
            _state.update { s -> if (s.fitTest?.running == true) s.copy(fitTest = FitTest(false, Fit.ERROR, Fit.ERROR)) else s }
        }
    }
    fun stopFitTest() { fitJob?.cancel(); set(EarRequests.fitTest(false)) { it.copy(fitTest = null) } }

    // ----- demo (screenshots, and trying the app without earbuds) -----

    fun demo(on: Boolean = true) {
        demo = on
        if (!on) { _state.value = EarState(); return }
        disconnect()
        _state.value = EarState(
            link = Link.CONNECTED, deviceName = "Nothing Ear (3)", address = "2C:BE:EB:00:00:00", modelId = "B173", model = EarModel.EAR_3,
            left = Battery(82, false), right = Battery(79, false), case = Battery(64, true),
            noise = NoiseMode.ADAPTIVE, personalAnc = true, eq = EqPreset.BALANCED, customEq = CustomEq(2f, -1f, 1.5f),
            ultraBass = false, ultraBassLevel = 3, spatial = false, inEar = true, lowLatency = false, dual = true,
            otherDevices = listOf(OtherDevice("AA:BB:CC:DD:EE:01", "Pixel 11 Pro", true), OtherDevice("AA:BB:CC:DD:EE:02", "Chris's laptop", false)),
            gestures = EarModel.EAR_3.gestures.associate { it.key to it.default.byte }, firmware = "1.0.4.21", serial = "SH1023500000001",
        )
    }
    val isDemo get() = demo
}
