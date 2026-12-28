// Pixel Ear for Windows: the screens, the same as Pixel Ear on Android (ui/*.kt there).
//
// Everything is drawn from the earbuds' state (core/nothing-device.js) on each change. Buttons carry
// data-act="…"; one click handler runs them.

import { nx } from './platform/nx.js';
import { icon } from './ui-icons.js';

const app = document.getElementById('app');
const sheet = document.getElementById('sheet');
const scrim = document.getElementById('sheet-scrim');
const device = nx.device;

let S = device.getState();
let page = 'home';
let back = false;
let info = { appVersion: '0.1.0' };
let editing = null; // { side, key } while the gesture sheet is open
let dragging = false; // a slider is being moved: don't redraw under it
let controlsSide = 'left';
let lastCase = null; // the case's last level (it only reports while open)
let customDraft = null;
let customTimer = null;

const esc = (t) => String(t ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]);
const caps = () => S.capabilities;

// ---------------------------------------------------------------------------------------------------------------
// Colours: a Material You palette from the Windows accent colour, like Pixel Ear's from the wallpaper.

function hexToHsl(hex) {
  const n = parseInt(hex.replace('#', ''), 16);
  const r = ((n >> 16) & 255) / 255, g = ((n >> 8) & 255) / 255, b = (n & 255) / 255;
  const max = Math.max(r, g, b), min = Math.min(r, g, b);
  let h = 0; const l = (max + min) / 2; const d = max - min;
  const s = d === 0 ? 0 : d / (1 - Math.abs(2 * l - 1));
  if (d) h = max === r ? ((g - b) / d) % 6 : max === g ? (b - r) / d + 2 : (r - g) / d + 4;
  return [Math.round(h * 60 + 360) % 360, s];
}

function applyPalette(accent) {
  const [h, sat] = hexToHsl(accent || '#00838f');
  const s = Math.max(0.35, Math.min(0.8, sat));
  const dark = matchMedia('(prefers-color-scheme: dark)').matches;
  const c = (sat2, l) => `hsl(${h} ${Math.round(sat2 * 100)}% ${l}%)`;
  const n = (l) => `hsl(${h} 8% ${l}%)`;
  const t = (l) => `hsl(${(h + 60) % 360} ${Math.round(s * 45)}% ${l}%)`;
  const roles = dark ? {
    primary: c(s, 72), 'on-primary': c(s, 16), 'primary-container': c(s * 0.9, 28), 'on-primary-container': c(s, 90),
    'secondary-container': c(s * 0.35, 26), 'on-secondary-container': c(s * 0.4, 90), tertiary: t(78),
    surface: n(7), 'surface-low': n(10), 'surface-container': n(12), 'surface-high': n(16), 'surface-highest': n(20),
    'on-surface': n(91), 'on-surface-variant': n(72), outline: n(52), 'outline-variant': n(28),
    error: 'hsl(4 100% 80%)', 'on-error': 'hsl(4 80% 20%)', 'error-container': 'hsl(4 70% 26%)', 'on-error-container': 'hsl(4 100% 90%)',
  } : {
    primary: c(s, 32), 'on-primary': '#fff', 'primary-container': c(s, 88), 'on-primary-container': c(s, 12),
    'secondary-container': c(s * 0.4, 88), 'on-secondary-container': c(s * 0.4, 14), tertiary: t(38),
    surface: n(97), 'surface-low': n(95), 'surface-container': n(93), 'surface-high': n(91), 'surface-highest': n(88),
    'on-surface': n(11), 'on-surface-variant': n(32), outline: n(50), 'outline-variant': n(80),
    error: 'hsl(4 70% 42%)', 'on-error': '#fff', 'error-container': 'hsl(4 100% 92%)', 'on-error-container': 'hsl(4 80% 18%)',
  };
  for (const [k, v] of Object.entries(roles)) document.documentElement.style.setProperty(`--${k}`, v);
}

// ---------------------------------------------------------------------------------------------------------------
// Pieces

