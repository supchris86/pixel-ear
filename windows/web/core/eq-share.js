// Sharing a custom EQ between Pixel Ear apps: a short link that also works as a QR code.
//
//   pixelear://eq?n=Night%20drive&b=4&m=-1&t=2
//
// n is the name (up to 32 characters), b/m/t are bass, mid and treble in dB (-6 to 6, in half-dB steps: Android's
// sliders move by 0.5 dB). Pixel Ear on Android opens
// these links (scan the code with the phone's camera or from Pixel Ear), and Pixel Ear for Windows reads them when
// pasted. The same format is in app/src/main/java/com/williamsfyi/pixelear/EqShare.kt.

const BANDS = { b: 'bass', m: 'mid', t: 'treble' };
const half = (v) => Math.round(Number(v) * 2) / 2;
export const NAME_MAX = 32;

export function eqLink({ name, gains }) {
  const q = new URLSearchParams({ n: String(name).slice(0, NAME_MAX) });
  for (const [k, band] of Object.entries(BANDS)) q.set(k, String(half(gains[band])));
  return `pixelear://eq?${q.toString().replace(/\+/g, '%20')}`;
}

/** The first Pixel Ear EQ link in some text (a pasted message, a scanned code), as { name, gains }, or null. */
export function parseEqLink(text) {
  const m = /pixelear:\/\/eq\?([^\s"'<>]+)/i.exec(String(text ?? ''));
  if (!m) return null;
  const q = new URLSearchParams(m[1]);
  const name = (q.get('n') ?? '').trim().slice(0, NAME_MAX);
  const gains = {};
  for (const [k, band] of Object.entries(BANDS)) {
    const raw = q.get(k);
    if (raw === null || !/^-?\d+(\.\d+)?$/.test(raw)) return null;
    const v = half(raw);
    if (v < -6 || v > 6) return null;
    gains[band] = v;
  }
  return { name: name || 'Shared EQ', gains };
}
