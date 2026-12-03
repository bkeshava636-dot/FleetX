const assert = require('assert');
const admin = require('./node_modules/firebase-admin');
const seed = require('../../app/src/main/assets/bundled_fleet_seed.json');
const {
  hasValidCoordinates,
  matchStopCandidate,
  buildStopMigrationPlan,
  executeStopMigration,
} = require('./stopMaster');

const PROJECT_ID = 'demo-fleetx-test';
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8080';

async function runTests() {
  if (!admin.apps.length) {
    admin.initializeApp({ projectId: PROJECT_ID });
  }
  const db = admin.firestore();

  console.log('Running M2 Permanent Stop Master 12-Scenario Emulator Suite...');

  // Seed bundled routes into Firestore Emulator
  for (const r of seed.routes) {
    await db.collection('routes').doc(r.routeId).set(r);
  }

  // 11. Dry-run + Idempotent Migration
  const dryRun = await executeStopMigration(db, { dryRun: true });
  assert.strictEqual(dryRun.dryRun, true);
  assert.strictEqual(dryRun.summary.totalRoutes, 25);
  assert.strictEqual(dryRun.summary.totalEmbeddedStops, 158);
  assert.strictEqual(dryRun.summary.proposedMasterStops, 122);
  console.log('  ✅ Dry-run verified: 25 routes, 158 embedded stops -> 122 master stops (36 merged duplicates)');

  const exec1 = await executeStopMigration(db, { dryRun: false });
  assert.strictEqual(exec1.summary.newMasterStopsCount, 122);
  const exec2 = await executeStopMigration(db, { dryRun: false });
  assert.strictEqual(exec2.summary.newMasterStopsCount, 0, 'Migration must be idempotent');
  assert.strictEqual(exec2.summary.routesToUpdateCount, 0, 'Second run must make zero route updates');
  console.log('  ✅ 11. Repeatable & idempotent migration verified');

  // 1 & 3. Creating permanent stop & preserving coordinates
  const stopsSnap = await db.collection('stops').get();
  assert.strictEqual(stopsSnap.size, 122);
  const mgStop = (await db.collection('stops').doc('MSTOP-M-G-POINT').get()).data();
  assert.ok(mgStop);
  assert.strictEqual(mgStop.latitude, 15.1432);
  assert.strictEqual(mgStop.longitude, 76.9385);
  console.log('  ✅ 1 & 3. Permanent stop created and coordinates preserved');

  // 2 & 8. Reusing existing stop in another route & existing route loading
  const r1 = (await db.collection('routes').doc('ROUTE-01').get()).data();
  const r12 = (await db.collection('routes').doc('ROUTE-12').get()).data();
  assert.strictEqual(r1.stops[0].masterStopId, 'MSTOP-M-G-POINT');
  assert.strictEqual(r12.stops[0].masterStopId, 'MSTOP-M-G-POINT');
  assert.strictEqual(r1.stops[0].stopId, 'STOP-01-1', 'Legacy stopId preserved');
  console.log('  ✅ 2 & 8. Reused masterStopId across ROUTE-01 and ROUTE-12 while preserving legacy stopId');

  // 4. Handling missing coordinates (must remain null, NEVER 0,0)
  const missingPlan = buildStopMigrationPlan(
    [{ routeId: 'ROUTE-TEST', stops: [{ stopId: 'S1', name: 'New Unmapped Stop', latitude: 0, longitude: 0, order: 1 }] }],
    []
  );
  assert.strictEqual(missingPlan.newMasterStops[0].latitude, null);
  assert.strictEqual(missingPlan.newMasterStops[0].longitude, null);
  assert.strictEqual(missingPlan.newMasterStops[0].needsReview, true);
  assert.strictEqual(missingPlan.newMasterStops[0].reviewReason, 'MISSING_COORDINATES');
  console.log('  ✅ 4. Missing coordinates preserved as null (not 0,0) and flagged needsReview=true');

  // 4b. 15 Coordinate Safety Edge Cases
  const invalidCoordCases = [
    { label: 'both missing', stop: { stopId: 'C1', name: 'Case Both Missing' } },
    { label: 'lat missing', stop: { stopId: 'C2', name: 'Case Lat Missing', longitude: 76.9 } },
    { label: 'lng missing', stop: { stopId: 'C3', name: 'Case Lng Missing', latitude: 15.1 } },
    { label: 'explicit null', stop: { stopId: 'C4', name: 'Case Null', latitude: null, longitude: null } },
    { label: 'undefined', stop: { stopId: 'C5', name: 'Case Undef', latitude: undefined, longitude: undefined } },
    { label: 'empty string', stop: { stopId: 'C6', name: 'Case Empty Str', latitude: '', longitude: '76.9' } },
    { label: 'non-numeric string', stop: { stopId: 'C7', name: 'Case Bad Str', latitude: 'abc', longitude: 'xyz' } },
    { label: 'NaN', stop: { stopId: 'C8', name: 'Case NaN', latitude: NaN, longitude: 76.9 } },
    { label: 'Infinity', stop: { stopId: 'C9', name: 'Case Inf', latitude: Infinity, longitude: -Infinity } },
    { label: 'out-of-range lat', stop: { stopId: 'C10', name: 'Case Lat Range', latitude: 90.01, longitude: 76.9 } },
    { label: 'out-of-range lng', stop: { stopId: 'C11', name: 'Case Lng Range', latitude: 15.1, longitude: -180.5 } },
    { label: '(0, 0)', stop: { stopId: 'C12', name: 'Case Zero Zero', latitude: 0, longitude: 0 } },
  ];
  for (const tc of invalidCoordCases) {
    assert.strictEqual(hasValidCoordinates(tc.stop), false, `hasValidCoordinates must reject ${tc.label}`);
    const p = buildStopMigrationPlan([{ routeId: 'R-EDGE', stops: [tc.stop] }], []);
    const m = p.newMasterStops[0];
    assert.strictEqual(m.latitude, null, `${tc.label}: latitude must be null`);
    assert.strictEqual(m.longitude, null, `${tc.label}: longitude must be null`);
    assert.strictEqual(m.needsReview, true, `${tc.label}: needsReview must be true`);
    assert.strictEqual(m.reviewReason, 'MISSING_COORDINATES', `${tc.label}: reviewReason must be MISSING_COORDINATES`);
  }
  // Valid numeric string & high-precision decimal coordinates preserved
  const validPrecPlan = buildStopMigrationPlan(
    [
      {
        routeId: 'R-PREC',
        stops: [
          { stopId: 'P1', name: 'Precision Stop', latitude: 15.168648123, longitude: 76.850504987, order: 1 },
          { stopId: 'P2', name: 'String Coord Stop', latitude: '15.143267', longitude: '76.938512', order: 2 },
        ],
      },
    ],
    []
  );
  assert.strictEqual(validPrecPlan.newMasterStops[0].latitude, 15.168648123);
  assert.strictEqual(validPrecPlan.newMasterStops[0].longitude, 76.850504987);
  assert.strictEqual(validPrecPlan.newMasterStops[0].needsReview, false);
  assert.strictEqual(validPrecPlan.newMasterStops[1].latitude, 15.143267);
  assert.strictEqual(validPrecPlan.newMasterStops[1].longitude, 76.938512);
  assert.strictEqual(validPrecPlan.newMasterStops[1].needsReview, false);

  // Existing master with valid coordinates preserved when incoming stop lacks coords or has different coords
  const existingMaster = [
    {
      stopId: 'MSTOP-EXISTING-VALID',
      name: 'Existing Valid',
      normalizedName: 'existing valid',
      latitude: 15.1432,
      longitude: 76.9385,
      aliases: [],
      legacyStopIds: ['OLD-1'],
      needsReview: false,
      reviewReason: null,
    },
  ];
  const reusePlan = buildStopMigrationPlan(
    [
      {
        routeId: 'R-REUSE',
        stops: [{ stopId: 'NEW-1', name: 'Existing Valid', latitude: null, longitude: null, order: 1 }],
      },
    ],
    existingMaster
  );
  assert.strictEqual(reusePlan.newMasterStops.length, 0);
  assert.strictEqual(reusePlan.routeUpdates[0].stops[0].masterStopId, 'MSTOP-EXISTING-VALID');
  assert.strictEqual(existingMaster[0].latitude, 15.1432);
  assert.strictEqual(existingMaster[0].longitude, 76.9385);
  console.log('  ✅ 4b. All 15 coordinate safety & precision edge-case tests passed');

  // 5 & 6. Handling similar stop names & preventing accidental duplicate creation
  const masterList = stopsSnap.docs.map((d) => d.data());
  const fuzzy = matchStopCandidate({ name: 'Kuvempu Nagar 6th Cross' }, masterList);
  assert.strictEqual(fuzzy.requiresConfirmation, true, 'Similar name must require admin confirmation');
  assert.strictEqual(fuzzy.matchedStop, null, 'Must never auto-merge fuzzy match');
  const exact = matchStopCandidate({ name: 'm.g. point' }, masterList);
  assert.strictEqual(exact.status, 'AUTO_MATCH');
  assert.strictEqual(exact.matchedStop.stopId, 'MSTOP-M-G-POINT');
  console.log('  ✅ 5 & 6. Similar stop names require confirmation; exact normalized matches prevent duplicates');

  // 7. Admin-only modification via Firestore Emulator Rules
  const unauthRes = await fetch(
    `http://${FIRESTORE_HOST}/v1/projects/${PROJECT_ID}/databases/(default)/documents/stops/MSTOP-M-G-POINT`,
    {
      method: 'PATCH',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ fields: { name: { stringValue: 'Hacked' } } }),
    }
  );
  assert.strictEqual(unauthRes.status, 403, 'Unauthenticated write to stops must be denied');
  const publicReadRes = await fetch(
    `http://${FIRESTORE_HOST}/v1/projects/${PROJECT_ID}/databases/(default)/documents/stops/MSTOP-M-G-POINT`
  );
  assert.strictEqual(publicReadRes.status, 200, 'Public read on stops must succeed');
  console.log('  ✅ 7. Firestore rules enforce admin-only write (403) and public read (200)');

  // 9 & 10. Existing map/stop coordinate submission compatibility
  assert.strictEqual(typeof r1.stops[0].latitude, 'number');
  assert.strictEqual(typeof r1.stops[0].longitude, 'number');
  assert.strictEqual(r1.stops[0].visibleOnMap, true);
  console.log('  ✅ 9 & 10. Existing route/map/submission embedded fields preserved');

  // 12. Historical stop references (inactive stop preserved)
  await db.collection('stops').doc('MSTOP-M-G-POINT').update({ active: false });
  const inactiveCheck = (await db.collection('stops').doc('MSTOP-M-G-POINT').get()).data();
  assert.strictEqual(inactiveCheck.active, false);
  assert.strictEqual(r1.stops[0].masterStopId, 'MSTOP-M-G-POINT');
  console.log('  ✅ 12. Soft-deactivated master stop preserves historical references');

  console.log('ALL 12 M2 PERMANENT STOP MASTER TESTS PASSED!');
  process.exit(0);
}

runTests().catch((err) => {
  console.error(err);
  process.exit(1);
});