/** A wavy ring (Material 3 Expressive), with the level inside. */
function ring(label, b, { stale = false, sub = '' } = {}) {
  const level = b?.level ?? 0;
  const R = 34, cx = 42, cy = 42, waves = 12, amp = 1.8;
  const end = (level / 100) * Math.PI * 2;
  let d = '';
  const steps = 120;
  for (let i = 0; i <= steps; i++) {
    const a = (i / steps) * end;
    const r = R + amp * Math.sin(a * waves);
    const x = cx + r * Math.sin(a), y = cy - r * Math.cos(a);
    d += `${i ? 'L' : 'M'}${x.toFixed(2)} ${y.toFixed(2)}`;
  }
  const gap = 0.35; // a gap either side of the bar, like the Compose indicator
  const trackStart = end + gap, trackEnd = Math.PI * 2 - gap;
  const arc = (a0, a1) => {
    if (a1 <= a0) return '';
    const p = (a) => `${(cx + R * Math.sin(a)).toFixed(2)} ${(cy - R * Math.cos(a)).toFixed(2)}`;
    return `M${p(a0)} A${R} ${R} 0 ${a1 - a0 > Math.PI ? 1 : 0} 1 ${p(a1)}`;
  };
  const low = b && !b.charging && level <= 15;
  return `<div class="ring ${stale ? 'stale' : ''}" role="img" aria-label="${esc(b ? `${label} ${level}%${b.charging && !stale ? ', charging' : ''}${stale ? ', last seen' : ''}` : `${label} not connected`)}">
    <div class="dial"><svg viewBox="0 0 84 84" width="84" height="84">
      <path d="${level ? arc(trackStart, trackEnd) : arc(0.0001, Math.PI * 2 - 0.0001)}" fill="none" stroke="var(--surface-highest)" stroke-width="5" stroke-linecap="round"/>
      ${level ? `<path class="bar" d="${d}" fill="none" stroke="${low ? 'var(--error)' : 'var(--primary)'}" stroke-width="5" stroke-linecap="round"/>` : ''}
    </svg>
    <div class="value">${b?.charging && !stale ? icon('bolt', 16) : ''}${b ? `${level}<small>%</small>` : '–'}</div></div>
    <div class="label-l muted">${esc(label)}</div>${sub ? `<div class="sub">${esc(sub)}</div>` : ''}</div>`;
}

/** An original drawing of stem earbuds and their case (the same as Pixel Ear's BudsArt). */
function budsArt(left = true, right = true) {
  const bud = (x, angle, mirror, on) => {
    const s = mirror ? -1 : 1;
    return `<g transform="rotate(${angle} ${x} 34)" opacity="${on ? 1 : 0.35}">
      <rect x="${x - 5.5}" y="34" width="11" height="40" rx="5.5" fill="var(--surface-highest)" stroke="var(--outline)" stroke-width="1.2"/>
      <rect x="${x - 3}" y="38" width="6" height="14" rx="3" fill="var(--primary)" opacity=".55"/>
      <circle cx="${x + 2 * s}" cy="30" r="12" fill="var(--surface-highest)" stroke="var(--outline)" stroke-width="1.2"/>
      <path d="M${x + 2 * s + 6 * s} 21 Q${x + 2 * s + 18 * s} 20 ${x + 2 * s + 16 * s} 32 Q${x + 2 * s + 12 * s} 35 ${x + 2 * s + 8 * s} 32 Z" fill="var(--primary)"/>
      <circle cx="${x}" cy="70" r="2.2" fill="var(--primary)"/></g>`;
  };
  return `<svg viewBox="0 0 100 100" width="170" height="170" aria-hidden="true">
    <rect x="21" y="57" width="58" height="26" rx="10" fill="var(--surface-highest)" fill-opacity=".6" stroke="var(--outline)" stroke-width="1.2"/>
    <line x1="27" y1="67" x2="73" y2="67" stroke="var(--outline)" stroke-opacity=".5"/>
    ${bud(28, -14, false, left)}${bud(72, 14, true, right)}</svg>`;
}

const row = ({ ic, t, s = '', act = '', trailing = '', disabled = false, chev = true }) => {
  const tag = act ? 'button' : 'div';
  return `<${tag} class="row ${disabled ? 'disabled' : ''}" ${act ? `data-act="${act}"` : ''} ${disabled && act ? 'disabled' : ''}>
    ${ic ? `<span class="badge">${icon(ic, 22)}</span>` : ''}
    <span class="text"><div class="t">${esc(t)}</div>${s ? `<div class="s">${esc(s)}</div>` : ''}</span>
    ${trailing || (act && chev ? `<span class="chev">${icon('chevron')}</span>` : '')}</${tag}>`;
};

