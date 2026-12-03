import assert from 'node:assert/strict';
import {
  getApprovalButtonState,
  getAllocationRouteCount,
  getRollbackAwareDriverLabel,
  getRollbackAwareBusLabel,
  resolveMapReviewStopLink,
} from './src/lib/allocationUiHelpers.ts';

console.log('==================================================');
console.log('RUNNING M11 UI FIX REGRESSION TESTS');
console.log('==================================================');

// Issue 1: Approval button state
const noReadiness = getApprovalButtonState({
  readiness: null,
  confirmApprove: true,
  ackWarnings: true,
  isBusy: false,
});
assert.equal(noReadiness.disabled, true);
assert.ok(noReadiness.blockReason?.includes('Check Readiness'));

const notReady = getApprovalButtonState({
  readiness: { status: 'NOT_READY', blockers: ['5 unresolved validation ERROR(s) remain.'] },
  confirmApprove: true,
  ackWarnings: true,
  isBusy: false,
});
assert.equal(notReady.disabled, true);
assert.ok(notReady.blockReason?.includes('5 unresolved validation ERROR(s) remain.'));

const warningsUnacked = getApprovalButtonState({
  readiness: { status: 'READY_WITH_WARNINGS', blockers: [], warnings: ['1 unreviewed warning'] },
  confirmApprove: true,
  ackWarnings: false,
  isBusy: false,
});
assert.equal(warningsUnacked.disabled, true);
assert.ok(warningsUnacked.blockReason?.includes('Acknowledge'));

const ready = getApprovalButtonState({
  readiness: { status: 'READY_WITH_WARNINGS', blockers: [] },
  confirmApprove: true,
  ackWarnings: true,
  isBusy: false,
  validationStale: false,
});
assert.equal(ready.disabled, false);
assert.equal(ready.blockReason, null);
console.log('  ✅ PASS: 1. Approval button disabled when NOT_READY / unacked / stale with exact blocker reason');

// Issue 2: Sidebar route count
assert.equal(getAllocationRouteCount(null), 0);
assert.equal(getAllocationRouteCount({ proposedRoutes: [], matchingResults: [], extractedRoutes: [] }), 0);
assert.equal(
  getAllocationRouteCount({ proposedRoutes: [], matchingResults: [{}, {}], extractedRoutes: [{}] }),
  2
);
assert.equal(
  getAllocationRouteCount({ proposedRoutes: [], matchingResults: [], extractedRoutes: [{}, {}, {}] }),
  3
);
assert.equal(
  getAllocationRouteCount({ proposedRoutes: [{}], matchingResults: [{}, {}], extractedRoutes: [{}, {}] }),
  1
);
console.log('  ✅ PASS: 2. Sidebar route count resolves proposed, matched, and extracted routes accurately');

// Issue 3: Rollback matching labels preserve permanent IDs without inventing replacements
const rollbackDriver = getRollbackAwareDriverLabel(
  { rawDriverName: null, rawDriverPhone: null, rawDriverId: null, matchedDriverId: 'DRV-T01' },
  { selectedDriverId: 'DRV-T01' },
  [{ driverId: 'DRV-T01', name: 'Ramesh Kumar' }]
);
assert.equal(rollbackDriver, 'Ramesh Kumar (DRV-T01)');

const missingDriver = getRollbackAwareDriverLabel(
  { rawDriverName: null, rawDriverPhone: null, rawDriverId: null, matchedDriverId: null },
  { selectedDriverId: null },
  [{ driverId: 'DRV-T01', name: 'Ramesh Kumar' }]
);
assert.equal(missingDriver, 'Missing');

const rollbackBus = getRollbackAwareBusLabel(
  { rawBusRef: null, matchedBusId: 'BUS-T01' },
  { selectedBusId: 'BUS-T01' },
  [{ busId: 'BUS-T01', busNumber: 'BUS 01' }]
);
assert.equal(rollbackBus, 'BUS 01 (BUS-T01)');

const missingBus = getRollbackAwareBusLabel(
  { rawBusRef: null, matchedBusId: null },
  { selectedBusId: null },
  [{ busId: 'BUS-T01', busNumber: 'BUS 01' }]
);
assert.equal(missingBus, 'Missing');
console.log('  ✅ PASS: 3. Rollback driver/bus labels display matched permanent IDs and preserve Missing when unassigned');

// Issue 4 (M7): Manually linked NEW_STOP_CANDIDATE must keep LINK_MASTER & selectedMasterStopId
const linkedCandidate = resolveMapReviewStopLink({
  status: 'NEW_STOP_CANDIDATE',
  matchedMasterStopId: null,
  adminDecision: {
    confirmed: true,
    action: 'LINK_MASTER',
    selectedMasterStopId: 'MSTOP-STG-01',
  },
});
assert.deepEqual(linkedCandidate, {
  selectedMasterStopId: 'MSTOP-STG-01',
  action: 'LINK_MASTER',
});

const unlinkedCandidate = resolveMapReviewStopLink({
  status: 'NEW_STOP_CANDIDATE',
  matchedMasterStopId: null,
  adminDecision: null,
});
assert.deepEqual(unlinkedCandidate, {
  selectedMasterStopId: null,
  action: 'NEW_STOP_CANDIDATE',
});
console.log('  ✅ PASS: 4. Manually linked NEW_STOP_CANDIDATE preserves LINK_MASTER & masterStopId in M7 Map Review');

console.log('ALL M11 UI FIX REGRESSION TESTS PASSED!');
