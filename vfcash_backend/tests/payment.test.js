'use strict';

const { test, before, after } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { createApp } = require('../src/server');

// Minimal valid 1x1 PNG (magic bytes pass real server image inspection)
const VALID_PNG_BASE64 =
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==';

let app;
let baseUrl;
let tmpDir;
let adminToken;
let playerToken;
let playerId;

async function req(method, urlPath, { body, headers = {} } = {}) {
  const opts = { method, headers: { ...headers } };
  if (body !== undefined) {
    opts.headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }
  const res = await fetch(baseUrl + urlPath, opts);
  const json = await res.json().catch(() => ({}));
  return { status: res.status, json };
}

before(async () => {
  process.env.ADMIN_PASSWORD = 'StrongTestPassword!2026';
  tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), 'nun-vfcash-'));
  app = createApp({
    dbPath: path.join(tmpDir, 'test.sqlite'),
    uploadsDir: path.join(tmpDir, 'uploads')
  });
  await new Promise((resolve) => app.server.listen(0, '127.0.0.1', resolve));
  const addr = app.server.address();
  baseUrl = `http://127.0.0.1:${addr.port}`;

  // Admin login
  const login = await req('POST', '/api/admin/login', {
    body: { password: 'StrongTestPassword!2026' }
  });
  assert.equal(login.status, 200);
  adminToken = login.json.token;

  // Player session
  const session = await req('POST', '/api/player/session', {
    body: { displayName: 'أحمد' }
  });
  assert.equal(session.status, 201);
  playerToken = session.json.playerToken;
  playerId = session.json.playerId;
});

after(async () => {
  await new Promise((resolve) => app.server.close(resolve));
  app.db.close();
  fs.rmSync(tmpDir, { recursive: true, force: true });
});

test('1. Successful purchase flow + double-approve protection', async () => {
  const catalog = await req('GET', '/api/store/catalog');
  assert.equal(catalog.status, 200);
  assert.equal(catalog.json.walletNumber, '01026525610');
  assert.equal(catalog.json.packages.length, 10);
  assert.ok(catalog.json.packages.some((p) => p.id === 'pack_50'));
  assert.ok(catalog.json.packages.some((p) => p.id === 'pack_3850'));
  assert.ok(catalog.json.packages.some((p) => p.id === 'pack_28000'));

  // Create order for 1200 coins = 100 EGP
  const created = await req('POST', '/api/orders', {
    headers: { 'X-Player-Token': playerToken },
    body: { packageId: 'pack_1200' }
  });
  assert.equal(created.status, 201);
  assert.equal(created.json.order.coins, 1200);
  assert.equal(created.json.order.amountEgp, 100);
  assert.equal(created.json.order.status, 'AWAITING_PAYMENT');
  const orderId = created.json.order.id;

  // Submit proof with valid receipt PNG
  const submitted = await req('POST', `/api/orders/${orderId}/submit`, {
    headers: { 'X-Player-Token': playerToken },
    body: {
      senderPhone: '01012345678',
      txRef: 'VFC99887766',
      receiptBase64: VALID_PNG_BASE64
    }
  });
  assert.equal(submitted.status, 200);
  assert.equal(submitted.json.order.status, 'PENDING_REVIEW');

  // Balance MUST still be 0 before admin approves (receipt alone is NOT proof!)
  const meBefore = await req('GET', '/api/player/me', {
    headers: { 'X-Player-Token': playerToken }
  });
  assert.equal(meBefore.json.coinBalance, 0);

  // Concurrent double-approve simulation: ONLY ONE must credit coins
  const [a1, a2] = await Promise.all([
    req('POST', `/api/admin/orders/${orderId}/approve`, {
      headers: { Authorization: `Bearer ${adminToken}` }
    }),
    req('POST', `/api/admin/orders/${orderId}/approve`, {
      headers: { Authorization: `Bearer ${adminToken}` }
    })
  ]);
  const statuses = [a1.status, a2.status].sort();
  assert.deepEqual(statuses, [200, 409]);

  // Verify player received EXACTLY 1200 coins and a notification
  const meAfter = await req('GET', '/api/player/me', {
    headers: { 'X-Player-Token': playerToken }
  });
  assert.equal(meAfter.json.coinBalance, 1200);
  assert.ok(meAfter.json.notifications.some((n) => n.coinsDelta === 1200));
});

test('2. Duplicate transaction reference is rejected (409)', async () => {
  const created = await req('POST', '/api/orders', {
    headers: { 'X-Player-Token': playerToken },
    body: { packageId: 'pack_100' }
  });
  assert.equal(created.status, 201);

  const dupSubmit = await req('POST', `/api/orders/${created.json.order.id}/submit`, {
    headers: { 'X-Player-Token': playerToken },
    body: {
      senderPhone: '01012345678',
      txRef: 'vfc99887766', // lowercase duplicate of approved tx!
      receiptBase64: VALID_PNG_BASE64
    }
  });
  assert.equal(dupSubmit.status, 409);
});

