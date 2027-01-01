import test from 'node:test';
import assert from 'node:assert/strict';
import {
  classifyConnectionQuality,
  computeAdaptivePlan,
  decodePairingUri,
  encodePairingUri,
  isValidPairingCode,
  resolveTransportOrder,
} from './protocol';

test('validates 6-digit pairing codes strictly', () => {
  assert.equal(isValidPairingCode('482910'), true);
  assert.equal(isValidPairingCode('12345'), false);
  assert.equal(isValidPairingCode('12345a'), false);
  assert.equal(isValidPairingCode(' 990011 '), true);
});

test('encodes and decodes QR pairing URI round-trip', () => {
  const payload = {
    host: '192.168.49.1',
    port: 45880,
    code: '654321',
    token: 'a1b2c3d4e5f6a7b8c9d0e1f2',
    name: 'Pixel 9 Camera',
    transport: 'wifi_direct' as const,
  };
  const uri = encodePairingUri(payload);
  assert.ok(uri.startsWith('gbzspy://pair?'));
  assert.deepEqual(decodePairingUri(uri), payload);
});

test('rejects invalid pairing URIs', () => {
  assert.equal(decodePairingUri('https://evil.example/pair?code=123456'), null);
  assert.equal(decodePairingUri('gbzspy://pair?host=192.168.1.2&code=99&token=short'), null);
});

test('adaptive stream plan scales down under battery saver, low bandwidth, and high latency', () => {
  const full = computeAdaptivePlan('high', 30, { batterySavingMode: false, lowBandwidthMode: false });
  assert.equal(full.width, 1920);
  assert.equal(full.targetFps, 30);

  const constrained = computeAdaptivePlan('high', 30, {
    batterySavingMode: true,
    lowBandwidthMode: true,
    measuredLatencyMs: 40,
  });
  assert.equal(constrained.width, 1280);
  assert.equal(constrained.targetFps, 24);
  assert.ok(constrained.targetBitrateKbps < full.targetBitrateKbps);

  const degraded = computeAdaptivePlan('high', 30, {
    batterySavingMode: false,
    lowBandwidthMode: false,
    measuredLatencyMs: 190,
  });
  assert.equal(degraded.width, 640);
  assert.equal(degraded.targetFps, 18);
  assert.equal(degraded.qualityTier, '480p Resilient');
});

test('classifies connection quality accurately', () => {
  assert.equal(classifyConnectionQuality(false, 20, 30), 'Offline');
  assert.equal(classifyConnectionQuality(true, 28, 30), 'Excellent');
  assert.equal(classifyConnectionQuality(true, 72, 24), 'Good');
  assert.equal(classifyConnectionQuality(true, 130, 20), 'Fair');
  assert.equal(classifyConnectionQuality(true, 260, 12), 'Poor');
});

test('resolves wireless transport priority and fallback', () => {
  const fallback = resolveTransportOrder('wifi_direct', {
    wifi_direct: false,
    local_wifi: true,
    ble_assist: true,
  });
  assert.equal(fallback.selected, 'local_wifi');
  assert.match(fallback.reason, /Falling back to Local Wi-Fi/);

  const none = resolveTransportOrder('wifi_direct', {
    wifi_direct: false,
    local_wifi: false,
    ble_assist: false,
  });
  assert.equal(none.selected, null);
});
