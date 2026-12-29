import assert from 'node:assert/strict';
import test from 'node:test';
import { PcFeatures } from '../web/core/pc-features.js';
import { eqLink, parseEqLink } from '../web/core/eq-share.js';
import { DemoDevice } from '../web/platform/demo.js';

function setup({ taken = [] } = {}) {
  const device = new DemoDevice();
  const data = new Map();
  const store = { get: (k) => data.get(k) ?? null, set: (k, v) => data.set(k, v) };
  const registered = new Map();
  const shell = {
    stereo: [],
    async registerShortcut(accel, run) { if (taken.includes(accel)) throw new Error('HotKey already registered'); registered.set(accel, run); return true; },
    async unregisterShortcuts() { registered.clear(); },
    async setStereoLock(on) { this.stereo.push(on); },
  };
  const pc = new PcFeatures(device, store, shell);
  return { device, store, data, shell, pc, registered };
}

const tick = (ms = 0) => new Promise((r) => setTimeout(r, ms));

test('EQ links round-trip and reject anything else', () => {
  const link = eqLink({ name: 'Night drive', gains: { bass: 4, mid: -1, treble: 2 } });
  assert.equal(link, 'pixelear://eq?n=Night%20drive&b=4&m=-1&t=2');
  assert.deepEqual(parseEqLink(`Try this: ${link} !`), { name: 'Night drive', gains: { bass: 4, mid: -1, treble: 2 } });
  assert.equal(parseEqLink('pixelear://eq?n=x&b=9&m=0&t=0'), null);
  assert.deepEqual(parseEqLink('pixelear://eq?n=Half&b=2.5&m=-0.5&t=0').gains, { bass: 2.5, mid: -0.5, treble: 0 });
  assert.equal(eqLink({ name: 'H', gains: { bass: 2.5, mid: 0, treble: -1 } }), 'pixelear://eq?n=H&b=2.5&m=0&t=-1');
  assert.equal(parseEqLink('pixelear://eq?n=x&b=1&m=0'), null);
  assert.equal(parseEqLink('https://example.com'), null);
});

test('shortcuts register Ctrl+Alt letters, report taken ones and run the actions', async () => {
  const { pc, registered, device } = setup({ taken: ['Control+Alt+B'] });
  await pc.applyShortcuts();
  assert.deepEqual(pc.shortcutStatus, { noise: 'ok', lowLatency: 'ok', bass: 'taken' });
  assert.equal(device.getState().noiseMode, 'anc');
  registered.get('Control+Alt+N')();
  assert.equal(device.getState().noiseMode, 'off');
  registered.get('Control+Alt+N')();
  assert.equal(device.getState().noiseMode, 'transparency');
  registered.get('Control+Alt+L')();
  assert.equal(device.getState().quick.lowLatency, true);
  // Choosing a letter another action has takes it from that action.
  await pc.setShortcutKey('bass', 'N');
  assert.equal(pc.settings.shortcuts.keys.noise, '');
  assert.equal(pc.shortcutStatus.noise, 'off');
  await pc.setShortcutsEnabled(false);
  assert.equal(registered.size, 0);
});

test('app profiles apply in front of their app and put things back after', async () => {
  const { pc, device } = setup();
  pc.saveRule({ exe: 'Game.exe', noise: 'off', lowLatency: true, eq: 'keep', bass: 'keep' });
  assert.throws(() => pc.saveRule({ exe: 'game.EXE' }), /already/);
  assert.throws(() => pc.saveRule({ exe: 'not a program' }), /file name/);
  pc.onForeground('Game.exe');
  assert.equal(device.getState().noiseMode, 'off');
  assert.equal(device.getState().quick.lowLatency, true);
  assert.equal(pc.activeRule().exe, 'Game.exe');
  pc.onForeground('explorer.exe');
  assert.equal(device.getState().noiseMode, 'anc');
  assert.equal(device.getState().quick.lowLatency, false);
  assert.equal(pc.activeRule(), null);
});

test('a change made by hand during a profile stays', () => {
  const { pc, device } = setup();
  pc.saveRule({ exe: 'Spotify.exe', noise: 'transparency' });
  pc.onForeground('Spotify.exe');
  assert.equal(device.getState().noiseMode, 'transparency');
  device.setNoiseMode('off'); // by hand
  pc.onForeground('Code.exe');
  assert.equal(device.getState().noiseMode, 'off');
});

test('switching straight between two profiles keeps the original settings to go back to', () => {
  const { pc, device } = setup();
  pc.saveRule({ exe: 'A.exe', noise: 'off', lowLatency: true });
  pc.saveRule({ exe: 'B.exe', noise: 'transparency' });
  pc.onForeground('A.exe');
  pc.onForeground('B.exe');
  assert.equal(device.getState().noiseMode, 'transparency');
  assert.equal(device.getState().quick.lowLatency, false); // A's low lag went back
  pc.onForeground('C.exe');
  assert.equal(device.getState().noiseMode, 'anc');
});

test('without going back, a profile leaves its settings', () => {
  const { pc, device } = setup();
  pc.setRestore(false);
  pc.saveRule({ exe: 'Game.exe', noise: 'off' });
  pc.onForeground('Game.exe');
  pc.onForeground('Other.exe');
  assert.equal(device.getState().noiseMode, 'off');
});

test('My EQ saves, renames, imports with a fresh name, and profiles can use a saved EQ', () => {
  const { pc, device, data } = setup();
  const p = pc.saveEq('Night drive', { bass: 4, mid: -1, treble: 2 });
  assert.throws(() => pc.saveEq('night DRIVE', { bass: 0, mid: 0, treble: 0 }), /already/);
  const copy = pc.importEq({ name: 'Night drive', gains: { bass: 1, mid: 1, treble: 1 } });
  assert.equal(copy.name, 'Night drive (2)');
  pc.renameEq(copy.id, 'Podcasts');
  assert.deepEqual(pc.library.map((x) => x.name), ['Night drive', 'Podcasts']);
  assert.ok(data.get('pixelear.eq').includes('Podcasts'));
  pc.saveRule({ exe: 'Spotify.exe', eq: `saved:${p.id}` });
  pc.onForeground('Spotify.exe');
  assert.equal(device.getState().eq.savedId, p.id);
  assert.deepEqual(device.getState().eq.custom, { bass: 4, mid: -1, treble: 2 });
  pc.onForeground('Code.exe');
  assert.equal(device.getState().eq.preset, 0);
});

test('settings survive a restart, and the stereo lock is applied when the earbuds connect', async () => {
  const first = setup();
  first.pc.saveRule({ exe: 'Game.exe', noise: 'off' });
  await first.pc.setStereoLock(true);
  assert.deepEqual(first.shell.stereo, [true]);
  const device = new DemoDevice();
  device.state = { ...device.state, connected: false };
  const store = { get: (k) => first.data.get(k) ?? null, set: (k, v) => first.data.set(k, v) };
  const shell = { stereo: [], async registerShortcut() { return true; }, async unregisterShortcuts() {}, async setStereoLock(on) { this.stereo.push(on); } };
  const again = new PcFeatures(device, store, shell);
  assert.equal(again.rules[0].exe, 'Game.exe');
  device.state = { ...device.state, connected: true };
  device.emit('change', device.getState());
  await tick();
  assert.deepEqual(shell.stereo, [true]);
});