test('3. Rejected order records reason and adds zero coins', async () => {
  const created = await req('POST', '/api/orders', {
    headers: { 'X-Player-Token': playerToken },
    body: { packageId: 'pack_550' }
  });
  const orderId = created.json.order.id;

  const submitted = await req('POST', `/api/orders/${orderId}/submit`, {
    headers: { 'X-Player-Token': playerToken },
    body: {
      senderPhone: '01198765432',
      txRef: 'VFC11223344',
      receiptBase64: VALID_PNG_BASE64
    }
  });
  assert.equal(submitted.status, 200);

  const rejected = await req('POST', `/api/admin/orders/${orderId}/reject`, {
    headers: { Authorization: `Bearer ${adminToken}` },
    body: { reason: 'لم يصل التحويل إلى المحفظة' }
  });
  assert.equal(rejected.status, 200);

  const me = await req('GET', '/api/player/me', {
    headers: { 'X-Player-Token': playerToken }
  });
  assert.equal(me.json.coinBalance, 1200); // unchanged!
  assert.ok(me.json.notifications.some((n) => n.bodyAr.includes('لم يصل التحويل')));
});

test('4. Client balance/price tamper attempts are ignored and blocked', async () => {
  // Direct balance tamper route blocked
  const tamperRoute = await req('POST', '/api/player/add-coins', {
    headers: { 'X-Player-Token': playerToken },
    body: { coins: 999999 }
  });
  assert.equal(tamperRoute.status, 403);

  // Spoofed coins/price inside create order ignored; server reads pack_100 = 100 coins / 10 EGP
  const spoofed = await req('POST', '/api/orders', {
    headers: { 'X-Player-Token': playerToken },
    body: { packageId: 'pack_100', coins: 999999, priceEgp: 1, status: 'APPROVED' }
  });
  assert.equal(spoofed.status, 201);
  assert.equal(spoofed.json.order.coins, 100);
  assert.equal(spoofed.json.order.amountEgp, 10);
  assert.equal(spoofed.json.order.status, 'AWAITING_PAYMENT');
});

test('5. Fake non-image receipt file & PIN/OTP submission are rejected', async () => {
  const created = await req('POST', '/api/orders', {
    headers: { 'X-Player-Token': playerToken },
    body: { packageId: 'pack_100' }
  });
  const orderId = created.json.order.id;

  const pinAttempt = await req('POST', `/api/orders/${orderId}/submit`, {
    headers: { 'X-Player-Token': playerToken },
    body: {
      senderPhone: '01012345678',
      txRef: 'VFC55667788',
      pin: '1234',
      receiptBase64: VALID_PNG_BASE64
    }
  });
  assert.equal(pinAttempt.status, 400);

  const fakeScript = Buffer.from('<script>alert("xss")</script>fake_png_content_here').toString('base64');
  const badFile = await req('POST', `/api/orders/${orderId}/submit`, {
    headers: { 'X-Player-Token': playerToken },
    body: {
      senderPhone: '01012345678',
      txRef: 'VFC55667788',
      receiptBase64: fakeScript
    }
  });
  assert.equal(badFile.status, 400);
});

test('6. Daily/monthly stats & audit log record admin actions', async () => {
  const stats = await req('GET', '/api/admin/stats', {
    headers: { Authorization: `Bearer ${adminToken}` }
  });
  assert.equal(stats.status, 200);
  assert.equal(stats.json.daily.revenueEgp, 100);
  assert.equal(stats.json.daily.coins, 1200);
  assert.equal(stats.json.rejected, 1);

  const audit = await req('GET', '/api/admin/audit', {
    headers: { Authorization: `Bearer ${adminToken}` }
  });
  assert.equal(audit.status, 200);
  const actions = audit.json.logs.map((l) => l.action);
  assert.ok(actions.includes('ORDER_APPROVED'));
  assert.ok(actions.includes('ORDER_REJECTED'));
  assert.ok(actions.includes('DUPLICATE_TX_REF_BLOCKED'));
  assert.ok(actions.includes('TAMPER_ATTEMPT_BALANCE'));
});

test('7. Admin can create, update, hide, and delete a coin package', async () => {
  const created = await req('POST', '/api/admin/packages', {
    headers: { Authorization: `Bearer ${adminToken}` },
    body: {
      titleAr: 'حزمة رمضان الخاصة',
      coins: 1800,
      priceEgp: 140,
      badgeAr: 'عرض مؤقت',
      sortOrder: 99
    }
  });
  assert.equal(created.status, 201);
  const pkgId = created.json.package.id;
  assert.equal(created.json.package.coins, 1800);
  assert.equal(created.json.package.priceEgp, 140);

  const catWithNew = await req('GET', '/api/store/catalog');
  assert.equal(catWithNew.json.packages.length, 11);
  assert.ok(catWithNew.json.packages.some((p) => p.id === pkgId));

  // Hide package via PUT and verify players no longer see it
  const hidden = await req('PUT', `/api/admin/packages/${pkgId}`, {
    headers: { Authorization: `Bearer ${adminToken}` },
    body: {
      titleAr: 'حزمة رمضان المحدثة',
      coins: 1900,
      priceEgp: 140,
      badgeAr: 'مخفية',
      active: false
    }
  });
  assert.equal(hidden.status, 200);
  assert.equal(hidden.json.package.active, false);

  const catAfterHide = await req('GET', '/api/store/catalog');
  assert.equal(catAfterHide.json.packages.length, 10);

  // Delete package
  const deleted = await req('DELETE', `/api/admin/packages/${pkgId}`, {
    headers: { Authorization: `Bearer ${adminToken}` }
  });
  assert.equal(deleted.status, 200);

  const audit = await req('GET', '/api/admin/audit', {
    headers: { Authorization: `Bearer ${adminToken}` }
  });
  const actions = audit.json.logs.map((l) => l.action);
  assert.ok(actions.includes('PACKAGE_CREATED'));
  assert.ok(actions.includes('PACKAGE_UPDATED'));
  assert.ok(actions.includes('PACKAGE_DELETED'));
});
