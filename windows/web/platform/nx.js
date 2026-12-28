// `nx`: everything the page needs from outside it. The earbud logic (core/, from Nothing X for Mac and Windows by
// Yash Raut, MIT) runs in this page; the app shell (src-tauri) provides the window, the tray and the Bluetooth
// RFCOMM channel.
//
// Opened with ?demo (screenshots, or trying it without earbuds), it runs on made-up earbuds instead.

import { NothingDevice } from '../core/nothing-device.js';
import { BluetoothBridge } from './bluetooth-bridge.js';
import { DemoDevice } from './demo.js';

const tauri = window.__TAURI__;
const demo = !tauri || new URLSearchParams(location.search).has('demo');
const invoke = demo ? async () => null : tauri.core.invoke;
const listen = demo ? async () => () => {} : tauri.event.listen;

const device = demo ? new DemoDevice() : new NothingDevice(new BluetoothBridge({ invoke, listen }));

// Tray tooltip: the battery at a glance.
let tooltip = null;
device.on('change', (s) => {
  const pct = (b) => (b ? `${b.level}%${b.charging ? '⚡' : ''}` : '–');
  const next = s.connected
    ? `${s.name}\nLeft ${pct(s.battery.left)} · Right ${pct(s.battery.right)}${s.battery.case ? ` · Case ${pct(s.battery.case)}` : ''}`
    : 'Pixel Ear · not connected';
  if (next !== tooltip) { tooltip = next; invoke('set_tooltip', { text: next }); }
});

async function init() {
  // Noise control from the tray menu.
  await listen('tray:noise', ({ payload }) => device.setNoiseMode(payload));
  // Back from the tray: refresh the battery.
  await listen('window:shown', () => device.refreshPanel());
  const info = (await invoke('init')) ?? { appVersion: '0.1.0', accent: '#00838f' };
  await device.start();
  return { ...info, demo };
}

const nx = { init, device, demo, openUrl: (url) => invoke('open_url', { url }), quit: () => invoke('quit') };
export { nx };
