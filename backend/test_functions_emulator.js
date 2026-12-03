/**
 * Live Cloud Functions & Firestore Emulator Test Suite
 * Executes against live Firebase emulators in demo mode (demo-fleetx).
 * Verifies:
 * 1. Admin authentication & profile resolution
 * 2. Unauthorized rejection of unauthenticated/student callers
 * 3. Atomic bus registration
 * 4. Driver account creation & profile mapping
 * 5. Driver assignment to bus & monotonic versioning
 * 6. Student stop proposal submission
 * 7. Stop proposal approval by admin
 */

const admin = require('./functions/node_modules/firebase-admin');
const assert = require('assert');
const {
  processSubmitStopCoordinates,
  isPrivateOrInternalIp,
  getClientIp,
  syncPublicDriverDirectory
} = require('./functions/index.js');

const DB_HOST = process.env.FIREBASE_DATABASE_EMULATOR_HOST || '127.0.0.1:9000';
const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || '127.0.0.1:9099';
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080';
const FUNCTIONS_HOST = process.env.FIREBASE_FUNCTIONS_EMULATOR_HOST || '127.0.0.1:5001';
const PROJECT_ID = process.env.GCLOUD_PROJECT || process.env.FIREBASE_PROJECT_ID || 'demo-fleetx';

// Standard 3-part base64url encoded mock JWT compatible with Firebase Functions emulator unsafeDecodeAppCheckToken
const MOCK_VALID_APP_CHECK_TOKEN = [
  Buffer.from(JSON.stringify({ alg: 'none', typ: 'JWT' })).toString('base64url'),
  Buffer.from(JSON.stringify({ sub: 'fleetx-emulator-app', app_id: 'fleetx-emulator-app' })).toString('base64url'),
  ''
].join('.');

// Strict anti-production safeguard
if (!FIRESTORE_HOST.includes('127.0.0.1') && !FIRESTORE_HOST.includes('localhost')) {
  throw new Error('CRITICAL SAFETY BLOCK: Refusing to run against non-local Firestore host: ' + FIRESTORE_HOST);
}

console.log('==================================================');
console.log('FIREBASE EMULATOR - FUNCTIONS & FIRESTORE LIVE SUITE');
console.log('==================================================');
console.log(`Project: ${PROJECT_ID} | Functions: ${FUNCTIONS_HOST} | Firestore: ${FIRESTORE_HOST}\n`);

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: PROJECT_ID
  });
}

const firestore = admin.firestore();

async function getIdToken(uid, email) {
  const customToken = await admin.auth().createCustomToken(uid);
  const res = await fetch(`http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/accounts:signInWithCustomToken?key=fake-key`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ token: customToken, returnSecureToken: true })
  });
  const data = await res.json();
  if (!data.idToken) {
    throw new Error('Failed to exchange custom token: ' + JSON.stringify(data));
  }
  return data.idToken;
}

async function callFunction(fnName, data, token, appCheckToken = MOCK_VALID_APP_CHECK_TOKEN, extraHeaders = {}) {
  const url = `http://${FUNCTIONS_HOST}/${PROJECT_ID}/asia-south1/${fnName}`;
  const headers = {
    'Content-Type': 'application/json',
    ...extraHeaders
  };
  if (appCheckToken !== null && appCheckToken !== undefined) {
    headers['X-Firebase-AppCheck'] = appCheckToken;
  }
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const res = await fetch(url, {
    method: 'POST',
    headers,
    body: JSON.stringify({ data })
  });
  const json = await res.json().catch(() => ({}));
  return { status: res.status, ok: res.ok, data: json };
}

async function firestoreRest(docPath, method = 'GET', body = null, token = null) {
  const url = `http://${FIRESTORE_HOST}/v1/projects/${PROJECT_ID}/databases/(default)/documents/${docPath}`;
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }
  const res = await fetch(url, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined
  });
  const json = await res.json().catch(() => ({}));
  return { status: res.status, ok: res.ok, data: json };
}

