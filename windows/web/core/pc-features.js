// Pixel Ear for Windows: features around the PC (they follow Nothing X for Windows by Raatul, MIT,
// github.com/itsraatul/nothing-x-windows, written afresh for Pixel Ear's screens):
//
//   - Keyboard shortcuts that work in any app: cycle noise control, low lag, Ultra Bass.
//   - App profiles: settings that switch on by themselves while a chosen app is in front, and switch back after.
//   - Stereo lock: turn the earbuds' headset mode (Hands-Free) off on this PC so music stays in stereo.
//   - My EQ: named custom EQs, shared as a link or QR code (see eq-share.js).
//
// Plain logic: the page gives it the device, a key-value store and the shell's functions, so tests can run it.

import { Emitter } from './emitter.js';
import { readLibrary, validateName } from './eq-library.js';
import { NAME_MAX } from './eq-share.js';

export const SHORTCUTS = [
  { id: 'noise', label: 'Cycle noise control', key: 'N' },
  { id: 'lowLatency', label: 'Low lag mode on or off', key: 'L' },
  { id: 'bass', label: 'Ultra Bass on or off', key: 'B' },
];
/** Shortcuts are Ctrl + Alt + a letter, the same as Nothing X for Windows. */
export const accelerator = (key) => `Control+Alt+${key}`;
export const shortcutLabel = (key) => `Ctrl + Alt + ${key}`;

const STORE_KEY = 'pixelear.pc';
const EQ_KEY = 'pixelear.eq';
const RECENT_MAX = 8;
const EQ_MAX = 256;
const KEEP = 'keep';
/** The fields a profile can set. */
export const PROFILE_FIELDS = ['noise', 'eq', 'lowLatency', 'bass'];

function defaults() {
  return {
    shortcuts: { enabled: true, keys: Object.fromEntries(SHORTCUTS.map((s) => [s.id, s.key])) },
    profiles: { enabled: true, restore: true, rules: [] },
    stereoLock: false,
    recentApps: [],
  };
}

const newId = () => Math.random().toString(36).slice(2, 10) + Date.now().toString(36).slice(-4);

