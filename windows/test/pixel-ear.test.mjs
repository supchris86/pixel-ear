// Pixel Ear additions to the earbud core: Ear (3) / (3a) controls, the corrected noise cycles, fit test, serial.
import assert from 'node:assert/strict';
import test from 'node:test';
import { Emitter } from '../web/core/emitter.js';
import { capabilitiesForName } from '../web/core/models.js';
import { NothingDevice } from '../web/core/nothing-device.js';
import { encodeFrame, FrameParser } from '../web/core/protocol.js';
import { noiseCodeForCycle } from '../web/core/gesture-profiles.js';

class FakeBridge extends Emitter {
  constructor() { super(); this.sent = []; this.parser = new FrameParser(); }
  start() {} stop() {}
  write(bytes) { for (const f of this.parser.push(bytes)) this.sent.push(f); }
}
const hex = (s) => s.match(/../g).map((b) => parseInt(b, 16));

test('Ear (3) has pinch controls on both buds and the case button', () => {
  const c = capabilitiesForName('Nothing Ear (3)');
  assert.deepEqual(c.gestures.sides, { left: 2, right: 3, case: 4 });
  assert.equal(c.fitSeconds, 10);
  assert.deepEqual(c.gestures.slots.find((s) => s.key === 'caseHold').sides, ['case']);
  const a = capabilitiesForName('Nothing Ear (3a)');
  assert.equal(a.fitSeconds, 9);
  assert.ok(a.gestures.slots.some((s) => s.key === 'both' && s.type === 11));
});

test('noise cycle codes follow ear-web', () => {
  assert.equal(noiseCodeForCycle({ anc: true, transparency: true, off: false }), 22);
  assert.equal(noiseCodeForCycle({ anc: true, transparency: false, off: true }), 20);
  assert.equal(noiseCodeForCycle({ anc: false, transparency: true, off: true }), 21);
});

test('reads Ear (3) default controls, runs the fit test and reads the serial', async () => {
  const bridge = new FakeBridge();
  const d = new NothingDevice(bridge);
  await d.start();
  bridge.emit('connected', { name: 'Nothing Ear (3)', address: 'AA' });
  const send = (cmd, payload) => bridge.emit('data', encodeFrame(cmd, payload, 1));
  send(0x4018, hex('0902010209030102090201030803010308020107160301071602010901030109010401070B'));
  const s = d.getState();
  assert.equal(s.gestures.left.double, 9);
  assert.equal(s.gestures.right.hold, 22);
  assert.equal(s.gestures.case.caseHold, 11);

  d.startFitTest();
  assert.equal(d.getState().fit.running, true);
  assert.ok(bridge.sent.some((f) => f.command === 0xf014));
  send(0xe00d, [0, 1]);
  assert.deepEqual(d.getState().fit, { running: false, left: 'good', right: 'poor' });

  send(0x4006, [0, ...new TextEncoder().encode('1,2,x\n1,4,SH1023500000001\n')]);
  assert.equal(d.getState().serial, 'SH1023500000001');

  d.setGesture('case', 'caseHold', 29);
  const g = bridge.sent.filter((f) => f.command === 0xf003).pop();
  assert.deepEqual(Array.from(g.payload), [1, 4, 1, 7, 29]);
  d.stop();
});