const sw = (on, act, disabled = false) => `<button class="switch" role="switch" aria-checked="${on ? 'true' : 'false'}" data-act="${act}" ${disabled ? 'disabled' : ''} aria-label="toggle"></button>`;
const switchRow = (ic, t, s, on, act) => row({ ic, t, s: S.connected ? s : 'Connect your earbuds to change this', trailing: sw(on, act, !S.connected), disabled: !S.connected, chev: false });
const choice = (opts, sel, act, { icons = null, compact = false, disabled = false } = {}) => `<div class="choice ${compact ? 'compact' : ''}" role="radiogroup">${opts.map(([v, l]) =>
  `<button role="radio" aria-checked="${v === sel}" data-act="${act}" data-v="${esc(v)}" ${disabled ? 'disabled' : ''}>${icons ? icon(icons[v], 22) : ''}<span>${esc(l)}</span></button>`).join('')}</div>`;
const chip = (on, label, act, v, disabled = false) => `<button class="chip" aria-pressed="${on ? 'true' : 'false'}" data-act="${act}" data-v="${esc(v)}" ${disabled ? 'disabled' : ''}>${esc(label)}</button>`;

function topbar(title) {
  return `<header class="topbar"><button class="icon-btn" data-act="home" aria-label="Back">${icon('back')}</button><h1 class="title-large">${esc(title)}</h1></header>`;
}

const shortName = (n) => (n || '').replace(/^Nothing /, '').replace(/^CMF /, '') || 'Pixel Ear';

// ---------------------------------------------------------------------------------------------------------------
// Home

function home() {
  const b = S.battery;
  if (b.case) lastCase = b.case;
  const caseShown = b.case ?? lastCase;
  const caseStale = !b.case;
  const status = S.connected ? 'Connected' : 'Not connected';
  const hero = `<section class="hero">
    <h1>${esc(S.connected ? shortName(S.name) : 'Pixel Ear')}</h1>
    <div class="body-m muted">${status}</div>
    <div class="art">${budsArt(!S.connected || !!b.left, !S.connected || !!b.right)}</div>
    ${S.connected ? `<div class="rings">${ring('Left', b.left)}${ring('Right', b.right)}${caps().ring === 'buds' ? ring('Case', caseShown, { stale: caseStale, sub: caseStale ? (caseShown ? 'Last seen · open the case' : 'Open the case to see it') : '' }) : ''}</div>` : `
      <p class="body-m muted message">Not connected. Take your earbuds out of the case, and connect them to this PC in Settings → Bluetooth &amp; devices. Close Nothing X or other earbud apps first.</p>
      <button class="btn tonal" data-act="bt-settings">${icon('bluetooth', 18)}Bluetooth settings</button>`}
  </section>`;
  if (!S.connected) {
    return `<div class="page ${back ? 'back' : ''}">${hero}<div class="group">${row({ ic: 'info', t: 'About Pixel Ear', s: 'Version, credits', act: 'go:about' })}</div></div>`;
  }
  const c = caps();
  const mode = S.noiseMode;
  const modes = [['off', 'Off'], ...(c.transparency ? [['transparency', 'Transparency']] : []), ['anc', 'Cancel noise']];
  const levels = [...(c.adaptive ? [['adaptive', 'Adaptive']] : []), ...c.strengths.slice().reverse().map((x) => [x, x[0].toUpperCase() + x.slice(1)])];
  const noise = `<section class="card">
    <div class="title-m">Noise control</div>
    ${choice(modes, mode, 'noise', { icons: { off: 'noiseOff', transparency: 'hearing', anc: 'noiseOn' } })}
    ${mode === 'anc' && levels.length ? `<div class="chips">${levels.map(([v, l]) => chip(S.ancStrength === v, l, 'anc', v)).join('')}</div>
      <div class="body-s muted">${S.ancStrength === 'adaptive' ? 'Adjusts to the noise around you.' : 'A fixed level of noise cancellation.'}</div>` : ''}
    ${c.personalSound && S.quick.personalSound !== null ? `<div class="group">${switchRow('person', 'Personal sound', 'Tuned to how you hear', S.quick.personalSound, 'qs:personalSound')}</div>` : ''}
  </section>`;
  const eqName = c.eq.presets.find((p) => p.id === S.eq.preset)?.label ?? 'Equaliser';
  const sound = [eqName, S.bass?.enabled ? 'Ultra Bass' : '', S.quick.spatial && S.quick.spatial !== 'off' ? 'Spatial audio' : ''].filter(Boolean).join(' · ');
  const conn = [S.quick.lowLatency ? 'Low lag on' : '', S.quick.inEar ? 'In-ear detection' : '', S.dual.enabled ? 'Dual connection' : ''].filter(Boolean).join(' · ') || 'Low lag, in-ear detection, dual connection';
  return `<div class="page ${back ? 'back' : ''}">${hero}${noise}
    <div class="group">
      ${row({ ic: 'eq', t: 'Sound', s: sound, act: 'go:sound' })}
      ${c.gestures ? row({ ic: 'touch', t: 'Controls', s: 'What pinches do', act: 'go:controls' }) : ''}
      ${c.ring ? row({ ic: 'campaign', t: 'Find my earbuds', s: 'Play a sound from either earbud', act: 'go:find' }) : ''}
      ${c.fitSeconds ? row({ ic: 'fit', t: 'Ear tip fit test', s: "Check you're wearing the right size", act: 'go:fit' }) : ''}
      ${row({ ic: 'bluetooth', t: 'Connection', s: conn, act: 'go:connection' })}
      ${row({ ic: 'info', t: 'About these earbuds', s: S.quick.firmware ? `Firmware ${S.quick.firmware}` : '', act: 'go:about' })}
    </div></div>`;
}

