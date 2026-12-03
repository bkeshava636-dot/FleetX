import assert from 'node:assert/strict';

console.log('==================================================');
console.log('RUNNING M3 STOP REQUESTS TESTS');
console.log('==================================================\n');

// Mirrors parseStopRequestDocument in src/services/stopRequestsService.ts
function toTimestampMillis(value, fallback) {
  if (typeof value === 'number' && Number.isFinite(value)) return value;
  if (value && typeof value === 'object' && typeof value.toMillis === 'function') {
    return value.toMillis();
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : fallback;
}

function toNullableTimestampMillis(value) {
  if (value === null || value === undefined) return null;
  if (typeof value === 'number' && Number.isFinite(value)) return value;
  if (value && typeof value === 'object' && typeof value.toMillis === 'function') {
    return value.toMillis();
  }
  const parsed = Number(value);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : null;
}

function parseStopRequestDocument(docId, data) {
  const safeData = data ?? {};
  const lat = Number(safeData.latitude);
  const lng = Number(safeData.longitude);
  const finalLat =
    safeData.finalLatitude !== null && safeData.finalLatitude !== undefined
      ? Number(safeData.finalLatitude)
      : null;
  const finalLng =
    safeData.finalLongitude !== null && safeData.finalLongitude !== undefined
      ? Number(safeData.finalLongitude)
      : null;

  const status =
    safeData.status === 'APPROVED' ||
    safeData.status === 'REJECTED' ||
    safeData.status === 'PENDING'
      ? safeData.status
      : 'PENDING';

  return {
    requestId: String(safeData.requestId || docId),
    driverUid: String(safeData.driverUid || ''),
    driverId: String(safeData.driverId || ''),
    driverName: String(safeData.driverName || ''),
    busId: String(safeData.busId || ''),
    routeId: String(safeData.routeId || ''),
    proposedStopName: String(safeData.proposedStopName || ''),
    latitude: Number.isFinite(lat) ? lat : 0,
    longitude: Number.isFinite(lng) ? lng : 0,
    status,
    createdAt: toTimestampMillis(safeData.createdAt, 0),
    reviewedAt: toNullableTimestampMillis(safeData.reviewedAt),
    reviewedBy: safeData.reviewedBy ? String(safeData.reviewedBy) : null,
    adminNote: safeData.adminNote ? String(safeData.adminNote) : null,
    rejectionReason: safeData.rejectionReason ? String(safeData.rejectionReason) : null,
    finalStopName: safeData.finalStopName ? String(safeData.finalStopName) : null,
    finalLatitude: finalLat !== null && Number.isFinite(finalLat) ? finalLat : null,
    finalLongitude: finalLng !== null && Number.isFinite(finalLng) ? finalLng : null,
  };
}

// Mirrors validateStopRequestApprovalInput in src/services/stopRequestsService.ts
function validateStopRequestApprovalInput(finalStopName, finalLatitude, finalLongitude) {
  if (typeof finalStopName !== 'string' || !finalStopName.trim()) {
    return { valid: false, reason: 'Final stop name must not be empty.' };
  }
  if (
    typeof finalLatitude !== 'number' ||
    typeof finalLongitude !== 'number' ||
    !Number.isFinite(finalLatitude) ||
    !Number.isFinite(finalLongitude)
  ) {
    return { valid: false, reason: 'Latitude and Longitude must be finite numbers.' };
  }
  if (finalLatitude < -90 || finalLatitude > 90) {
    return { valid: false, reason: 'Latitude must be between -90 and 90 degrees.' };
  }
  if (finalLongitude < -180 || finalLongitude > 180) {
    return { valid: false, reason: 'Longitude must be between -180 and 180 degrees.' };
  }
  if (finalLatitude === 0 || finalLongitude === 0) {
    return { valid: false, reason: 'Latitude and Longitude must be non-zero GPS coordinates.' };
  }
  return { valid: true };
}

// Mirrors buildAppendedBusStopList in src/services/stopRequestsService.ts
function buildAppendedBusStopList(existingStops, params) {
  const safeExisting = Array.isArray(existingStops) ? existingStops : [];
  const maxOrder = safeExisting.reduce((max, stop) => {
    const orderVal =
      typeof stop?.order === 'number' && Number.isFinite(stop.order) ? stop.order : 0;
    return orderVal > max ? orderVal : max;
  }, 0);

  return [
    ...safeExisting,
    {
      stopId: params.stopId,
      name: params.name.trim(),
      latitude: params.latitude,
      longitude: params.longitude,
      order: maxOrder + 1,
      active: true,
      visibleOnMap: true,
    },
  ];
}

// --- Test 1: Document Parsing ---
console.log('--- Test 1: StopRequest Parsing ---');
const parsed = parseStopRequestDocument('req_001', {
  driverUid: 'uid_drv_1',
  driverId: 'drv_01',
  driverName: 'Ramesh Kumar',
  busId: 'BUS-03',
  routeId: 'ROUTE-03',
  proposedStopName: 'Tech Park Gate',
  latitude: 12.9716,
  longitude: 77.5946,
  status: 'PENDING',
  createdAt: { toMillis: () => 1700000000000 },
});
assert.equal(parsed.requestId, 'req_001');
assert.equal(parsed.driverName, 'Ramesh Kumar');
assert.equal(parsed.status, 'PENDING');
assert.equal(parsed.createdAt, 1700000000000);
assert.equal(parsed.reviewedAt, null);

const fallbackParsed = parseStopRequestDocument('req_002', { status: 'UNKNOWN_STATUS' });
assert.equal(fallbackParsed.status, 'PENDING');
assert.equal(fallbackParsed.latitude, 0);
console.log('  PASS: StopRequest document parsing & defaults verified');

// --- Test 2: Coordinate & Name Validation ---
console.log('\n--- Test 2: Coordinate & Stop Name Validation ---');
assert.equal(validateStopRequestApprovalInput('Main Gate', 12.9716, 77.5946).valid, true);
assert.equal(validateStopRequestApprovalInput('   ', 12.9716, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 0, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 12.9716, 0).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 0, 0).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', NaN, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', Infinity, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 91, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', -91, 77.5946).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 12.97, 181).valid, false);
assert.equal(validateStopRequestApprovalInput('Stop A', 12.97, -181).valid, false);
console.log('  PASS: WGS84 bounds, finite, non-zero, and stop name validation verified');

// --- Test 3: Duplicate Approval Prevention & BusStop Append Schema ---
console.log('\n--- Test 3: Duplicate Approval Prevention & BusStop Append Schema ---');
const mockStore = {
  stop_requests: {
    req_100: {
      requestId: 'req_100',
      routeId: 'ROUTE-01',
      proposedStopName: 'Library Circle',
      latitude: 12.975,
      longitude: 77.598,
      status: 'PENDING',
    },
  },
  routes: {
    'ROUTE-01': {
      routeId: 'ROUTE-01',
      stops: [
        {
          stopId: 'STOP-1',
          name: 'Campus Gate',
          latitude: 12.97,
          longitude: 77.59,
          order: 1,
          active: true,
          visibleOnMap: true,
        },
        {
          stopId: 'STOP-2',
          name: 'Hostel Block',
          latitude: 12.972,
          longitude: 77.593,
          order: 2,
          active: true,
          visibleOnMap: true,
        },
      ],
    },
  },
};

function simulateApproveTransaction(store, input) {
  const req = store.stop_requests[input.requestId];
  if (!req) throw new Error(`Stop request ${input.requestId} not found.`);
  if (req.status !== 'PENDING') {
    throw new Error(`Stop request ${input.requestId} has already been reviewed (${req.status}).`);
  }
  const check = validateStopRequestApprovalInput(
    input.finalStopName,
    input.finalLatitude,
    input.finalLongitude
  );
  if (!check.valid) throw new Error(check.reason);

  const route = store.routes[req.routeId];
  if (!route) throw new Error(`Route ${req.routeId} not found.`);

  const updatedStops = buildAppendedBusStopList(route.stops, {
    stopId: 'STOP-req_100',
    name: input.finalStopName,
    latitude: input.finalLatitude,
    longitude: input.finalLongitude,
  });

  route.stops = updatedStops;
  store.stop_requests[input.requestId] = {
    ...req,
    status: 'APPROVED',
    reviewedAt: 1700000005000,
    reviewedBy: input.reviewedBy,
    finalStopName: input.finalStopName.trim(),
    finalLatitude: input.finalLatitude,
    finalLongitude: input.finalLongitude,
    adminNote: input.adminNote || null,
  };
}

simulateApproveTransaction(mockStore, {
  requestId: 'req_100',
  finalStopName: 'Central Library Circle',
  finalLatitude: 12.9755,
  finalLongitude: 77.5985,
  adminNote: 'Verified pin',
  reviewedBy: 'admin_1',
});

assert.equal(mockStore.stop_requests.req_100.status, 'APPROVED');
assert.equal(mockStore.routes['ROUTE-01'].stops.length, 3);
assert.deepEqual(mockStore.routes['ROUTE-01'].stops[0].order, 1);
assert.deepEqual(mockStore.routes['ROUTE-01'].stops[1].order, 2);
assert.deepEqual(mockStore.routes['ROUTE-01'].stops[2], {
  stopId: 'STOP-req_100',
  name: 'Central Library Circle',
  latitude: 12.9755,
  longitude: 77.5985,
  order: 3,
  active: true,
  visibleOnMap: true,
});

assert.throws(
  () =>
    simulateApproveTransaction(mockStore, {
      requestId: 'req_100',
      finalStopName: 'Duplicate Attempt',
      finalLatitude: 12.9755,
      finalLongitude: 77.5985,
      reviewedBy: 'admin_2',
    }),
  /already been reviewed \(APPROVED\)/
);
console.log('  PASS: Duplicate approval blocked and BusStop append schema verified');

console.log('\nALL M3 STOP REQUESTS TESTS PASSED!');