export class PcFeatures extends Emitter {
  /**
   * device: NothingDevice (or the demo); store: { get(key), set(key, value) } holding strings;
   * shell: { registerShortcut(accel, fn) → Promise<boolean>, unregisterShortcuts() → Promise, setStereoLock(on) → Promise }.
   */
  constructor(device, store, shell) {
    super();
    this.device = device;
    this.store = store;
    this.shell = shell;
    this.settings = this.#load(STORE_KEY, defaults(), (v) => ({ ...defaults(), ...v,
      shortcuts: { ...defaults().shortcuts, ...v.shortcuts, keys: { ...defaults().shortcuts.keys, ...v.shortcuts?.keys } },
      profiles: { ...defaults().profiles, ...v.profiles, rules: Array.isArray(v.profiles?.rules) ? v.profiles.rules : [] } }));
    this.library = readLibrary(this.#load(EQ_KEY, { version: 1, presets: [] }, (v) => v));
    /** Per shortcut id: 'ok' | 'taken' | 'off' | 'unsupported'. */
    this.shortcutStatus = {};
    this.stereoError = null;
    this.foreground = null; // the app in front ("Spotify.exe")
    this.active = null; // { ruleId, applied: { field: value }, before: { field: value } } while a profile is on
    this.wasConnected = false;
    device.on('change', (s) => this.#onDevice(s));
  }

  // ---- storage --------------------------------------------------------------

  #load(key, fallback, fix) {
    try {
      const raw = this.store.get(key);
      return raw ? fix(JSON.parse(raw)) : fallback;
    } catch {
      return fallback;
    }
  }

  #save() {
    this.store.set(STORE_KEY, JSON.stringify(this.settings));
    this.emit('change');
  }

  #saveLibrary() {
    this.store.set(EQ_KEY, JSON.stringify({ version: 1, presets: this.library }));
    this.emit('change');
  }

  // ---- keyboard shortcuts ---------------------------------------------------

  async applyShortcuts() {
    const { enabled, keys } = this.settings.shortcuts;
    try { await this.shell.unregisterShortcuts(); } catch { /* none registered */ }
    const status = {};
    for (const s of SHORTCUTS) {
      const key = keys[s.id];
      if (!enabled || !key) { status[s.id] = 'off'; continue; }
      try {
        status[s.id] = (await this.shell.registerShortcut(accelerator(key), () => this.runShortcut(s.id))) ? 'ok' : 'taken';
      } catch {
        status[s.id] = 'taken'; // another app holds it (Windows refuses a second owner)
      }
    }
    this.shortcutStatus = status;
    this.emit('change');
  }

  setShortcutsEnabled(on) {
    this.settings.shortcuts.enabled = !!on;
    this.#save();
    return this.applyShortcuts();
  }

  /** key: 'A'…'Z', or '' for none. Two actions can't share a letter. */
  setShortcutKey(id, key) {
    const k = /^[A-Z]$/.test(key) ? key : '';
    const keys = this.settings.shortcuts.keys;
    if (k) for (const other of Object.keys(keys)) if (other !== id && keys[other] === k) keys[other] = '';
    keys[id] = k;
    this.#save();
    return this.applyShortcuts();
  }

  runShortcut(id) {
    const s = this.device.getState();
    if (!s.connected) return;
    const c = s.capabilities;
    if (id === 'noise') {
      const modes = ['off', ...(c.transparency ? ['transparency'] : []), 'anc'];
      const next = modes[(modes.indexOf(s.noiseMode) + 1) % modes.length];
      this.device.setNoiseMode(next);
    } else if (id === 'lowLatency' && c.lowLatency) {
      this.device.setQuickToggle('lowLatency', !s.quick.lowLatency);
    } else if (id === 'bass' && c.bassSteps) {
      this.device.setBass({ enabled: !s.bass?.enabled });
    }
  }

  // ---- app profiles ---------------------------------------------------------

  get rules() { return this.settings.profiles.rules; }

  setProfilesEnabled(on) {
    this.settings.profiles.enabled = !!on;
    this.#save();
    if (!on) this.#leave(); else this.#evaluate();
  }

  setRestore(on) {
    this.settings.profiles.restore = !!on;
    this.#save();
  }

  /** Adds or replaces a rule: { id?, exe, noise, eq, lowLatency, bass } with 'keep' for fields left alone. */
  saveRule(rule) {
    const exe = String(rule.exe ?? '').trim();
    if (!/^[^\\/:*?"<>|]+\.exe$/i.test(exe)) throw new Error('Enter the program file name, like Spotify.exe.');
    const clash = this.rules.find((r) => r.exe.toLowerCase() === exe.toLowerCase() && r.id !== rule.id);
    if (clash) throw new Error('There is already a profile for this app.');
    const clean = { id: rule.id || newId(), exe };
    for (const f of PROFILE_FIELDS) clean[f] = rule[f] ?? KEEP;
    const i = this.rules.findIndex((r) => r.id === clean.id);
    if (i >= 0) this.rules[i] = clean; else this.rules.push(clean);
    this.#save();
    if (this.active?.ruleId === clean.id) this.active = { ...this.active, ruleId: null }; // re-apply below
    this.#evaluate();
    return clean;
  }

  deleteRule(id) {
    this.settings.profiles.rules = this.rules.filter((r) => r.id !== id);
    this.#save();
    if (this.active?.ruleId === id) this.#leave();
  }

  /** The shell says which app is in front. */
  onForeground(exe) {
    if (!exe) return;
    this.foreground = exe;
    const recent = this.settings.recentApps.filter((a) => a.toLowerCase() !== exe.toLowerCase());
    recent.unshift(exe);
    this.settings.recentApps = recent.slice(0, RECENT_MAX);
    this.store.set(STORE_KEY, JSON.stringify(this.settings));
    this.#evaluate();
    this.emit('change');
  }

  activeRule() {
    return this.active?.ruleId ? this.rules.find((r) => r.id === this.active.ruleId) ?? null : null;
  }

  #onDevice(s) {
    if (s.connected && !this.wasConnected) {
      this.wasConnected = true;
      // A profile's settings belong to the earbuds' session: start over and apply the app in front.
      this.active = null;
      setTimeout(() => this.#evaluate(), 1500); // let the earbuds report their settings first
      if (this.settings.stereoLock) this.shell.setStereoLock(true).catch(() => {});
    } else if (!s.connected && this.wasConnected) {
      this.wasConnected = false;
      this.active = null;
    }
  }

  #evaluate() {
    const s = this.device.getState();
    if (!s.connected || !this.settings.profiles.enabled || !this.foreground) return;
    const rule = this.rules.find((r) => r.exe.toLowerCase() === this.foreground.toLowerCase());
    if (!rule) return this.#leave();
    if (this.active?.ruleId === rule.id) return;
    const before = this.active?.before ?? {};
    const applied = {};
    for (const f of PROFILE_FIELDS) {
      if (rule[f] === KEEP || rule[f] === undefined) continue;
      if (!(f in before)) before[f] = this.#read(f, s);
      applied[f] = rule[f];
      this.#write(f, rule[f], s);
    }
    // Fields the previous profile changed that this one leaves alone go back (when restoring is on).
    if (this.active && this.settings.profiles.restore) {
      for (const [f, v] of Object.entries(this.active.applied)) {
        if (f in applied) continue;
        if (this.#same(f, this.#read(f, s), v)) this.#write(f, before[f], s);
        delete before[f];
      }
    }
    this.active = { ruleId: rule.id, applied, before };
    this.emit('change');
  }

  #leave() {
    if (!this.active) return;
    const s = this.device.getState();
    if (s.connected && this.settings.profiles.restore) {
      // Only what's still as the profile left it: a change made by hand meanwhile stays.
      for (const [f, v] of Object.entries(this.active.applied)) {
        if (this.#same(f, this.#read(f, s), v) && this.active.before[f] !== undefined) this.#write(f, this.active.before[f], s);
      }
    }
    this.active = null;
    this.emit('change');
  }

  #read(f, s) {
    if (f === 'noise') return s.noiseMode;
    if (f === 'eq') return { preset: s.eq.preset, savedId: s.eq.savedId ?? null };
    if (f === 'lowLatency') return !!s.quick.lowLatency;
    if (f === 'bass') return !!s.bass?.enabled;
    return null;
  }

  #same(f, current, wanted) {
    if (f !== 'eq') return current === wanted;
    if (typeof wanted === 'string' && wanted.startsWith('saved:')) return current?.savedId === wanted.slice(6);
    if (typeof wanted === 'object' && wanted) return current?.preset === wanted.preset && (current?.savedId ?? null) === (wanted.savedId ?? null);
    return current?.preset === wanted && !current?.savedId;
  }

  #write(f, v, s) {
    const c = s.capabilities;
    if (f === 'noise' && v !== s.noiseMode) this.device.setNoiseMode(v);
    else if (f === 'lowLatency' && c.lowLatency) this.device.setQuickToggle('lowLatency', !!v);
    else if (f === 'bass' && c.bassSteps) this.device.setBass({ enabled: !!v });
    else if (f === 'eq') {
      if (typeof v === 'string' && v.startsWith('saved:')) {
        const p = this.library.find((x) => x.id === v.slice(6));
        if (p) this.device.applySavedEq(p.id, p.gains);
      } else if (v && typeof v === 'object') {
        const p = v.savedId && this.library.find((x) => x.id === v.savedId);
        if (p) this.device.applySavedEq(p.id, p.gains); else this.device.setEqPreset(v.preset);
      } else if (Number.isInteger(v)) {
        this.device.setEqPreset(v);
      }
    }
  }

  // ---- stereo lock ----------------------------------------------------------

  async setStereoLock(on) {
    this.stereoError = null;
    try {
      await this.shell.setStereoLock(!!on);
      this.settings.stereoLock = !!on;
      this.#save();
    } catch (err) {
      this.stereoError = String(err?.message ?? err);
      this.emit('change');
    }
  }

  // ---- My EQ ----------------------------------------------------------------

  /** Saves bands under a new name (or replaces the one with this id). Returns the preset. */
  saveEq(name, gains, id = null) {
    const clean = validateName(String(name).slice(0, NAME_MAX), this.library, id);
    if (!id && this.library.length >= EQ_MAX) throw new Error('You have the most saved EQs there can be. Delete one first.');
    const preset = { id: id ?? newId(), name: clean, gains: { bass: gains.bass, mid: gains.mid, treble: gains.treble } };
    const i = this.library.findIndex((p) => p.id === preset.id);
    if (i >= 0) this.library[i] = preset; else this.library.push(preset);
    this.#saveLibrary();
    return preset;
  }

  renameEq(id, name) {
    const p = this.library.find((x) => x.id === id);
    if (p) this.saveEq(name, p.gains, id);
  }

  deleteEq(id) {
    this.library = this.library.filter((p) => p.id !== id);
    this.#saveLibrary();
  }

  /** Adds a shared EQ ({ name, gains }); a clashing name gets a number. */
  importEq({ name, gains }) {
    let candidate = name;
    for (let n = 2; this.library.some((p) => p.name.toLowerCase() === candidate.toLowerCase()); n++) {
      candidate = `${name.slice(0, NAME_MAX - 4)} (${n})`;
    }
    return this.saveEq(candidate, gains);
  }
}