// ---------------------------------------------------------------------------------------------------------------
// Sound

function eqCurve(eq) {
  const W = 400, H = 120, mid = H / 2;
  const g = (f) => {
    const lf = Math.log(f);
    const sig = (c, w) => 1 / (1 + Math.exp(-(lf - Math.log(c)) / w));
    return eq.bass * (1 - sig(140, 0.35)) + eq.treble * sig(caps().eq.trebleHz || 3400, 0.35) + eq.mid * Math.exp(-((lf - Math.log(980)) ** 2) / (2 * 0.55 * 0.55));
  };
  let d = '';
  for (let i = 0; i <= 80; i++) {
    const f = 20 * Math.pow(1000, i / 80);
    d += `${i ? 'L' : 'M'}${((W * i) / 80).toFixed(1)} ${(mid - (g(f) / 7) * mid).toFixed(1)}`;
  }
  return `<svg viewBox="0 0 ${W} ${H}" width="100%" height="120" preserveAspectRatio="none" aria-hidden="true">
    <defs><linearGradient id="fill" x1="0" x2="0" y1="0" y2="1"><stop offset="0" stop-color="var(--primary)" stop-opacity=".25"/><stop offset="1" stop-color="var(--primary)" stop-opacity="0"/></linearGradient></defs>
    <line x1="0" y1="${mid}" x2="${W}" y2="${mid}" stroke="var(--outline-variant)"/>
    <path d="${d} L${W} ${H} L0 ${H} Z" fill="url(#fill)"/><path d="${d}" fill="none" stroke="var(--primary)" stroke-width="3" stroke-linecap="round" vector-effect="non-scaling-stroke"/></svg>`;
}

function slider(name, v, min, max, act, step = 1, label = null) {
  const p = ((v - min) / (max - min)) * 100;
  return `<div class="band"><span class="name">${esc(name)}</span>
    <input class="slider" type="range" min="${min}" max="${max}" step="${step}" value="${v}" style="--p:${p}%" data-slide="${act}" ${S.connected ? '' : 'disabled'} aria-label="${esc(name)}">
    <span class="db">${label ?? `${v > 0 ? '+' : ''}${v} dB`}</span></div>`;
}

