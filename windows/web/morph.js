// Updates the page in place instead of replacing it, so elements stay the same and their CSS transitions (the
// switch thumb sliding, a button's corners morphing) play out smoothly. A small DOM diff: same tag at the same place
// is updated (attributes, text, children); anything else is replaced.

export function morph(target, html) {
  const next = document.createElement(target.tagName);
  next.innerHTML = html;
  patchChildren(target, next);
}

function patchChildren(from, to) {
  const a = Array.from(from.childNodes);
  const b = Array.from(to.childNodes);
  for (let i = 0; i < b.length; i++) {
    const want = b[i];
    const have = a[i];
    if (!have) { from.appendChild(want.cloneNode(true)); continue; }
    if (!sameKind(have, want)) { from.replaceChild(want.cloneNode(true), have); continue; }
    if (want.nodeType === Node.TEXT_NODE || want.nodeType === Node.COMMENT_NODE) {
      if (have.nodeValue !== want.nodeValue) have.nodeValue = want.nodeValue;
      continue;
    }
    patchAttributes(have, want);
    patchChildren(have, want);
    // A list's shown choice follows its selected option (it doesn't when only the attribute changes).
    if (have.tagName === 'SELECT') {
      const chosen = want.querySelector('option[selected]');
      const value = chosen ? (chosen.getAttribute('value') ?? chosen.textContent) : (want.querySelector('option')?.getAttribute('value') ?? '');
      if (have.value !== value) have.value = value;
    }
  }
  for (let i = a.length - 1; i >= b.length; i--) from.removeChild(a[i]);
}

function sameKind(x, y) {
  if (x.nodeType !== y.nodeType) return false;
  if (x.nodeType !== Node.ELEMENT_NODE) return true;
  // A different button (different action) at the same place is a different element.
  return x.tagName === y.tagName && x.getAttribute('data-act') === y.getAttribute('data-act');
}

function patchAttributes(el, want) {
  for (const { name } of Array.from(el.attributes)) if (!want.hasAttribute(name)) el.removeAttribute(name);
  for (const { name, value } of Array.from(want.attributes)) if (el.getAttribute(name) !== value) el.setAttribute(name, value);
  // Form controls keep their live value unless it really changed.
  if (el.tagName === 'INPUT' && want.hasAttribute('value') && el.value !== want.getAttribute('value')) el.value = want.getAttribute('value');
}
