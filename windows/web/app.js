// Pixel Ear for Windows: the screens, the same as Pixel Ear on Android (ui/*.kt there).
//
// Everything is drawn from the earbuds' state (core/nothing-device.js) on each change. Buttons carry
// data-act="…"; one click handler runs them.

import { nx } from './platform/nx.js';
import { icon } from './ui-icons.js';
import { morph } from './morph.js';
import { qrcode } from './core/qrcode.js';
import { eqLink, parseEqLink, NAME_MAX } from './core/eq-share.js';
import { SHORTCUTS, shortcutLabel, PROFILE_FIELDS } from './core/pc-features.js';

const app = document.getElementById('app');
const sheet = document.getElementById('sheet');
const scrim = document.getElementById('sheet-scrim');
const device = nx.device;
const pc = nx.pc;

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
let dialog = null; // the sheet when it isn't a gesture: { kind: 'save' | 'import' | 'share' | 'rename', id?, error? }
let profileDraft = null; // the app profile being edited
let profileError = null;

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

function topbar(title, backTo = 'home') {
  return `<header class="topbar"><button class="icon-btn" data-act="${backTo === 'home' ? 'home' : `go:${backTo}`}" aria-label="Back">${icon('back')}</button><h1 class="title-large">${esc(title)}</h1></header>`;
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
    return `<div class="page ${back ? 'back' : ''}">${hero}<div class="group">${pcRow()}${row({ ic: 'info', t: 'About Pixel Ear', s: 'Version, credits', act: 'go:about' })}</div></div>`;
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
      ${pcRow()}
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
    ${c.eq.customId !== null ? myEq() : ''}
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
  if (dialog && !editing) {
    const html = dialogHtml();
    if (!html) { dialog = null; return renderSheet(); }
    const first = sheet.hidden || sheet.dataset.kind !== dialog.kind;
    morph(sheet, html);
    sheet.dataset.kind = dialog.kind;
    sheet.hidden = false; scrim.hidden = false;
    if (first) sheet.querySelector('input')?.focus();
    return;
  }
  delete sheet.dataset.kind;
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
  morph(sheet, html);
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
      ${row({ ic: 'open', t: 'Ideas from Nothing X for Windows', s: 'by Raatul (MIT): shortcuts, app profiles, stereo lock', act: 'url:https://github.com/itsraatul/nothing-x-windows' })}
    </div>
    <p class="note">Pixel Ear is an independent app. It isn't made by or affiliated with Nothing Technology or Google. The earbuds' protocol was worked out by the community: radiance-project (ear-web), DaanHessen (earctl), maniacx (BudsLink) and Yash Raut (Nothing X for Mac and Windows).</p></div>`;
}

// ---------------------------------------------------------------------------------------------------------------
// My EQ: saved custom EQs, shared as a link or QR code

function myEq() {
  const lib = pc.library;
  const playing = S.eq.savedId;
  const sel = lib.find((p) => p.id === playing);
  return `<section class="card">
    <div class="title-m">My EQ</div>
    <div class="body-s muted">${lib.length ? 'Your saved custom EQs. Share one with a link or a QR code.' : 'Save your custom EQ to come back to it, or add one someone shared with you.'}</div>
    ${lib.length ? `<div class="chips">${lib.map((p) => chip(playing === p.id, p.name, 'eq-saved', p.id, !S.connected)).join('')}</div>` : ''}
    <div class="actions">
      <button class="btn tonal" data-act="eq-save" ${S.connected ? '' : 'disabled'}>${icon('add', 18)}Save current</button>
      <button class="btn text" data-act="eq-import">${icon('link', 18)}Add from a link</button>
    </div>
    ${sel ? `<div class="actions"><span class="body-s muted" style="flex:1">${esc(sel.name)} · ${['bass', 'mid', 'treble'].map((b) => `${b[0].toUpperCase()}${b.slice(1)} ${sel.gains[b] > 0 ? '+' : ''}${sel.gains[b]}`).join(', ')}</span>
      <button class="icon-btn" data-act="eq-share" data-v="${esc(sel.id)}" aria-label="Share">${icon('share', 20)}</button>
      <button class="icon-btn" data-act="eq-rename" data-v="${esc(sel.id)}" aria-label="Rename">${icon('edit', 20)}</button>
      <button class="icon-btn" data-act="eq-delete" data-v="${esc(sel.id)}" aria-label="Delete">${icon('delete', 20)}</button></div>` : ''}
  </section>`;
}

function qrSvg(text) {
  const qr = qrcode(0, 'M');
  qr.addData(text);
  qr.make();
  const n = qr.getModuleCount(), q = 2;
  let d = '';
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) if (qr.isDark(y, x)) d += `M${x + q} ${y + q}h1v1h-1z`;
  return `<svg class="qr" viewBox="0 0 ${n + 2 * q} ${n + 2 * q}" width="220" height="220" shape-rendering="crispEdges" role="img" aria-label="QR code">
    <rect width="100%" height="100%" fill="#fff"/><path d="${d}" fill="#000"/></svg>`;
}

function dialogHtml() {
  const d = dialog;
  const err = d.error ? `<p class="field-error">${esc(d.error)}</p>` : '';
  if (d.kind === 'save' || d.kind === 'rename') {
    const p = d.kind === 'rename' ? pc.library.find((x) => x.id === d.id) : null;
    return `<div class="handle"></div><h2>${d.kind === 'save' ? 'Save this EQ' : 'Rename'}</h2>
      <input class="field" id="dlg-name" maxlength="${NAME_MAX}" placeholder="Name, like Night drive" value="${esc(d.value ?? p?.name ?? '')}" autocomplete="off">
      ${err}<div class="actions end"><button class="btn text" data-act="dlg-close">Cancel</button><button class="btn filled" data-act="dlg-ok">Save</button></div>`;
  }
  if (d.kind === 'import') {
    return `<div class="handle"></div><h2>Add a shared EQ</h2>
      <p class="body-m muted">Paste a Pixel Ear EQ link (it starts with pixelear://eq). On Android, Pixel Ear shares these from Sound → My EQ.</p>
      <input class="field" id="dlg-link" placeholder="pixelear://eq?…" value="${esc(d.value ?? '')}" autocomplete="off">
      ${err}<div class="actions end"><button class="btn text" data-act="dlg-paste">${icon('paste', 18)}Paste</button><button class="btn text" data-act="dlg-close">Cancel</button><button class="btn filled" data-act="dlg-ok">Add</button></div>`;
  }
  if (d.kind === 'share') {
    const p = pc.library.find((x) => x.id === d.id);
    if (!p) return '';
    const link = eqLink(p);
    return `<div class="handle"></div><h2>Share ${esc(p.name)}</h2>
      <p class="body-m muted">Scan this with your phone's camera or in Pixel Ear on Android, or send the link to someone with Pixel Ear.</p>
      <div class="center" style="padding:8px 0 4px">${qrSvg(link)}</div>
      <div class="link-box">${esc(link)}</div>
      ${d.copied ? '<p class="body-s muted" style="text-align:center">Link copied</p>' : ''}
      <div class="actions end"><button class="btn text" data-act="dlg-close">Done</button><button class="btn filled" data-act="dlg-copy" data-v="${esc(link)}">${icon('link', 18)}Copy link</button></div>`;
  }
  return '';
}

function dialogOk() {
  const d = dialog;
  try {
    if (d.kind === 'save') {
      const name = document.getElementById('dlg-name').value;
      const gains = customDraft ?? S.eq.custom ?? { bass: 0, mid: 0, treble: 0 };
      const preset = pc.saveEq(name, gains);
      device.applySavedEq(preset.id, preset.gains);
    } else if (d.kind === 'rename') {
      pc.renameEq(d.id, document.getElementById('dlg-name').value);
    } else if (d.kind === 'import') {
      const shared = parseEqLink(document.getElementById('dlg-link').value);
      if (!shared) throw new Error("That isn't a Pixel Ear EQ link.");
      const preset = pc.importEq(shared);
      if (S.connected) device.applySavedEq(preset.id, preset.gains);
    }
    dialog = null;
  } catch (err) {
    const input = document.getElementById(d.kind === 'import' ? 'dlg-link' : 'dlg-name');
    dialog = { ...d, value: input?.value ?? '', error: err.message };
  }
  renderSheet();
  render();
}

// ---------------------------------------------------------------------------------------------------------------
// This PC: keyboard shortcuts, app profiles, stereo lock

function pcRow() {
  const parts = [pc.settings.shortcuts.enabled ? 'Shortcuts on' : '', pc.rules.length ? `${pc.rules.length} app profile${pc.rules.length === 1 ? '' : 's'}` : '', pc.settings.stereoLock ? 'Stereo lock' : ''].filter(Boolean);
  return row({ ic: 'laptop', t: 'This PC', s: parts.join(' · ') || 'Keyboard shortcuts, app profiles, stereo sound', act: 'go:pc' });
}

const LETTERS = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ'.split('');
const NOISE_NAMES = { off: 'Off', transparency: 'Transparency', anc: 'Cancel noise' };

function eqName(v) {
  if (v === 'keep' || v === undefined) return null;
  if (typeof v === 'string' && v.startsWith('saved:')) return pc.library.find((p) => p.id === v.slice(6))?.name ?? 'A saved EQ';
  return caps().eq.presets.find((p) => p.id === v)?.label ?? 'EQ';
}

function ruleSummary(r) {
  const parts = [];
  if (r.noise !== 'keep') parts.push(NOISE_NAMES[r.noise] ?? r.noise);
  const e = eqName(r.eq); if (e) parts.push(e);
  if (r.lowLatency !== 'keep') parts.push(r.lowLatency ? 'Low lag on' : 'Low lag off');
  if (r.bass !== 'keep') parts.push(r.bass ? 'Ultra Bass on' : 'Ultra Bass off');
  return parts.join(' · ') || 'Changes nothing yet';
}

function pcPage() {
  const sc = pc.settings.shortcuts;
  const active = pc.activeRule();
  const statusText = (id) => ({ taken: 'Another app already uses this shortcut. Pick another letter.', off: 'Off' })[pc.shortcutStatus[id]] ?? '';
  const c = caps();
  const usable = (id) => !S.connected || id === 'noise' || (id === 'lowLatency' && c.lowLatency) || (id === 'bass' && c.bassSteps);
  return `<div class="page">${topbar('This PC')}
    <div class="group-title">Keyboard shortcuts</div>
    <div class="group">
      ${row({ ic: 'keyboard', t: 'Keyboard shortcuts', s: 'Work in any app, even with Pixel Ear closed to the tray', trailing: sw(sc.enabled, 'sc-toggle'), chev: false })}
      ${sc.enabled ? SHORTCUTS.filter((x) => usable(x.id)).map((x) => row({ t: x.label, s: statusText(x.id) || (sc.keys[x.id] ? shortcutLabel(sc.keys[x.id]) : 'No shortcut'),
        trailing: `<label class="keypick">Ctrl + Alt + <select data-pick="sc:${x.id}" aria-label="${esc(x.label)} key"><option value="">–</option>${LETTERS.map((l) => `<option ${sc.keys[x.id] === l ? 'selected' : ''}>${l}</option>`).join('')}</select></label>`, chev: false })).join('') : ''}
    </div>
    <div class="group-title">App profiles</div>
    <div class="group">
      ${row({ ic: 'apps', t: 'App profiles', s: active ? `${active.exe} is in front: its profile is on` : 'Change settings by themselves while an app is in front', trailing: sw(pc.settings.profiles.enabled, 'pf-toggle'), chev: false })}
      ${pc.settings.profiles.enabled ? row({ t: 'Go back afterwards', s: 'Put settings back when you leave the app (unless you changed them yourself)', trailing: sw(pc.settings.profiles.restore, 'pf-restore'), chev: false }) : ''}
      ${pc.rules.map((r) => row({ ic: 'apps', t: r.exe, s: (active?.id === r.id ? 'On now · ' : '') + ruleSummary(r), act: `pf-edit:${r.id}` })).join('')}
      ${row({ ic: 'add', t: 'Add an app profile', s: 'For example: low lag for a game, Ultra Bass for Spotify', act: 'pf-new' })}
    </div>
    <div class="group-title">Sound on this PC</div>
    <div class="group">
      ${row({ ic: 'speaker', t: 'Keep stereo sound', s: S.connected ? (pc.stereoError ?? "Stops Windows switching the earbuds to low-quality headset sound when an app opens the microphone. The earbuds' microphone won't work on this PC while this is on.") : 'Connect your earbuds to change this',
        trailing: sw(pc.settings.stereoLock, 'stereo', !S.connected), disabled: !S.connected, chev: false })}
    </div>
    <p class="note">Shortcuts and app profiles only change the earbuds while they're connected to this PC.</p></div>`;
}

function profilePage() {
  const d = profileDraft;
  if (!d) { page = 'pc'; return pcPage(); }
  const c = caps();
  const recent = pc.settings.recentApps.filter((a) => !pc.rules.some((r) => r.exe.toLowerCase() === a.toLowerCase() && r.id !== d.id));
  const keepOr = (field, opts) => choice([['keep', 'Leave'], ...opts], String(d[field]), `pf-set:${field}`, { compact: true });
  const eqOpts = [['keep', 'Leave'], ...c.eq.presets.map((p) => [String(p.id), p.label]), ...pc.library.map((p) => [`saved:${p.id}`, p.name])];
  return `<div class="page">${topbar(d.id ? 'Edit app profile' : 'New app profile', 'pc')}
    <section class="card"><div class="title-m">App</div>
      <input class="field" id="pf-exe" placeholder="Program file, like Spotify.exe" value="${esc(d.exe)}" autocomplete="off" spellcheck="false">
      ${recent.length ? `<div class="body-s muted">Recently in front</div><div class="chips">${recent.map((a) => chip(d.exe.toLowerCase() === a.toLowerCase(), a, 'pf-app', a)).join('')}</div>` : '<div class="body-s muted">Open the app, then come back here: it will be listed. Or find its file name in Task Manager → Details.</div>'}
      ${profileError ? `<p class="field-error">${esc(profileError)}</p>` : ''}
    </section>
    <section class="card"><div class="title-m">Noise control</div>${keepOr('noise', [['off', 'Off'], ...(c.transparency ? [['transparency', 'Transparency']] : []), ['anc', 'Cancel noise']])}</section>
    ${c.eq.presets.length ? `<section class="card"><div class="title-m">Equaliser</div><div class="chips">${eqOpts.map(([v, l]) => chip(String(d.eq) === v, l, 'pf-eq', v)).join('')}</div></section>` : ''}
    ${c.lowLatency || !S.connected ? `<section class="card"><div class="title-m">Low lag mode</div>${keepOr('lowLatency', [['true', 'On'], ['false', 'Off']])}</section>` : ''}
    ${c.bassSteps ? `<section class="card"><div class="title-m">Ultra Bass</div>${keepOr('bass', [['true', 'On'], ['false', 'Off']])}</section>` : ''}
    <div class="actions end" style="padding:0 16px">
      ${d.id ? `<button class="btn text danger-text" data-act="pf-delete">${icon('delete', 18)}Delete</button>` : ''}
      <span style="flex:1"></span>
      <button class="btn text" data-act="go:pc">Cancel</button><button class="btn filled" data-act="pf-save">Save</button>
    </div></div>`;
}

function editProfile(rule) {
  profileError = null;
  const base = { id: null, exe: pc.foreground ?? '' };
  for (const f of PROFILE_FIELDS) base[f] = 'keep';
  profileDraft = rule ? { ...rule } : base;
  if (!rule && pc.rules.some((r) => r.exe.toLowerCase() === profileDraft.exe.toLowerCase())) profileDraft.exe = '';
  go('profile');
}

// ---------------------------------------------------------------------------------------------------------------
// Drawing and actions

const PAGES = { home, sound, controls, find, fit, connection, about, pc: pcPage, profile: profilePage };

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
  if (page !== 'home' && !S.connected && !['about', 'pc', 'profile'].includes(page)) page = 'home';
  if (page === 'controls' && !caps().gestures) page = 'home';
  let html = PAGES[page]();
  if (entering) html = html.replace('class="page', `class="page enter${back ? ' back' : ''}`);
  if (html !== drawn) {
    // A new page is drawn fresh (with its slide-in); updates on the same page are patched in place, so switches,
    // buttons and rings animate instead of being redrawn.
    if (entering) { app.innerHTML = html; app.scrollTop = 0; } else morph(app, html);
    drawn = html;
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
  if (e.target === scrim) { editing = null; dialog = null; return renderSheet(); }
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
    case 'eq-saved': {
      const p = pc.library.find((x) => x.id === v);
      if (p) { customDraft = null; device.applySavedEq(p.id, p.gains); }
      return undefined;
    }
    case 'eq-save': dialog = { kind: 'save' }; return renderSheet();
    case 'eq-import': dialog = { kind: 'import' }; return renderSheet();
    case 'eq-share': dialog = { kind: 'share', id: v }; return renderSheet();
    case 'eq-rename': dialog = { kind: 'rename', id: v }; return renderSheet();
    case 'eq-delete': pc.deleteEq(v); return render();
    case 'dlg-close': dialog = null; return renderSheet();
    case 'dlg-ok': return dialogOk();
    case 'dlg-copy': navigator.clipboard?.writeText(v).then(() => { dialog = { ...dialog, copied: true }; renderSheet(); }).catch(() => {}); return undefined;
    case 'dlg-paste': navigator.clipboard?.readText().then((t) => { const i = document.getElementById('dlg-link'); if (i) i.value = t.trim(); }).catch(() => {}); return undefined;
    case 'sc-toggle': pc.setShortcutsEnabled(!pc.settings.shortcuts.enabled); return render();
    case 'pf-toggle': pc.setProfilesEnabled(!pc.settings.profiles.enabled); return render();
    case 'pf-restore': pc.setRestore(!pc.settings.profiles.restore); return render();
    case 'stereo': pc.setStereoLock(!pc.settings.stereoLock); return render();
    case 'pf-new': return editProfile(null);
    case 'pf-edit': return editProfile(pc.rules.find((r) => r.id === arg));
    case 'pf-app': profileDraft.exe = v; drawn = ''; return render();
    case 'pf-set': {
      profileDraft.exe = document.getElementById('pf-exe')?.value ?? profileDraft.exe;
      profileDraft[arg] = v === 'keep' ? 'keep' : v === 'true' ? true : v === 'false' ? false : v;
      return render();
    }
    case 'pf-eq': {
      profileDraft.exe = document.getElementById('pf-exe')?.value ?? profileDraft.exe;
      profileDraft.eq = v === 'keep' || v.startsWith('saved:') ? v : Number(v);
      return render();
    }
    case 'pf-save': {
      profileDraft.exe = document.getElementById('pf-exe')?.value ?? profileDraft.exe;
      try { pc.saveRule(profileDraft); profileDraft = null; return go('pc'); } catch (err) { profileError = err.message; drawn = ''; return render(); }
    }
    case 'pf-delete': pc.deleteRule(profileDraft.id); profileDraft = null; return go('pc');
    default: return undefined;
  }
});

document.addEventListener('keydown', (e) => {
  if (e.key === 'Escape') { if (editing || dialog) { editing = null; dialog = null; renderSheet(); } else if (page !== 'home') go(page === 'profile' ? 'pc' : 'home'); }
  if (e.key === 'Enter' && dialog && e.target.matches('#sheet input')) { e.preventDefault(); dialogOk(); }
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
  if (el.dataset.pick?.startsWith('sc:')) { pc.setShortcutKey(el.dataset.pick.slice(3), el.value); return; }
  if (!el.dataset.slide) return;
  dragging = false;
  if (el.dataset.slide === 'bass-level') device.setBass({ level: Number(el.value) });
  drawn = '';
  render();
});

matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => applyPalette(info.accent));

device.on('change', (state) => { S = state; if (!S.connected) customDraft = null; render(); });
pc.on('change', () => render());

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