function sound() {
  const c = caps();
  const custom = customDraft ?? S.eq.custom ?? { bass: 0, mid: 0, treble: 0 };
  const isCustom = S.eq.preset === c.eq.customId;
  const spatial = c.spatialModes ?? [];
  return `<div class="page">${topbar('Sound')}
    <section class="card"><div class="title-m">Equaliser</div>
      <div class="chips">${c.eq.presets.map((p) => chip(S.eq.preset === p.id, p.label, 'eq', p.id, !S.connected)).join('')}</div></section>
    ${c.eq.customId !== null ? `<section class="card">
      <div style="display:flex;align-items:center"><div style="flex:1"><div class="title-m">Custom</div>
        <div class="body-s muted">${isCustom ? 'Playing now' : 'Moving a slider switches to Custom'}</div></div>
        <button class="btn text" data-act="eq-reset" ${S.connected ? '' : 'disabled'}>Reset</button></div>
      ${eqCurve(custom)}
      ${slider('Bass', custom.bass, -6, 6, 'eq:bass')}${slider('Mid', custom.mid, -6, 6, 'eq:mid')}${slider('Treble', custom.treble, -6, 6, 'eq:treble')}
    </section>` : ''}
    ${c.bassSteps || spatial.length ? `<div class="group">
      ${c.bassSteps ? switchRow('speaker', 'Ultra Bass', 'Deeper, fuller bass', !!S.bass?.enabled, 'bass') : ''}
      ${c.bassSteps && S.bass?.enabled ? `<div class="row" style="flex-direction:column;align-items:stretch;gap:0">
        ${slider('Level', S.bass.level, c.bassLevels[0], c.bassLevels[c.bassLevels.length - 1], 'bass-level', 1, String(S.bass.level))}</div>` : ''}
      ${spatial.length === 2 ? switchRow('spatial', 'Spatial audio', 'Sound that seems to come from around you', S.quick.spatial && S.quick.spatial !== 'off', 'spatial-toggle') : ''}
    </div>` : ''}
    ${spatial.length > 2 ? `<section class="card"><div class="title-m">Spatial audio</div>${choice(spatial.map((m) => [m.key, m.label]), S.quick.spatial, 'spatial', { compact: true, disabled: !S.connected })}</section>` : ''}
  </div>`;
}

// ---------------------------------------------------------------------------------------------------------------
// Controls

function actionLabel(slot, code) {
  const g = caps().gestures;
  const cyc = g.noiseCycles[code];
  if (cyc) return `Noise control: ${[cyc.anc && 'Noise cancellation', cyc.transparency && 'Transparency', cyc.off && 'Off'].filter(Boolean).join(', ')}`;
  return slot.actions.find((a) => a.value === code)?.label ?? (code === undefined ? 'Not set' : `Action ${code}`);
}

function controls() {
  const g = caps().gestures;
  const sides = Object.keys(g.sides);
  if (!sides.includes(controlsSide)) controlsSide = 'left';
  const names = { left: 'Left', right: 'Right', case: 'Case' };
  const slots = g.slots.filter((s) => s.sides.includes(controlsSide));
  return `<div class="page">${topbar('Controls')}
    ${choice(sides.map((s) => [s, names[s]]), controlsSide, 'side', { compact: true })}
    <div class="group">${slots.map((s) => row({ ic: 'touch', t: s.label, s: actionLabel(s, S.gestures[controlsSide]?.[s.key]), act: `gesture:${s.key}`, disabled: !S.connected })).join('')}</div>
    <p class="note">${controlsSide === 'case' ? 'The button on the case. Talk (Super Mic) turns the case into a microphone for calls.' : 'A single pinch plays and pauses, and answers or ends calls. Pinch the flat part of the stem.'}</p>
  </div>`;
}

function openGestureSheet(key) {
  editing = { side: controlsSide, key };
  renderSheet();
}

