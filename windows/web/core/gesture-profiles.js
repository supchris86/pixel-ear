// Gesture layouts per model family: which gestures each bud has and the
// actions each gesture can be set to. Codes are what the earbuds use.
// Referenced from ear-web (CMF Buds 2 Plus / CMF Buds 2 / CMF Buds Pro 2 pages).

// "Noise Control" is one choice in the UI but several codes on the wire,
// depending on which modes tap and hold cycles through.
const NOISE_CONTROL = 'noise';

// [noise cancellation, transparency, off] -> code (at least two must be on).
// Pixel Ear: 20 and 21 follow ear-web's gestures_common.js (20 = ANC + Off, 21 = Transparency + Off), which
// BudsLink agrees with; the original table had them swapped.
const NOISE_CYCLE_CODES = [
  { code: 10, cycle: { anc: true, transparency: true, off: true } },
  { code: 20, cycle: { anc: true, transparency: false, off: true } },
  { code: 21, cycle: { anc: false, transparency: true, off: true } },
  { code: 22, cycle: { anc: true, transparency: true, off: false } },
];
const DEFAULT_NOISE_CODE = 22;

const isNoiseCode = (code) => NOISE_CYCLE_CODES.some((n) => n.code === code);
function noiseCodeForCycle(cycle) {
  return NOISE_CYCLE_CODES.find((n) => n.cycle.anc === Boolean(cycle.anc)
    && n.cycle.transparency === Boolean(cycle.transparency)
    && n.cycle.off === Boolean(cycle.off))?.code ?? null;
}

// Pixel Ear: Nothing Ear (3) and Ear (3a) pinch controls, from Nothing X's own model list (ear_white_list.json),
// the same as Pixel Ear on Android. A slot with `sides` only exists on those sides (the Ear (3) case button).
const PINCH = (extraHold) => [
  { key: 'double', label: 'Double pinch', type: 2, sides: ['left', 'right'],
    actions: [[9, 'Skip forward'], [8, 'Skip back'], [11, 'Voice assistant']] },
  { key: 'triple', label: 'Triple pinch', type: 3, sides: ['left', 'right'],
    actions: [[9, 'Skip forward'], [8, 'Skip back'], [11, 'Voice assistant'], [1, 'No action']] },
  { key: 'hold', label: 'Pinch and hold', type: 7, sides: ['left', 'right'],
    actions: [[NOISE_CONTROL, 'Noise control'], ...extraHold, [18, 'Volume up'], [19, 'Volume down'], [11, 'Voice assistant'], [29, 'Mic on / off'], [1, 'No action']] },
  { key: 'doubleHold', label: 'Double pinch and hold', type: 9, sides: ['left', 'right'],
    actions: [[NOISE_CONTROL, 'Noise control'], ...extraHold, [18, 'Volume up'], [19, 'Volume down'], [11, 'Voice assistant'], [1, 'No action']] },
];

const PROFILES = {
  ear3: {
    sides: { left: 2, right: 3, case: 4 },
    slots: [
      ...PINCH([]),
      { key: 'caseHold', label: 'Hold the case button', type: 7, sides: ['case'],
        actions: [[11, 'Voice assistant'], [29, 'Talk (Super Mic)'], [1, 'No action']] },
    ],
  },
  ear3a: {
    sides: { left: 2, right: 3 },
    slots: [
      ...PINCH([[37, 'Record (Nothing phones)']]),
      { key: 'both', label: 'Pinch both earbuds', type: 11, sides: ['left'],
        actions: [[37, 'Record (Nothing phones)'], [1, 'No action']] },
    ],
  },
  // Tap gestures on each bud (left = device 2, right = device 3).
  cmfTap: {
    sides: { left: 2, right: 3 },
    slots: [
      {
        key: 'doubleTap', label: 'Double Tap', type: 2,
        actions: [[2, 'Play/Pause'], [8, 'Skip Back'], [9, 'Skip Forward'], [11, 'Voice Assistant'], [1, 'Off']],
      },
      {
        key: 'tripleTap', label: 'Triple Tap', type: 3,
        actions: [[8, 'Skip Back'], [9, 'Skip Forward'], [11, 'Voice Assistant'], [1, 'Off']],
      },
      {
        key: 'tapHold', label: 'Tap and Hold', type: 7,
        actions: [[NOISE_CONTROL, 'Noise Control'], [11, 'Voice Assistant'], [1, 'Off']],
      },
      {
        key: 'doubleTapHold', label: 'Double Tap and Hold', type: 9,
        actions: [[18, 'Volume Up'], [19, 'Volume Down'], [11, 'Voice Assistant'], [1, 'Off']],
      },
    ],
  },
};

// -> { sides, slots: [{ key, label, type, actions: [{ value, label }] }], noiseCycles } or null
// noiseCycles maps each noise cycle code to { anc, transparency, off } for the UI.
function gestureCapabilities(profileName) {
  const profile = PROFILES[profileName];
  if (!profile) return null;
  return {
    sides: profile.sides,
    noiseCycles: Object.fromEntries(NOISE_CYCLE_CODES.map(({ code, cycle }) => [code, cycle])),
    slots: profile.slots.map((s) => ({
      key: s.key,
      label: s.label,
      type: s.type,
      sides: s.sides ?? Object.keys(profile.sides),
      actions: s.actions.map(([value, label]) => ({ value, label })),
    })),
  };
}

export {
  NOISE_CONTROL,
  DEFAULT_NOISE_CODE,
  isNoiseCode,
  noiseCodeForCycle,
  gestureCapabilities,
};
