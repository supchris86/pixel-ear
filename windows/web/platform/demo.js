// Made-up Nothing Ear (3) for screenshots and for looking around without earbuds. Same shape as NothingDevice.

import { Emitter } from '../core/emitter.js';
import { capabilitiesForName, bassLevels } from '../core/models.js';

class DemoDevice extends Emitter {
  constructor() {
    super();
    const caps = capabilitiesForName('Nothing Ear (3)');
    // Ear (3)'s default controls, as Nothing X sets them.
    const g = { double: 9, triple: 8, hold: 22, doubleHold: 1 };
    this.state = {
      connected: true, name: 'Nothing Ear (3)',
      battery: { left: { level: 82, charging: false }, right: { level: 79, charging: false }, case: { level: 64, charging: true }, stereo: null },
      noiseMode: 'anc', ancStrength: 'adaptive', noisePending: false,
      bass: { enabled: false, level: 3 }, bassPending: false,
      quick: { inEar: true, lowLatency: false, personalSound: true, spatial: 'off', pending: {}, firmware: '1.0.4.21', ringing: null },
      eq: { preset: 0, pending: false, custom: { bass: 2, mid: -1, treble: 2 } },
      dual: { enabled: true, pending: false, busyMac: null, devices: [
        { mac: 'AABBCCDDEE01', name: 'Pixel 11 Pro', isSelf: false, isConnected: true },
        { mac: 'AABBCCDDEE02', name: 'DESKTOP-CHRIS', isSelf: true, isConnected: true },
        { mac: 'AABBCCDDEE03', name: "Chris's laptop", isSelf: false, isConnected: false },
      ] },
      gestures: { left: { ...g }, right: { ...g }, case: { caseHold: 11 }, pending: {} },
      fit: null, serial: 'SH1023500000001',
      capabilities: { ...caps, bassLevels: bassLevels(caps.bassSteps) },
    };
  }
  #set(patch) { this.state = { ...this.state, ...patch }; this.emit('change', this.getState()); }
  start() { setTimeout(() => this.emit('change', this.getState()), 0); }
  getState() { return structuredClone(this.state); }
  refreshPanel() {}
  setNoiseMode(mode) { this.#set({ noiseMode: mode, ancStrength: mode === 'anc' ? (this.state.ancStrength ?? 'adaptive') : null }); }
  setAncStrength(s) { this.#set({ noiseMode: 'anc', ancStrength: s }); }
  setBass(c) { this.#set({ bass: { ...this.state.bass, ...c } }); }
  setEqPreset(id) { this.#set({ eq: { ...this.state.eq, preset: id, savedId: null } }); }
  setCustomEq(b) { this.#set({ eq: { ...this.state.eq, custom: b, preset: this.state.capabilities.eq.customId, savedId: null } }); }
  applySavedEq(id, gains) { this.#set({ eq: { ...this.state.eq, custom: { ...gains }, preset: this.state.capabilities.eq.customId, savedId: id } }); return true; }
  setQuickToggle(n, on) { this.#set({ quick: { ...this.state.quick, [n]: on } }); }
  setSpatialAudio(m) { this.#set({ quick: { ...this.state.quick, spatial: m } }); }
  ring(side, on) { this.#set({ quick: { ...this.state.quick, ringing: on ? side : null } }); }
  setDualConnection(on) { this.#set({ dual: { ...this.state.dual, enabled: on } }); }
  setDualDeviceConnected(mac, c) { this.#set({ dual: { ...this.state.dual, devices: this.state.dual.devices.map((d) => (d.mac === mac ? { ...d, isConnected: c } : d)) } }); }
  setGesture(side, key, value) { this.#set({ gestures: { ...this.state.gestures, [side]: { ...this.state.gestures[side], [key]: value === 'noise' ? 22 : value } } }); }
  setGestureNoiseCycle(side, key, cycle) {
    const code = Object.entries(this.state.capabilities.gestures.noiseCycles).find(([, c]) => c.anc === !!cycle.anc && c.transparency === !!cycle.transparency && c.off === !!cycle.off)?.[0];
    if (code) this.setGesture(side, key, Number(code));
  }
  startFitTest() { this.#set({ fit: { running: true } }); setTimeout(() => this.#set({ fit: { running: false, left: 'good', right: 'poor' } }), 4000); }
  stopFitTest() { this.#set({ fit: null }); }
}

export { DemoDevice };