function renderSheet() {
  if (!editing) { sheet.hidden = true; scrim.hidden = true; return; }
  const g = caps().gestures;
  const slot = g.slots.find((s) => s.key === editing.key);
  if (!slot) { editing = null; return renderSheet(); }
  const code = S.gestures[editing.side]?.[slot.key];
  const cyc = g.noiseCycles[code];
  const html = `<div class="handle"></div><h2>${esc(slot.label)}</h2>
    ${slot.actions.map((a) => {
      const on = a.value === 'noise' ? !!cyc : a.value === code;
      return `<div class="radio ${on ? 'on' : ''}" role="radio" aria-checked="${on}" tabindex="0" data-act="pick" data-v="${esc(a.value)}"><span class="dot"></span>${esc(a.label)}</div>`;
    }).join('')}
    ${cyc ? `<div class="label-l" style="margin-top:12px">Cycle through (pick two or three)</div>
      <div class="chips" style="margin-top:8px">${[['anc', 'Noise cancellation'], ['transparency', 'Transparency'], ['off', 'Off']].map(([k, l]) => chip(cyc[k], l, 'cycle', k)).join('')}</div>` : ''}`;
  if (sheet.innerHTML !== html) sheet.innerHTML = html;
  sheet.hidden = false; scrim.hidden = false;
}

// ---------------------------------------------------------------------------------------------------------------
// Find, fit test, connection, about

function find() {
  const card = (name, side) => {
    const ringing = S.quick.ringing === side || S.quick.ringing === 'all';
    const present = !!S.battery[side];
    return `<div class="find ${ringing ? 'ringing' : ''}">
      <div class="big">${ringing ? '<div class="loading big"></div>' : icon('campaign', 48)}</div>
      <h3>${name}</h3><div class="body-s muted">${!present ? 'Not in range' : ringing ? 'Playing a sound' : 'Ready'}</div>
      <button class="btn ${ringing ? 'danger' : 'filled'}" style="margin-top:12px" data-act="ring" data-v="${side}" ${S.connected && present ? '' : 'disabled'}>${icon(ringing ? 'stop' : 'play', 18)}${ringing ? 'Stop' : 'Play'}</button></div>`;
  };
  return `<div class="page">${topbar('Find my earbuds')}
    <div class="warn">${icon('warning')}<span>Take your earbuds out first: the sound is loud.</span></div>
    <div class="pair">${card('Left', 'left')}${card('Right', 'right')}</div>
    <p class="note">Only earbuds that are out of the case and connected can play a sound.</p></div>`;
}

function fit() {
  const f = S.fit;
  const label = { good: 'Good seal', poor: 'Try another ear tip size', error: "Couldn't measure" };
  const res = (name, r) => `<div class="result ${r === 'good' ? 'good' : 'bad'}">${icon(r === 'good' ? 'check' : 'error', 56)}<div class="label">${name}</div><div class="body-s muted">${label[r] ?? '–'}</div></div>`;
  let body;
  if (f?.running) body = `<div class="loading big"></div><div style="font-size:22px">Listening…</div>
      <div class="body-m muted">Keep still and quiet for about ${caps().fitSeconds} seconds.</div><button class="btn outlined" data-act="fit-stop">Cancel</button>`;
  else if (f?.left || f?.right) body = `<div class="results">${res('Left', f.left)}${res('Right', f.right)}</div>
      <div class="body-m muted">${f.left === 'good' && f.right === 'good' ? 'Both ear tips fit well.' : "Try a different ear tip size on the side that didn't seal, then test again."}</div>
      <button class="btn tonal" data-act="fit-start" ${S.connected ? '' : 'disabled'}>Test again</button>`;
  else body = `<span style="color:var(--primary)">${icon('hearing', 72)}</span>
      <div style="font-size:16px;line-height:24px">Put both earbuds in and press Start. A short sound plays while your earbuds check how well each ear tip seals.</div>
      <button class="btn filled" data-act="fit-start" ${S.connected && S.battery.left && S.battery.right ? '' : 'disabled'}>Start</button>`;
  return `<div class="page">${topbar('Ear tip fit test')}<section class="card center" style="padding:24px">${body}</section>
    <p class="note">A good seal gives the best bass and noise cancellation. Your earbuds came with ear tips in three sizes.</p></div>`;
}

