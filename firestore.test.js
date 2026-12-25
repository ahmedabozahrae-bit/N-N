const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds
} = require('@firebase/rules-unit-testing');
const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const ALICE_UID = 'alice_uid_001';
const BOB_UID = 'bob_uid_002';
const ADMIN_UID = 'admin_uid_003';
const ADMIN_EMAIL = 'ahmed.abozahrae@gmail.com';

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085').split(':');
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowSafe() {
  return new Date(Date.now() - 1500);
}

function adminDb() {
  return testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true
  }).firestore();
}

function spoofedAdminDb() {
  return testEnv.authenticatedContext('hacker_999', {
    email: ADMIN_EMAIL,
    email_verified: false
  }).firestore();
}

async function seedCatalog() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('store_config').doc('main').set({
      walletNumber: '01026525610',
      orderTtlMinutes: 30,
      noticeAr: 'التأكيد يتم يدوياً بعد وصول التحويل للمحفظة.',
      updatedAt: nowSafe()
    });
    await db.collection('coin_packages').doc('pack_1200').set({
      titleAr: 'الحزمة الذهبية',
      coins: 1200,
      priceEgp: 100,
      badgeAr: 'الأكثر شراءً',
      sortOrder: 5,
      active: true,
      updatedAt: nowSafe()
    });
  });
}

before(async () => {
  const rules = fs.readFileSync('./firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort
    }
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test('1. Unauthenticated users cannot read or write store/orders/wallets', async () => {
  await seedCatalog();
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection('coin_packages').get());
  await assertFails(db.collection('orders').get());
  await assertFails(db.collection('players').doc(ALICE_UID).get());
});

test('2. Spoofed unverified admin email is rejected', async () => {
  const db = spoofedAdminDb();
  await assertFails(
    db.collection('store_config').doc('main').set({
      walletNumber: '01099999999',
      orderTtlMinutes: 30,
      noticeAr: 'اختراق',
      updatedAt: nowSafe()
    })
  );
  await assertFails(db.collection('audit_logs').get());
});

test('3. Player wallet balance cannot be spoofed or self-credited', async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowSafe();

  // Creating wallet with non-zero balance fails
  await assertFails(
    alice.collection('players').doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: 'أحمد',
      coinBalance: 5000,
      blocked: false,
      blockReason: '',
      createdAt: ts,
      updatedAt: ts
    })
  );

  // Creating wallet with 0 balance succeeds
  await assertSucceeds(
    alice.collection('players').doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: 'أحمد',
      coinBalance: 0,
      blocked: false,
      blockReason: '',
      createdAt: ts,
      updatedAt: ts
    })
  );

  // Self-increasing balance fails
  await assertFails(
    alice.collection('players').doc(ALICE_UID).update({
      coinBalance: 9999,
      updatedAt: nowSafe()
    })
  );

  // Updating displayName succeeds
  await assertSucceeds(
    alice.collection('players').doc(ALICE_UID).update({
      displayName: 'أحمد النون',
      updatedAt: nowSafe()
    })
  );
});

test('4. Order creation enforces server-authoritative package price and coins', async () => {
  await seedCatalog();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = nowSafe();

  // Tampered priceEgp / coins rejected
  await assertFails(
    alice.collection('orders').doc('ord_bad_price').set({
      userId: ALICE_UID,
      playerName: 'أحمد',
      orderCode: 'NUN-AAAA-BBBB',
      packageId: 'pack_1200',
      packageTitleAr: 'الحزمة الذهبية',
      coins: 99999,
      amountEgp: 1,
      walletNumber: '01026525610',
      status: 'AWAITING_PAYMENT',
      senderPhone: '',
      txRef: '',
      txRefNorm: '',
      hasReceipt: false,
      rejectReason: '',
      expiresAtMs: Date.now() + 1800000,
      createdAt: ts,
      updatedAt: ts
    })
  );

  // Attempting to create pre-approved order rejected
  await assertFails(
    alice.collection('orders').doc('ord_bad_status').set({
      userId: ALICE_UID,
      playerName: 'أحمد',
      orderCode: 'NUN-AAAA-CCCC',
      packageId: 'pack_1200',
      packageTitleAr: 'الحزمة الذهبية',
      coins: 1200,
      amountEgp: 100,
      walletNumber: '01026525610',
      status: 'APPROVED',
      senderPhone: '',
      txRef: '',
      txRefNorm: '',
      hasReceipt: false,
      rejectReason: '',
      expiresAtMs: Date.now() + 1800000,
      createdAt: ts,
      updatedAt: ts
    })
  );

  // Valid authoritative order succeeds
  await assertSucceeds(
    alice.collection('orders').doc('ord_ok_1').set({
      userId: ALICE_UID,
      playerName: 'أحمد',
      orderCode: 'NUN-1234-5678',
      packageId: 'pack_1200',
      packageTitleAr: 'الحزمة الذهبية',
      coins: 1200,
      amountEgp: 100,
      walletNumber: '01026525610',
      status: 'AWAITING_PAYMENT',
      senderPhone: '',
      txRef: '',
      txRefNorm: '',
      hasReceipt: false,
      rejectReason: '',
      expiresAtMs: Date.now() + 1800000,
      createdAt: ts,
      updatedAt: ts
    })
  );
});