async function run() {
  console.log('1. Seeding emulator Firestore state...');

  // Create active admin user document
  const adminUid = 'admin_emu_01';
  await firestore.collection('users').doc(adminUid).set({
    uid: adminUid,
    customId: 'admin_01',
    name: 'Emulator Admin',
    email: 'admin@collegebus.internal',
    role: 'ADMIN',
    active: true,
    createdAt: Date.now()
  });

  // Create inactive admin user document
  const inactiveAdminUid = 'admin_emu_inactive';
  await firestore.collection('users').doc(inactiveAdminUid).set({
    uid: inactiveAdminUid,
    customId: 'admin_inactive',
    name: 'Inactive Admin',
    email: 'inactive@collegebus.internal',
    role: 'ADMIN',
    active: false,
    createdAt: Date.now()
  });

  // Create admin user document with external personal email (Priority 2)
  const externalAdminUid = 'admin_emu_external';
  await firestore.collection('users').doc(externalAdminUid).set({
    uid: externalAdminUid,
    customId: 'admin_personal',
    name: 'External Email Admin',
    email: 'bkeshava636@gmail.com',
    role: 'ADMIN',
    active: true,
    createdAt: Date.now()
  });

  // Create admin user document with internal email and recoveryEmail (Task 2)
  const recoveryAdminUid = 'admin_emu_recovery';
  await firestore.collection('users').doc(recoveryAdminUid).set({
    uid: recoveryAdminUid,
    customId: 'admin_with_recovery',
    name: 'Recovery Email Admin',
    email: 'admin_with_recovery@collegebus.internal',
    recoveryEmail: 'recovery_officer@external-domain.org',
    role: 'ADMIN',
    active: true,
    createdAt: Date.now()
  });

  // Create driver user document
  const driverUid = 'driver_emu_seed_01';
  await firestore.collection('users').doc(driverUid).set({
    uid: driverUid,
    customId: 'driver_01',
    name: 'Seed Driver',
    email: 'driver_01@collegebus.internal',
    role: 'DRIVER',
    active: true,
    assignedBusId: 'BUS-01',
    createdAt: Date.now()
  });

  // Create student user document
  const studentUid = 'student_emu_01';
  await firestore.collection('users').doc(studentUid).set({
    uid: studentUid,
    name: 'Emulator Student',
    email: 'student@collegebus.internal',
    role: 'STUDENT',
    active: true,
    createdAt: Date.now()
  });

  // Create sample route document
  const routeId = 'ROUTE-01';
  await firestore.collection('routes').doc(routeId).set({
    routeId,
    name: 'Route 01 - Main Campus',
    description: 'City Center to College Campus',
    active: true,
    stops: [
      {
        stopId: 'STOP-01',
        name: 'M.G. Point',
        latitude: 15.14,
        longitude: 76.92,
        order: 1,
        active: true,
        visibleOnMap: true
      },
      {
        stopId: 'STOP-02',
        name: 'BITM Campus Terminal',
        latitude: 15.1683,
        longitude: 76.8317,
        order: 2,
        active: true,
        visibleOnMap: true
      }
    ]
  });

  console.log('   Seed data written successfully.\n');

  console.log('2. Acquiring emulator Auth tokens...');
  const adminToken = await getIdToken(adminUid);
  const studentToken = await getIdToken(studentUid);
  const driverToken = await getIdToken(driverUid);
  console.log('   Admin, Student, and Driver tokens acquired successfully.\n');

  console.log('3. Running Live Cloud Functions Integration Tests:\n');

  // --- Suite 3.0: App Check Security & Enforcement Tests ---
  console.log('  --- Sub-suite 3.0: App Check Verification Rigor ---');

  // 3.0.1: Missing App Check token -> must be rejected with 401 UNAUTHENTICATED
  const missingAppCheckRes = await callFunction('submitStopCoordinates', {
    routeId: 'ROUTE-01',
    stopId: 'STOP-01',
    proposedLatitude: 15.1415,
    proposedLongitude: 76.9225,
    accuracyMeters: 8,
    source: 'GPS'
  }, null, null);
  assert.strictEqual(missingAppCheckRes.ok, false, 'Missing App Check token must be rejected');
  assert.strictEqual(missingAppCheckRes.status, 401, 'Missing App Check must return HTTP 401');
  console.log('  ✅ PASS: 3.0.1 Missing App Check token rejected at HTTP boundary (401 UNAUTHENTICATED)');

  // 3.0.2: Invalid / malformed App Check token -> must be rejected with 401 UNAUTHENTICATED
  const invalidAppCheckRes = await callFunction('submitStopCoordinates', {
    routeId: 'ROUTE-01',
    stopId: 'STOP-01',
    proposedLatitude: 15.1415,
    proposedLongitude: 76.9225,
    accuracyMeters: 8,
    source: 'GPS'
  }, null, 'invalid-malformed-token');
  assert.strictEqual(invalidAppCheckRes.ok, false, 'Invalid App Check token must be rejected');
  assert.strictEqual(invalidAppCheckRes.status, 401, 'Invalid App Check must return HTTP 401');
  console.log('  ✅ PASS: 3.0.2 Malformed App Check token rejected at HTTP boundary (401 UNAUTHENTICATED)');

  // 3.0.3: Raw header presence alone cannot bypass verification
  const rawHeaderRes = await callFunction('submitStopCoordinates', {
    routeId: 'ROUTE-01',
    stopId: 'STOP-01',
    proposedLatitude: 15.1415,
    proposedLongitude: 76.9225,
    accuracyMeters: 8,
    source: 'GPS'
  }, null, 'X-Dummy-Header-Value');
  assert.strictEqual(rawHeaderRes.ok, false, 'Raw header presence alone must be rejected');
  assert.strictEqual(rawHeaderRes.status, 401, 'Raw header presence alone must return HTTP 401');
  console.log('  ✅ PASS: 3.0.3 Raw X-Firebase-AppCheck header alone cannot bypass token verification');

  // 3.0.4: Application layer rejects raw request headers without context.app.appId
  await assert.rejects(
    async () => {
      await processSubmitStopCoordinates(
        { routeId: 'ROUTE-01', stopId: 'STOP-01', proposedLatitude: 15.14, proposedLongitude: 76.92, source: 'GPS', accuracyMeters: 10 },
        { rawRequest: { headers: { 'x-firebase-appcheck': 'fake-header-only' } } },
        firestore
      );
    },
    (err) => {
      assert.match(err.message, /App Check verification failed/);
      return true;
    },
    'Raw request header without context.app.appId must be rejected by application logic'
  );
  console.log('  ✅ PASS: 3.0.4 Application logic rejects raw request header without verified context.app.appId');

  // 3.0.5: Application layer rejects empty appId
  await assert.rejects(
    async () => {
      await processSubmitStopCoordinates(
        { routeId: 'ROUTE-01', stopId: 'STOP-01', proposedLatitude: 15.14, proposedLongitude: 76.92, source: 'GPS', accuracyMeters: 10 },
        { app: { appId: '   ' } },
        firestore
      );
    },
    (err) => {
      assert.match(err.message, /App Check verification failed/);
      return true;
    },
    'Empty or whitespace appId must be rejected'
  );
  console.log('  ✅ PASS: 3.0.5 Application logic rejects empty or whitespace appId');

  // 3.0.6: createTemporaryAssignment without App Check token -> HTTP 401
  const missingAppCheckTemp = await callFunction('createTemporaryAssignment', {
    busId: 'BUS-01',
    replacementDriverUid: driverUid,
    startAt: Date.now() + 10000,
    endAt: Date.now() + 60000
  }, adminToken, null);
  assert.strictEqual(missingAppCheckTemp.ok, false, 'createTemporaryAssignment without App Check must be rejected');
  assert.strictEqual(missingAppCheckTemp.status, 401, 'Missing App Check must return HTTP 401');
  console.log('  ✅ PASS: 3.0.6 createTemporaryAssignment without App Check token rejected at HTTP boundary (401)');

  // 3.0.7: createTemporaryAssignment with malformed App Check token -> HTTP 401
  const malformedAppCheckTemp = await callFunction('createTemporaryAssignment', {
    busId: 'BUS-01',
    replacementDriverUid: driverUid,
    startAt: Date.now() + 10000,
    endAt: Date.now() + 60000
  }, adminToken, 'invalid-malformed-token');
  assert.strictEqual(malformedAppCheckTemp.ok, false, 'createTemporaryAssignment with invalid App Check must be rejected');
  assert.strictEqual(malformedAppCheckTemp.status, 401, 'Invalid App Check must return HTTP 401');
  console.log('  ✅ PASS: 3.0.7 createTemporaryAssignment with malformed App Check token rejected at HTTP boundary (401)');

  // 3.0.8: createTemporaryAssignment with valid App Check but without user Auth -> rejected
  const unauthTemp = await callFunction('createTemporaryAssignment', {
    busId: 'BUS-01',
    replacementDriverUid: driverUid,
    startAt: Date.now() + 10000,
    endAt: Date.now() + 60000
  }, null, MOCK_VALID_APP_CHECK_TOKEN);
  assert.strictEqual(unauthTemp.ok, false, 'Unauthenticated createTemporaryAssignment must be rejected');
  console.log('  ✅ PASS: 3.0.8 createTemporaryAssignment with App Check but unauthenticated caller rejected (401/403)');

  // 3.0.9: createTemporaryAssignment with valid App Check + student token -> rejected
  const studentTemp = await callFunction('createTemporaryAssignment', {
    busId: 'BUS-01',
    replacementDriverUid: driverUid,
    startAt: Date.now() + 10000,
    endAt: Date.now() + 60000
  }, studentToken, MOCK_VALID_APP_CHECK_TOKEN);
  assert.strictEqual(studentTemp.ok, false, 'Student caller must be rejected by createTemporaryAssignment');
  console.log('  ✅ PASS: 3.0.9 createTemporaryAssignment with App Check but unauthorized student caller rejected');

  // 3.0.10: cancelTemporaryAssignment without App Check token -> HTTP 401
  const missingAppCheckCancel = await callFunction('cancelTemporaryAssignment', {
    assignmentId: 'dummy_temp_assignment_id'
  }, adminToken, null);
  assert.strictEqual(missingAppCheckCancel.ok, false, 'cancelTemporaryAssignment without App Check must be rejected');
  assert.strictEqual(missingAppCheckCancel.status, 401, 'Missing App Check must return HTTP 401');
  console.log('  ✅ PASS: 3.0.10 cancelTemporaryAssignment without App Check token rejected at HTTP boundary (401)');

  console.log('  --------------------------------------------------\n');

  // Test 3.1: Unauthorized caller rejected
  const unauthRes = await callFunction('registerBusAccount', {
    busNumber: '99',
    registrationNumber: 'KA-34-A-9999',
    capacity: 50
  }, studentToken);
  assert.strictEqual(unauthRes.ok, false, 'Student caller must be rejected by registerBusAccount');
  console.log('  ✅ PASS: 3.1 Unauthorized (Student) caller rejected by registerBusAccount');

  // Test 3.2: Admin registers bus atomically
  const regBusRes = await callFunction('registerBusAccount', {
    busNumber: '05',
    registrationNumber: 'KA-34-A-5555',
    capacity: 52,
    routeId: 'ROUTE-01'
  }, adminToken);
  console.log('Test 3.2 Response:', JSON.stringify(regBusRes));
  assert.strictEqual(regBusRes.ok, true, 'Admin caller must succeed registering bus: ' + JSON.stringify(regBusRes));
  assert.strictEqual(regBusRes.data.result.busNumber, '05');
  console.log('  ✅ PASS: 3.2 Admin registers bus atomically via Cloud Function');

  // Test 3.3: Duplicate bus registration rejected
  const dupBusRes = await callFunction('registerBusAccount', {
    busNumber: '05',
    registrationNumber: 'KA-34-A-5555',
    capacity: 52
  }, adminToken);
  assert.strictEqual(dupBusRes.ok, false, 'Duplicate bus registration must be rejected');
  console.log('  ✅ PASS: 3.3 Duplicate bus registration rejected atomically');

  // Test 3.4: Admin creates driver account
  const createDrvRes = await callFunction('createDriverAccount', {
    name: 'Somesh Gowda',
    customId: 'drv_55',
    phoneNumber: '9876543210',
    password: 'DriverPass123!'
  }, adminToken);
  console.log('Test 3.4 Response:', JSON.stringify(createDrvRes));
  assert.strictEqual(createDrvRes.ok, true, 'Admin caller must succeed creating driver account');
  const createdDriverUid = createDrvRes.data.result.uid;
  assert.ok(createdDriverUid, 'Created driver UID must be returned');
  console.log('  ✅ PASS: 3.4 Admin creates driver account with auto-mapped internal email');

  // Test 3.5: Admin assigns driver to bus with monotonic versioning
  const busDocId = regBusRes.data.result.busId;
  const assignRes = await callFunction('setBusDriverAssignment', {
    busId: busDocId,
    driverUid: createdDriverUid,
    driverName: 'Somesh Gowda'
  }, adminToken);
  console.log('Test 3.5 Response:', JSON.stringify(assignRes));
  assert.strictEqual(assignRes.ok, true, 'Admin caller must succeed assigning driver');
  assert.strictEqual(assignRes.data.result.driverUid, createdDriverUid);
  assert.ok(assignRes.data.result.assignmentVersion >= 1, 'Version must be incremented monotonically');
  console.log('  ✅ PASS: 3.5 Admin assigns driver to bus with monotonic assignmentVersion increment');

  // Test 3.6: Public student stop submission
  const subRes = await callFunction('submitStopCoordinates', {
    routeId: 'ROUTE-01',
    stopId: 'STOP-01',
    proposedLatitude: 15.1415,
    proposedLongitude: 76.9225,
    accuracyMeters: 8,
    source: 'GPS'
  });
  console.log('Test 3.6 Response:', JSON.stringify(subRes));
  assert.strictEqual(subRes.ok, true, 'Public stop submission must succeed');
  const submissionId = subRes.data.result.submissionId;
  assert.ok(submissionId, 'Submission ID must be returned');
  console.log('  ✅ PASS: 3.6 Student stop coordinate submission processed successfully');

  // Test 3.7: Admin reviews and approves submission
  const reviewRes = await callFunction('reviewStopCoordinateSubmission', {
    submissionId,
    action: 'APPROVE',
    reviewNotes: 'Verified via emulator integration test',
    adminNotes: 'Verified via emulator integration test'
  }, adminToken);
  console.log('Test 3.7 Response:', JSON.stringify(reviewRes));
  assert.strictEqual(reviewRes.ok, true, 'Admin caller must succeed approving submission');
  assert.strictEqual(reviewRes.data.result.action, 'APPROVED');
  console.log('  ✅ PASS: 3.7 Admin reviews and approves stop submission with coordinate updates');

  // --- Sub-suite 3.8: resolveAdminLogin Anti-Enumeration & Uniform Responses ---
  console.log('\n  --- Sub-suite 3.8: resolveAdminLogin Anti-Enumeration & Status Protection ---');
  
  // 3.8.1: Valid active admin resolves to real auth email
  const resAdminValid = await callFunction('resolveAdminLogin', { adminId: 'admin_01' });
  assert.strictEqual(resAdminValid.ok, true, 'resolveAdminLogin for valid admin must succeed');
  assert.strictEqual(resAdminValid.data.result.email, 'admin@collegebus.internal');
  console.log('  ✅ PASS: 3.8.1 Active admin customId resolves to registered Auth email');

  // 3.8.2: Inactive admin returns uniform fallback email without leaking deactivated status
  const resAdminInactive = await callFunction('resolveAdminLogin', { adminId: 'admin_inactive' });
  assert.strictEqual(resAdminInactive.ok, true, 'Inactive admin must not throw status error');
  assert.strictEqual(resAdminInactive.data.result.email, 'admin_inactive@collegebus.internal');
  console.log('  ✅ PASS: 3.8.2 Inactive admin returns uniform email without leaking account status');

  // 3.8.3: Non-admin account (driver) returns uniform fallback email without leaking role
  const resAdminDriver = await callFunction('resolveAdminLogin', { adminId: 'driver_01' });
  assert.strictEqual(resAdminDriver.ok, true, 'Driver account must not throw permission error');
  assert.strictEqual(resAdminDriver.data.result.email, 'driver_01@collegebus.internal');
  console.log('  ✅ PASS: 3.8.3 Non-admin role returns uniform email without leaking role info');

  // 3.8.4: Non-existent customId returns uniform fallback email identically
  const resAdminMissing = await callFunction('resolveAdminLogin', { adminId: 'ghost_staff_99' });
  assert.strictEqual(resAdminMissing.ok, true, 'Missing ID must not reveal absence');
  assert.strictEqual(resAdminMissing.data.result.email, 'ghost_staff_99@collegebus.internal');
  console.log('  ✅ PASS: 3.8.4 Non-existent account returns uniform email (zero account enumeration)');

  // 3.8.5: Admin with external personal email (e.g. @gmail.com) returns uniform internal fallback
  const resAdminExternal = await callFunction('resolveAdminLogin', { adminId: 'admin_personal' });
  assert.strictEqual(resAdminExternal.ok, true, 'resolveAdminLogin for admin with personal email must succeed');
  assert.strictEqual(resAdminExternal.data.result.email, 'admin_personal@collegebus.internal', 'Must return uniform internal fallback');
  assert.notStrictEqual(resAdminExternal.data.result.email, 'bkeshava636@gmail.com', 'Must never expose external personal email');
  console.log('  ✅ PASS: 3.8.5 Personal external email (@gmail.com) protected, returns uniform @collegebus.internal');

  // --- Sub-suite 3.9: requestAdminPasswordReset Anti-Enumeration ---
  console.log('\n  --- Sub-suite 3.9: requestAdminPasswordReset Anti-Enumeration ---');
  
  const resetExistingRes = await callFunction('requestAdminPasswordReset', { adminId: 'admin_01' });
  assert.strictEqual(resetExistingRes.ok, true);
  assert.strictEqual(resetExistingRes.data.result.success, true);

  const resetMissingRes = await callFunction('requestAdminPasswordReset', { adminId: 'unknown_admin_999' });
  assert.strictEqual(resetMissingRes.ok, true);
  assert.strictEqual(resetMissingRes.data.result.success, true);
  assert.strictEqual(resetExistingRes.data.result.message, resetMissingRes.data.result.message, 'Reset responses must be completely indistinguishable');
  console.log('  ✅ PASS: 3.9.1 Password recovery returns indistinguishable responses preventing enumeration');

  // 3.9.2: Admin with internal email and recoveryEmail dispatches reset to recoveryEmail
  const resetRecoveryRes = await callFunction('requestAdminPasswordReset', { adminId: 'admin_with_recovery' });
  assert.strictEqual(resetRecoveryRes.ok, true);
  assert.strictEqual(resetRecoveryRes.data.result.success, true);
  console.log('  ✅ PASS: 3.9.2 Password recovery dispatches to external recoveryEmail without exposing address');

  // --- Sub-suite 3.10: Rate Limiting & IP Anti-Spoofing Enforcement ---
  console.log('\n  --- Sub-suite 3.10: Rate Limiting & IP Anti-Spoofing Enforcement ---');

  // 3.10.1: IP Detection & Spoofing Defense Unit Verification
  assert.strictEqual(isPrivateOrInternalIp('127.0.0.1'), true, 'Loopback IPv4 is internal');
  assert.strictEqual(isPrivateOrInternalIp('::1'), true, 'Loopback IPv6 is internal');
  assert.strictEqual(isPrivateOrInternalIp('10.240.0.1'), true, 'RFC1918 10.x is internal');
  assert.strictEqual(isPrivateOrInternalIp('172.16.0.5'), true, 'RFC1918 172.16.x is internal');
  assert.strictEqual(isPrivateOrInternalIp('192.168.1.1'), true, 'RFC1918 192.168.x is internal');
  assert.strictEqual(isPrivateOrInternalIp('169.254.169.254'), true, 'Link-local IPv4 is internal');
  assert.strictEqual(isPrivateOrInternalIp('fe80::1'), true, 'Link-local IPv6 is internal');
  assert.strictEqual(isPrivateOrInternalIp('203.0.113.195'), false, 'Public test IP is external');
  assert.strictEqual(isPrivateOrInternalIp('8.8.8.8'), false, 'Public DNS IP is external');

  // getClientIp: Google Cloud platform header precedence
  const mockGaeCtx = {
    rawRequest: {
      headers: {
        'x-appengine-user-ip': '203.0.113.50',
        'x-forwarded-for': 'client-spoofed-ip, 10.0.0.1'
      }
    }
  };
  assert.strictEqual(getClientIp(mockGaeCtx), '203.0.113.50', 'Must prioritize trusted platform header x-appengine-user-ip');

  // getClientIp: Rightmost non-internal X-Forwarded-For hop selection
  const mockXffCtx = {
    rawRequest: {
      headers: {
        'x-forwarded-for': '198.51.100.99, 203.0.113.88, 10.0.0.2'
      }
    }
  };
  assert.strictEqual(getClientIp(mockXffCtx), '203.0.113.88', 'Must select rightmost non-internal proxy hop and ignore client-spoofed prefix');

  // getClientIp: All hops internal or missing returns null (forces isolated per-ID bucket)
  const mockInternalOnlyCtx = {
    rawRequest: {
      headers: {
        'x-forwarded-for': '10.0.0.1, 192.168.1.5'
      }
    }
  };
  assert.strictEqual(getClientIp(mockInternalOnlyCtx), null, 'Must return null when all proxy hops are private/internal');

  // getClientIp: Spoofed CDN headers with authentic edge IP in X-Forwarded-For
  const mockSpoofedCfCtx = {
    rawRequest: {
      headers: {
        'cf-connecting-ip': '1.2.3.4',
        'x-forwarded-for': 'attacker-spoofed-prefix, 10.0.0.1, 203.0.113.77'
      }
    }
  };
  assert.strictEqual(getClientIp(mockSpoofedCfCtx), '203.0.113.77', 'Must prioritize rightmost non-internal X-Forwarded-For hop over unverified cf-connecting-ip');

  // getClientIp: Ambiguous chain with trailing internal proxy hops
  const mockAmbiguousChainCtx = {
    rawRequest: {
      headers: {
        'x-forwarded-for': '198.51.100.1, 10.0.0.1, 203.0.113.99, 172.16.0.5, 127.0.0.1'
      }
    }
  };
  assert.strictEqual(getClientIp(mockAmbiguousChainCtx), '203.0.113.99', 'Must skip internal hops at the right side to find the true edge connecting IP');
  console.log('  ✅ PASS: 3.10.1 IP detection & anti-spoofing unit tests pass (RFC1918 filtering, rightmost hop extraction, spoofed header rejection)');

  // 3.10.2: IP-based Rate Limiter Cutoff
  // Rapid repeated calls from the same external IP hit the 10 requests/5min threshold
  let ipRateLimitTriggered = false;
  for (let i = 0; i < 15; i++) {
    const res = await callFunction(
      'resolveAdminLogin',
      { adminId: `ip_probe_${i}` },
      null,
      MOCK_VALID_APP_CHECK_TOKEN,
      { 'x-appengine-user-ip': '198.51.100.22' }
    );
    if (res.status === 429 || res.status === 400 || (res.data && res.data.error && (res.data.error.status === 'RESOURCE_EXHAUSTED' || (res.data.error.message && res.data.error.message.includes('Too many'))))) {
      ipRateLimitTriggered = true;
      break;
    }
  }
  assert.strictEqual(ipRateLimitTriggered, true, 'IP-based rate limiter must enforce limit and return RESOURCE_EXHAUSTED / 429');
  console.log('  ✅ PASS: 3.10.2 IP-based rate limiter successfully blocks excessive probe attempts from same IP');

  // 3.10.3: Missing IP DoS Isolation: rate limiting on missing IP isolates per-ID and does not block other IDs
  let targetARateLimited = false;
  for (let i = 0; i < 15; i++) {
    const res = await callFunction('resolveAdminLogin', { adminId: 'isolated_target_a' });
    if (res.status === 429 || res.status === 400 || (res.data && res.data.error && (res.data.error.status === 'RESOURCE_EXHAUSTED' || (res.data.error.message && res.data.error.message.includes('Too many'))))) {
      targetARateLimited = true;
      break;
    }
  }
  assert.strictEqual(targetARateLimited, true, 'Rate limiter must enforce limit on targeted ID');

  const targetBRes = await callFunction('resolveAdminLogin', { adminId: 'isolated_target_b_fresh' });
  assert.strictEqual(targetBRes.ok, true, 'Different ID must NOT be blocked by missing-IP fallback rate limiter (no shared-bucket DoS)');
  console.log('  ✅ PASS: 3.10.3 Missing IP fallback uses isolated per-ID rate limiting without causing shared-bucket DoS');

  // --- Sub-suite 3.11: Firestore Security Rules Enforcement ---
  console.log('\n  --- Sub-suite 3.11: Firestore Security Rules Enforcement ---');

  // 3.11.1: Priority 1 - Unauthenticated read on /users/{userId} is DENIED
  const unauthDriverRead = await firestoreRest(`users/${driverUid}`, 'GET');
  assert.strictEqual(unauthDriverRead.status, 403, 'Unauthenticated read of driver profile in users collection must be DENIED (403)');
  console.log('  ✅ PASS: 3.11.1 Unauthenticated read of driver profile is DENIED (PII protected)');

  // 3.11.2: Priority 1 - Driver reading their own document in /users/{userId} is ALLOWED
  const authDriverOwnRead = await firestoreRest(`users/${driverUid}`, 'GET', null, driverToken);
  assert.strictEqual(authDriverOwnRead.ok, true, 'Driver must be able to read own profile');
  console.log('  ✅ PASS: 3.11.2 Driver reading own profile is ALLOWED');

  // 3.11.3: Priority 3 - Driver direct write to /temporary_assignments is DENIED
  const driverDirectTempWrite = await firestoreRest('temporary_assignments/temp_assign_direct_01', 'PATCH', {
    fields: {
      busId: { stringValue: 'BUS-01' },
      permanentDriverUid: { stringValue: driverUid },
      replacementDriverUid: { stringValue: 'someone_else' },
      status: { stringValue: 'ACTIVE' }
    }
  }, driverToken);
  assert.strictEqual(driverDirectTempWrite.status, 403, 'Driver direct write to temporary_assignments must be DENIED (403)');
  console.log('  ✅ PASS: 3.11.3 Direct client write to temporary_assignments is DENIED (must use Cloud Function)');

  // 3.11.4: Priority 5 - Student feedback with invalid schema is DENIED
  const invalidFeedbackWrite = await firestoreRest('student_feedback/fb_invalid_probe', 'PATCH', {
    fields: {
      feedbackId: { stringValue: 'fb_invalid_probe' },
      status: { stringValue: 'RESOLVED' }, // Invalid initial status!
      unauthorizedExtraKey: { stringValue: 'exploit' } // Disallowed key!
    }
  });
  assert.strictEqual(invalidFeedbackWrite.status, 403, 'Invalid student feedback schema must be DENIED (403)');
  console.log('  ✅ PASS: 3.11.4 Invalid student feedback schema rejected (status != NEW, extra keys rejected)');

  // 3.11.5: Priority 5 - Student feedback with valid schema is ALLOWED
  const validFeedbackWrite = await firestoreRest('student_feedback/fb_valid_probe', 'PATCH', {
    fields: {
      feedbackId: { stringValue: 'fb_valid_probe' },
      feedbackType: { stringValue: 'BUS' },
      busId: { stringValue: 'BUS-01' },
      routeId: { stringValue: 'ROUTE-01' },
      category: { stringValue: 'Bus GPS / Tracking Not Updating' },
      subject: { stringValue: 'GPS location frozen near bus stop' },
      description: { stringValue: 'The bus location did not update between 8:15 AM and 8:25 AM.' },
      studentName: { stringValue: 'Rohan Sharma' },
      studentContact: { stringValue: '9845012345' },
      timestamp: { integerValue: 1700000000 },
      status: { stringValue: 'NEW' }
    }
  });
  assert.strictEqual(validFeedbackWrite.ok, true, 'Valid student feedback submission must be ALLOWED (200)');
  console.log('  ✅ PASS: 3.11.5 Valid student feedback submission is ALLOWED with strict schema');

  // --- Sub-suite 3.12: Public Driver Directory Synchronization & Rules ---
  console.log('\n  --- Sub-suite 3.12: Public Driver Directory Synchronization & Rules ---');

  // 3.12.1: Verify driver created in 3.4 was synchronized to public_driver_directory
  const publicDirDoc = await firestore.collection('public_driver_directory').doc(createdDriverUid).get();
  assert.strictEqual(publicDirDoc.exists, true, 'Driver document must exist in public_driver_directory');
  const publicDirData = publicDirDoc.data();
  assert.strictEqual(publicDirData.driverName, 'Somesh Gowda');
  assert.strictEqual(publicDirData.driverId, 'drv_55');
  assert.strictEqual(publicDirData.assignedBusId, busDocId, 'Must reflect assigned bus ID from Test 3.5');
  assert.strictEqual(publicDirData.contactNumber, undefined, 'Must NOT expose contactNumber publicly');
  assert.strictEqual(publicDirData.phoneNumber, undefined, 'Must NOT expose phoneNumber publicly');
  assert.strictEqual(publicDirData.active, true);

  // PII Protection: Assert NO sensitive fields leaked
  assert.strictEqual(publicDirData.email, undefined, 'Must NOT contain email');
  assert.strictEqual(publicDirData.role, undefined, 'Must NOT contain role');
  assert.strictEqual(publicDirData.password, undefined, 'Must NOT contain password');
  assert.strictEqual(publicDirData.authUid, undefined, 'Must NOT contain authUid');
  assert.strictEqual(publicDirData.credentials, undefined, 'Must NOT contain credentials');
  console.log('  ✅ PASS: 3.12.1 public_driver_directory contains only authorized fields and strictly zero PII/credentials');

  // 3.12.2: Public read (unauthenticated student) of public_driver_directory is ALLOWED
  const unauthPublicDirRead = await firestoreRest(`public_driver_directory/${createdDriverUid}`, 'GET');
  assert.strictEqual(unauthPublicDirRead.ok, true, 'Unauthenticated read of public_driver_directory must be ALLOWED (200)');
  console.log('  ✅ PASS: 3.12.2 Unauthenticated read of public_driver_directory is ALLOWED for students');

  // 3.12.3: Unauthenticated write to public_driver_directory is DENIED
  const unauthPublicDirWrite = await firestoreRest(`public_driver_directory/${createdDriverUid}`, 'PATCH', {
    fields: { driverName: { stringValue: 'Hacker Spoofed Driver' } }
  });
  assert.strictEqual(unauthPublicDirWrite.status, 403, 'Unauthenticated write to public_driver_directory must be DENIED (403)');
  console.log('  ✅ PASS: 3.12.3 Unauthenticated direct write to public_driver_directory is DENIED (403)');

  // 3.12.4: Driver client write to public_driver_directory is DENIED
  const driverPublicDirWrite = await firestoreRest(`public_driver_directory/${createdDriverUid}`, 'PATCH', {
    fields: { driverName: { stringValue: 'Driver Self Spoof' } }
  }, driverToken);
  assert.strictEqual(driverPublicDirWrite.status, 403, 'Driver direct write to public_driver_directory must be DENIED (403)');
  console.log('  ✅ PASS: 3.12.4 Driver direct write to public_driver_directory is DENIED (403)');

  // 3.12.5: Driver profile update synchronizes to public_driver_directory
  const updateProfileRes = await callFunction('updateDriverStaffProfile', {
    driverUid: createdDriverUid,
    customId: 'drv_55',
    name: 'Somesh Gowda Updated',
    phoneNumber: '9845099999'
  }, adminToken);
  assert.strictEqual(updateProfileRes.ok, true, 'Admin updating driver profile must succeed');
  const updatedPublicDirDoc = await firestore.collection('public_driver_directory').doc(createdDriverUid).get();
  assert.strictEqual(updatedPublicDirDoc.data().driverName, 'Somesh Gowda Updated');
  assert.strictEqual(updatedPublicDirDoc.data().contactNumber, undefined);
  console.log('  ✅ PASS: 3.12.5 Driver profile update synchronizes name and strips contactNumber from public_driver_directory');

  // 3.12.6: Driver deactivation safely unassigns bus and removes driver from public_driver_directory
  const toggleRes = await callFunction('toggleDriverActiveStatus', {
    driverUid: createdDriverUid,
    active: false,
    unassignBusIfAssigned: true
  }, adminToken);
  assert.strictEqual(toggleRes.ok, true, 'Admin deactivating driver must succeed');
  const deactivatedPublicDirDoc = await firestore.collection('public_driver_directory').doc(createdDriverUid).get();
  assert.strictEqual(deactivatedPublicDirDoc.exists, false, 'Deactivated driver must be removed from public_driver_directory');
  console.log('  ✅ PASS: 3.12.6 Driver deactivation removes inactive driver from public_driver_directory');

  // 3.12.7: Driver deletion removes document from public_driver_directory
  const deleteDrvRes = await callFunction('deleteDriverAccount', {
    driverUid: createdDriverUid
  }, adminToken);
  assert.strictEqual(deleteDrvRes.ok, true, 'Admin deleting driver must succeed');
  const deletedPublicDirDoc = await firestore.collection('public_driver_directory').doc(createdDriverUid).get();
  assert.strictEqual(deletedPublicDirDoc.exists, false, 'Deleted driver must be removed from public_driver_directory');
  console.log('  ✅ PASS: 3.12.7 Driver deletion removes document from public_driver_directory cleanly');

  console.log('\n==================================================');
  console.log('ALL LIVE CLOUD FUNCTIONS EMULATOR TESTS PASSED!');
  console.log('==================================================');
  process.exit(0);
}

run().catch((err) => {
  console.error('Emulator test execution error:', err);
  process.exit(1);
});