function connection() {
  const c = caps();
  const devs = S.dual.devices ?? [];
  return `<div class="page">${topbar('Connection')}
    <div class="group">
      ${c.lowLatency ? switchRow('speed', 'Low lag mode', 'Less delay for games and video; uses a little more battery', !!S.quick.lowLatency, 'qs:lowLatency') : ''}
      ${c.inEar ? switchRow('hearing', 'In-ear detection', 'Pause when you take an earbud out, play when you put it back', !!S.quick.inEar, 'qs:inEar') : ''}
      ${c.dualConnection ? switchRow('devices', 'Dual connection', 'Stay connected to two devices at once', !!S.dual.enabled, 'dual') : ''}
    </div>
    ${S.dual.enabled && devs.length ? `<div class="group-title">Devices</div><div class="group">${devs.map((d) => row({
      ic: d.isSelf ? 'laptop' : 'phone', t: d.name || d.mac, s: `${d.isConnected ? 'Connected' : 'Not connected'}${d.isSelf ? ' · this PC' : ''}`,
      trailing: sw(d.isConnected, `dualdev:${d.mac}`, !S.connected || d.isSelf || S.dual.busyMac), chev: false })).join('')}</div>` : ''}
    ${c.dualRestarts ? '<p class="note">Switching dual connection restarts these earbuds.</p>' : ''}</div>`;
}

function about() {
  return `<div class="page">${topbar('About')}
    ${S.connected ? `<div class="group-title">These earbuds</div><div class="group">
      ${row({ ic: 'info', t: 'Model', s: S.name })}
      ${row({ ic: 'memory', t: 'Firmware', s: S.quick.firmware ?? '–' })}
      ${row({ ic: 'tag', t: 'Serial number', s: S.serial ?? '–' })}
      ${row({ ic: 'update', t: 'Firmware updates', s: "Pixel Ear shows the firmware version but doesn't install updates. Update your earbuds with Nothing X on your phone." })}
    </div>` : ''}
    <div class="group-title">Pixel Ear for Windows</div><div class="group">
      ${row({ ic: 'info', t: 'Version', s: info.appVersion })}
      ${row({ ic: 'open', t: 'Source code', s: 'github.com/supchris86/pixel-ear (GPL-3.0)', act: 'url:https://github.com/supchris86/pixel-ear' })}
      ${row({ ic: 'open', t: 'Built on Nothing X for Mac and Windows', s: 'by Yash Raut (MIT): its Bluetooth and earbud code', act: 'url:https://github.com/yashraut362/nothing-x-mac' })}
    </div>
    <p class="note">Pixel Ear is an independent app. It isn't made by or affiliated with Nothing Technology or Google. The earbuds' protocol was worked out by the community: radiance-project (ear-web), DaanHessen (earctl), maniacx (BudsLink) and Yash Raut (Nothing X for Mac and Windows).</p></div>`;
}

// ---------------------------------------------------------------------------------------------------------------
// Drawing and actions

const PAGES = { home, sound, controls, find, fit, connection, about };

// The earbuds send a burst of updates when they connect (battery, noise, EQ, controls…). Redraw at most once a
// frame, and only when something on screen actually changed, so the page doesn't flicker.
let frame = 0;
let drawn = '';
function render() {
  if (frame) return;
  frame = requestAnimationFrame(() => { frame = 0; draw(false); });
}

function draw(entering) {
  if (dragging) return;
  if (page !== 'home' && !S.connected && page !== 'about') page = 'home';
  if (page === 'controls' && !caps().gestures) page = 'home';
  let html = PAGES[page]();
  if (entering) html = html.replace('class="page', `class="page enter${back ? ' back' : ''}`);
  if (html !== drawn) {
    const top = app.scrollTop;
    const focused = document.activeElement?.dataset?.act;
    app.innerHTML = html;
    drawn = html;
    app.scrollTop = entering ? 0 : top;
    // Keep keyboard focus on the same control after a redraw.
    if (focused && !entering) app.querySelector(`[data-act="${CSS.escape(focused)}"]`)?.focus({ preventScroll: true });
  }
  back = false;
  renderSheet();
}

function go(p) {
  back = p === 'home';
  page = p;
  editing = null;
  customDraft = null;
  draw(true);
}

function scheduleCustom() {
  clearTimeout(customTimer);
  customTimer = setTimeout(() => { device.setCustomEq(customDraft); }, 250);
}