test('5. Proof submission locks txRef atomically, isolates receipts, and prevents duplicate reuse or self-approve', async () => {
  await seedCatalog();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const adm = adminDb();
  const ts = nowSafe();

  await assertSucceeds(
    alice.collection('players').doc(ALICE_UID).set({
      userId: ALICE_UID, displayName: 'أحمد', coinBalance: 0, blocked: false, blockReason: '', createdAt: ts, updatedAt: ts
    })
  );
  await assertSucceeds(
    alice.collection('orders').doc('ord_proof_1').set({
      userId: ALICE_UID, playerName: 'أحمد', orderCode: 'NUN-1111-2222',
      packageId: 'pack_1200', packageTitleAr: 'الحزمة الذهبية', coins: 1200, amountEgp: 100,
      walletNumber: '01026525610', status: 'AWAITING_PAYMENT', senderPhone: '', txRef: '',
      txRefNorm: '', hasReceipt: false, rejectReason: '', expiresAtMs: Date.now() + 1800000,
      createdAt: ts, updatedAt: ts
    })
  );

  // Atomic proof batch succeeds
  const batch = alice.batch();
  batch.set(alice.collection('used_tx_refs').doc('VFC99887766'), {
    userId: ALICE_UID, orderId: 'ord_proof_1', createdAt: nowSafe()
  });
  batch.set(alice.collection('order_receipts').doc('ord_proof_1'), {
    userId: ALICE_UID, orderId: 'ord_proof_1',
    imageBase64: 'A'.repeat(120), mimeType: 'image/jpeg', createdAt: nowSafe()
  });
  batch.update(alice.collection('orders').doc('ord_proof_1'), {
    senderPhone: '01012345678', txRef: 'VFC99887766', txRefNorm: 'VFC99887766',
    hasReceipt: true, status: 'PENDING_REVIEW', updatedAt: nowSafe()
  });
  await assertSucceeds(batch.commit());

  // Bob cannot read Alice's order or receipt
  await assertFails(bob.collection('orders').doc('ord_proof_1').get());
  await assertFails(bob.collection('order_receipts').doc('ord_proof_1').get());
  // Unfiltered orders list denied for Alice
  await assertFails(alice.collection('orders').get());
  // Filtered own orders list succeeds
  await assertSucceeds(alice.collection('orders').where('userId', '==', ALICE_UID).get());

  // Duplicate txRef reuse fails
  await assertFails(
    bob.collection('used_tx_refs').doc('VFC99887766').set({
      userId: BOB_UID, orderId: 'ord_other', createdAt: nowSafe()
    })
  );

  // Alice cannot self-approve
  await assertFails(
    alice.collection('orders').doc('ord_proof_1').update({
      status: 'APPROVED', updatedAt: nowSafe()
    })
  );

  // Verified Admin approves once, credits wallet, notifies player, and logs audit
  const approveBatch = adm.batch();
  approveBatch.update(adm.collection('orders').doc('ord_proof_1'), {
    status: 'APPROVED', updatedAt: nowSafe()
  });
  approveBatch.update(adm.collection('players').doc(ALICE_UID), {
    coinBalance: 1200, updatedAt: nowSafe()
  });
  approveBatch.set(adm.collection('users').doc(ALICE_UID).collection('notifications').doc('ntf_1'), {
    titleAr: 'تم شحن عملاتك بنجاح!',
    bodyAr: 'تمت إضافة 1200 عملة لرصيدك.',
    coinsDelta: 1200, orderId: 'ord_proof_1', seen: false, createdAt: nowSafe()
  });
  approveBatch.set(adm.collection('audit_logs').doc('log_1'), {
    actorEmail: ADMIN_EMAIL, action: 'ORDER_APPROVED', targetId: 'ord_proof_1',
    details: 'Approved 1200 coins / 100 EGP', createdAt: nowSafe()
  });
  await assertSucceeds(approveBatch.commit());

  // Double-approve fails because status is no longer PENDING_REVIEW
  await assertFails(
    adm.collection('orders').doc('ord_proof_1').update({
      status: 'APPROVED', updatedAt: nowSafe()
    })
  );

  // Alice reads notification and marks seen
  await assertSucceeds(
    alice.collection('users').doc(ALICE_UID).collection('notifications').get()
  );
  await assertSucceeds(
    alice.collection('users').doc(ALICE_UID).collection('notifications').doc('ntf_1').update({
      seen: true
    })
  );
});