document.addEventListener('click', (e) => {
  if (e.target === scrim) { editing = null; return renderSheet(); }
  const el = e.target.closest('[data-act]');
  if (!el || el.disabled) return;
  const [act, arg] = el.dataset.act.split(/:(.*)/s);
  const v = el.dataset.v;
  switch (act) {
    case 'home': return go('home');
    case 'go': return go(arg);
    case 'url': return nx.openUrl(arg);
    case 'bt-settings': return nx.openUrl('ms-settings:bluetooth');
    case 'noise': return device.setNoiseMode(v);
    case 'anc': return device.setAncStrength(v);
    case 'qs': return device.setQuickToggle(arg, !S.quick[arg]);
    case 'eq': return device.setEqPreset(Number(v));
    case 'eq-reset': customDraft = { bass: 0, mid: 0, treble: 0 }; device.setCustomEq(customDraft); drawn = ''; return render();
    case 'bass': return device.setBass({ enabled: !S.bass?.enabled });
    case 'spatial': return device.setSpatialAudio(v);
    case 'spatial-toggle': {
      const on = caps().spatialModes.find((m) => m.key !== 'off');
      return device.setSpatialAudio(S.quick.spatial && S.quick.spatial !== 'off' ? 'off' : on?.key);
    }
    case 'side': controlsSide = v; return render();
    case 'gesture': return openGestureSheet(arg);
    case 'pick': {
      const value = v === 'noise' ? 'noise' : Number(v);
      device.setGesture(editing.side, editing.key, value);
      if (value !== 'noise') editing = null;
      return renderSheet();
    }
    case 'cycle': {
      const cur = caps().gestures.noiseCycles[S.gestures[editing.side]?.[editing.key]];
      if (!cur) return;
      const next = { ...cur, [v]: !cur[v] };
      if (Object.values(next).filter(Boolean).length < 2) return;
      return device.setGestureNoiseCycle(editing.side, editing.key, next);
    }
    case 'ring': {
      const on = !(S.quick.ringing === v || S.quick.ringing === 'all');
      return device.ring(v, on);
    }
    case 'fit-start': return device.startFitTest();
    case 'fit-stop': return device.stopFitTest();
    case 'dual': return device.setDualConnection(!S.dual.enabled);
    case 'dualdev': {
      const d = S.dual.devices.find((x) => x.mac === arg);
      return d && device.setDualDeviceConnected(arg, !d.isConnected);
    }
    default: return undefined;
  }
});

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') { if (editing) { editing = null; renderSheet(); } else if (page !== 'home') go('home'); }
  if ((e.key === 'Enter' || e.key === ' ') && e.target.matches('[role="radio"].radio')) { e.preventDefault(); e.target.click(); }
});

document.addEventListener('input', (e) => {
  const el = e.target;
  if (!el.dataset.slide) return;
  dragging = true;
  const v = Number(el.value);
  el.style.setProperty('--p', `${((v - el.min) / (el.max - el.min)) * 100}%`);
  const [kind, band] = el.dataset.slide.split(':');
  if (kind === 'eq') {
    customDraft = { ...(customDraft ?? S.eq.custom ?? { bass: 0, mid: 0, treble: 0 }), [band]: v };
    el.nextElementSibling.textContent = `${v > 0 ? '+' : ''}${v} dB`;
    const curve = el.closest('.card').querySelector('svg');
    if (curve) curve.outerHTML = eqCurve(customDraft);
    scheduleCustom();
  } else if (kind === 'bass-level') {
    el.nextElementSibling.textContent = String(v);
  }
});

document.addEventListener('change', (e) => {
  const el = e.target;
  if (!el.dataset.slide) return;
  dragging = false;
  if (el.dataset.slide === 'bass-level') device.setBass({ level: Number(el.value) });
  drawn = '';
  render();
});

matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => applyPalette(info.accent));

device.on('change', (state) => { S = state; if (!S.connected) customDraft = null; render(); });

(async () => {
  applyPalette('#00838f');
  info = await nx.init();
  applyPalette(info.accent);
  const start = new URLSearchParams(location.search).get('page');
  if (start && PAGES[start]) page = start;
  S = device.getState();
  draw(false);
  // Screenshots: ?sheet=<gesture slot> opens that gesture's sheet.
  const sh = new URLSearchParams(location.search).get('sheet');
  if (sh && nx.demo) { openGestureSheet(sh); }
})();
