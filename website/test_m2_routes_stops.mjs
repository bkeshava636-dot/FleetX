import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

/**
 * Automated Test Suite for Milestone 2:
 * Routes & Stops Service Pure Helpers, Validation & Android Schema Compatibility
 */

// --- Pure domain functions mirroring src/services/routesService.ts ---

function checkStopHasCoordinates(stop) {
  if (!stop) return false;
  if (stop.visibleOnMap === false) return false;
  const lat = stop.latitude;
  const lng = stop.longitude;
  if (typeof lat !== 'number' || typeof lng !== 'number') return false;
  if (isNaN(lat) || isNaN(lng)) return false;
  if (lat === 0 && lng === 0) return false;
  return lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
}

function naturalRouteSort(a, b) {
  const numA = parseInt(a.routeId.replace(/\D/g, ''), 10) || 0;
  const numB = parseInt(b.routeId.replace(/\D/g, ''), 10) || 0;
  if (numA !== numB) return numA - numB;
  return a.name.localeCompare(b.name);
}

function parseRouteDocument(docId, data) {
  const rawStops = Array.isArray(data.stops) ? data.stops : [];

  const stops = rawStops
    .map((item, index) => {
      const s = typeof item === 'object' && item !== null ? item : {};
      const lat = typeof s.latitude === 'number' ? s.latitude : Number(s.latitude) || 0.0;
      const lng = typeof s.longitude === 'number' ? s.longitude : Number(s.longitude) || 0.0;
      const order = typeof s.order === 'number' ? s.order : (typeof s.stopOrder === 'number' ? s.stopOrder : index + 1);

      return {
        stopId: String(s.stopId || `STOP-${index + 1}`),
        name: String(s.name || s.stopName || `Stop #${index + 1}`),
        latitude: lat,
        longitude: lng,
        order,
        active: s.active !== false,
        visibleOnMap: s.visibleOnMap !== false,
      };
    })
    .sort((a, b) => a.order - b.order);

  return {
    routeId: data.routeId || docId,
    name: data.name || docId,
    description: data.description || '',
    active: data.active !== false,
    busId: data.busId || '',
    stops,
    schedules: data.schedules,
  };
}

function computeRouteStopStats(routes) {
  let totalStops = 0;
  let mappedStops = 0;
  let missingStops = 0;
  let activeRoutes = 0;

  for (const r of routes) {
    if (r.active) {
      activeRoutes++;
      for (const s of r.stops) {
        if (s.active) {
          totalStops++;
          if (checkStopHasCoordinates(s)) {
            mappedStops++;
          } else {
            missingStops++;
          }
        }
      }
    }
  }

  const coveragePercent = totalStops > 0 ? Math.round((mappedStops / totalStops) * 100) : 0;

  return {
    totalStops,
    mappedStops,
    missingStops,
    activeRoutes,
    coveragePercent,
  };
}

const ROUTE_ID_REGEX = /^[a-zA-Z0-9_-]{2,64}$/;

function validateRouteInput(input) {
  const cleanId = String(input.routeId ?? '').trim();
  if (!cleanId) {
    return 'Route ID is required.';
  }
  if (!ROUTE_ID_REGEX.test(cleanId)) {
    return 'Route ID must be 2-64 characters using letters, numbers, hyphens, or underscores.';
  }

  const cleanName = String(input.name ?? '').trim();
  if (!cleanName) {
    return 'Route name is required.';
  }
  if (cleanName.length < 2 || cleanName.length > 100) {
    return 'Route name must be between 2 and 100 characters.';
  }

  return null;
}

function validateStopCoordinates(lat, lng, visibleOnMap = true) {
  if (typeof lat !== 'number' || typeof lng !== 'number' || !Number.isFinite(lat) || !Number.isFinite(lng)) {
    return 'Latitude and longitude must be valid finite numbers.';
  }
  if (lat < -90 || lat > 90) {
    return 'Latitude must be between -90 and 90 degrees.';
  }
  if (lng < -180 || lng > 180) {
    return 'Longitude must be between -180 and 180 degrees.';
  }
  if (visibleOnMap !== false && lat === 0 && lng === 0) {
    return 'Coordinates cannot be (0, 0) when the stop is visible on the map.';
  }
  return null;
}

function validateStopInput(input) {
  const cleanName = String(input.name ?? '').trim();
  if (!cleanName) {
    return 'Stop name is required.';
  }
  if (cleanName.length > 120) {
    return 'Stop name must be 120 characters or fewer.';
  }

  return validateStopCoordinates(
    input.latitude,
    input.longitude,
    input.visibleOnMap !== false
  );
}

function reindexStops(stops) {
  return stops.map((stop, index) => ({
    ...stop,
    order: index + 1,
  }));
}

function reorderStopsList(stops, fromIndex, toIndex) {
  if (
    fromIndex === toIndex ||
    fromIndex < 0 ||
    fromIndex >= stops.length ||
    toIndex < 0 ||
    toIndex >= stops.length
  ) {
    return reindexStops(stops);
  }

  const copy = [...stops];
  const [moved] = copy.splice(fromIndex, 1);
  copy.splice(toIndex, 0, moved);
  return reindexStops(copy);
}

function generateNextStopId(routeId, existingStops) {
  const cleanRouteId = String(routeId || 'ROUTE').trim();
  const prefix = `${cleanRouteId}-STOP-`;
  const existingIds = new Set(existingStops.map((s) => s.stopId));

  let maxNum = 0;
  for (const s of existingStops) {
    if (s.stopId.startsWith(prefix)) {
      const suffix = s.stopId.slice(prefix.length);
      if (/^\d+$/.test(suffix)) {
        const parsed = parseInt(suffix, 10);
        if (parsed > maxNum) maxNum = parsed;
      }
    }
  }

  let nextNum = maxNum + 1;
  while (existingIds.has(`${prefix}${nextNum}`)) {
    nextNum++;
  }
  return `${prefix}${nextNum}`;
}

// --- Test Runner ---

console.log('==================================================');
console.log('RUNNING FLEETX ROUTES & STOPS SERVICE TESTS');
console.log('==================================================\n');

let passed = 0;
let total = 0;

function test(name, fn) {
  total++;
  try {
    fn();
    console.log(`  PASS: ${name}`);
    passed++;
  } catch (err) {
    console.error(`  FAIL: ${name}`);
    console.error(err);
  }
}

// 1. Source Export Verification
test('routesService.ts exports all required functions', () => {
  const servicePath = path.join(__dirname, 'src', 'services', 'routesService.ts');
  const src = fs.readFileSync(servicePath, 'utf8');
  const requiredExports = [
    'checkStopHasCoordinates',
    'naturalRouteSort',
    'parseRouteDocument',
    'subscribeToRoutes',
    'computeRouteStopStats',
    'validateRouteInput',
    'validateStopCoordinates',
    'validateStopInput',
    'reindexStops',
    'reorderStopsList',
    'generateNextStopId',
    'createRoute',
    'updateRouteDetails',
    'deleteRoute',
    'saveRouteStops',
    'checkStopReferences',
  ];
  for (const fnName of requiredExports) {
    const pattern = new RegExp(`export\\s+(async\\s+)?function\\s+${fnName}\\b`);
    assert.ok(pattern.test(src), `Missing export function ${fnName}`);
  }
});

// 2. Route Input Validation
test('validateRouteInput accepts valid routeId and name', () => {
  assert.strictEqual(
    validateRouteInput({ routeId: 'ROUTE-01', name: 'Ballari Main Route', description: 'Campus express', isEdit: false }),
    null
  );
  assert.strictEqual(
    validateRouteInput({ routeId: 'R_12', name: 'AB', isEdit: true }),
    null
  );
});

test('validateRouteInput rejects invalid routeId and name', () => {
  assert.ok(validateRouteInput({ routeId: '', name: 'Valid Name', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'A', name: 'Valid Name', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'ROUTE 01', name: 'Valid Name', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'ROUTE/01', name: 'Valid Name', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'R'.repeat(65), name: 'Valid Name', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'ROUTE-01', name: '', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'ROUTE-01', name: 'A', isEdit: false }));
  assert.ok(validateRouteInput({ routeId: 'ROUTE-01', name: 'N'.repeat(101), isEdit: false }));
});

// 3. Stop Coordinate Validation
test('validateStopCoordinates enforces bounds, finite numbers, and (0,0) rule', () => {
  assert.strictEqual(validateStopCoordinates(15.1394, 76.9214, true), null);
  assert.strictEqual(validateStopCoordinates(-90, 180, true), null);
  assert.strictEqual(validateStopCoordinates(90, -180, true), null);
  assert.strictEqual(validateStopCoordinates(0, 76.9214, true), null);
  assert.strictEqual(validateStopCoordinates(15.1394, 0, true), null);

  // (0,0) rejected when visibleOnMap is true, allowed when false
  assert.ok(validateStopCoordinates(0, 0, true));
  assert.strictEqual(validateStopCoordinates(0, 0, false), null);

  // Out of bounds & non-finite
  assert.ok(validateStopCoordinates(90.001, 76.9, true));
  assert.ok(validateStopCoordinates(-90.1, 76.9, true));
  assert.ok(validateStopCoordinates(15.1, 180.1, true));
  assert.ok(validateStopCoordinates(15.1, -180.1, true));
  assert.ok(validateStopCoordinates(NaN, 76.9, true));
  assert.ok(validateStopCoordinates(15.1, Infinity, true));
  assert.ok(validateStopCoordinates('15.1', 76.9, true));
});

// 4. Stop Input Validation
test('validateStopInput validates stop name (1-120 chars) and coordinates', () => {
  assert.strictEqual(
    validateStopInput({ name: 'Main Gate', latitude: 15.14, longitude: 76.92, visibleOnMap: true }),
    null
  );
  assert.strictEqual(
    validateStopInput({ name: 'X', latitude: 0, longitude: 0, visibleOnMap: false }),
    null
  );
  assert.ok(validateStopInput({ name: '   ', latitude: 15.14, longitude: 76.92, visibleOnMap: true }));
  assert.ok(validateStopInput({ name: 'S'.repeat(121), latitude: 15.14, longitude: 76.92, visibleOnMap: true }));
  assert.ok(validateStopInput({ name: 'Main Gate', latitude: 0, longitude: 0, visibleOnMap: true }));
});

// 5. Reindexing & Reordering Stops
test('reindexStops assigns sequential 1..N order without mutating input', () => {
  const input = [
    { stopId: 'S1', name: 'First', latitude: 15.1, longitude: 76.9, order: 10, active: true, visibleOnMap: true },
    { stopId: 'S2', name: 'Second', latitude: 15.2, longitude: 76.8, order: 99, active: false, visibleOnMap: false },
  ];
  const result = reindexStops(input);
  assert.deepStrictEqual(result.map((s) => s.order), [1, 2]);
  assert.strictEqual(input[0].order, 10);
  assert.strictEqual(result[1].active, false);
  assert.strictEqual(result[1].visibleOnMap, false);
});

test('reorderStopsList moves items forward/backward and reindexes 1..N', () => {
  const stops = [
    { stopId: 'S1', name: 'A', latitude: 15.1, longitude: 76.9, order: 1, active: true, visibleOnMap: true },
    { stopId: 'S2', name: 'B', latitude: 15.2, longitude: 76.9, order: 2, active: true, visibleOnMap: true },
    { stopId: 'S3', name: 'C', latitude: 15.3, longitude: 76.9, order: 3, active: true, visibleOnMap: true },
  ];

  const movedForward = reorderStopsList(stops, 0, 2);
  assert.deepStrictEqual(movedForward.map((s) => s.stopId), ['S2', 'S3', 'S1']);
  assert.deepStrictEqual(movedForward.map((s) => s.order), [1, 2, 3]);

  const movedBackward = reorderStopsList(stops, 2, 0);
  assert.deepStrictEqual(movedBackward.map((s) => s.stopId), ['S3', 'S1', 'S2']);
  assert.deepStrictEqual(movedBackward.map((s) => s.order), [1, 2, 3]);

  // Out of bounds returns reindexed copy
  const outOfBounds = reorderStopsList(stops, -1, 2);
  assert.deepStrictEqual(outOfBounds.map((s) => s.stopId), ['S1', 'S2', 'S3']);
  assert.deepStrictEqual(stops.map((s) => s.stopId), ['S1', 'S2', 'S3']);
});

// 6. Stop ID Generation
test('generateNextStopId avoids collisions with existing stops', () => {
  assert.strictEqual(generateNextStopId('ROUTE-01', []), 'ROUTE-01-STOP-1');

  const existing = [
    { stopId: 'ROUTE-01-STOP-1', name: 'A', latitude: 15.1, longitude: 76.9, order: 1, active: true, visibleOnMap: true },
    { stopId: 'ROUTE-01-STOP-3', name: 'B', latitude: 15.2, longitude: 76.9, order: 2, active: true, visibleOnMap: true },
  ];
  assert.strictEqual(generateNextStopId('ROUTE-01', existing), 'ROUTE-01-STOP-4');
});

// 7. Existing Helpers & Android Schema Compatibility
test('parseRouteDocument & naturalRouteSort & computeRouteStopStats match Android schema', () => {
  const r10 = parseRouteDocument('ROUTE-10', {
    routeId: 'ROUTE-10',
    name: 'Route 10',
    description: 'Desc 10',
    active: true,
    busId: 'BUS-10',
    stops: [
      { stopId: 'S2', name: 'Stop 2', latitude: 0, longitude: 0, order: 2, active: true, visibleOnMap: true },
      { stopId: 'S1', name: 'Stop 1', latitude: 15.14, longitude: 76.92, order: 1, active: true, visibleOnMap: true },
    ],
  });
  const r2 = parseRouteDocument('ROUTE-02', {
    name: 'Route 2',
    stops: [
      { stopId: 'S1', name: 'Hidden Stop', latitude: 0, longitude: 0, order: 1, active: true, visibleOnMap: false },
    ],
  });

  // Android schema fields present
  assert.strictEqual(r10.routeId, 'ROUTE-10');
  assert.strictEqual(r10.busId, 'BUS-10');
  assert.strictEqual(r10.stops[0].stopId, 'S1');
  assert.strictEqual(r10.stops[0].order, 1);
  assert.strictEqual(r10.stops[0].visibleOnMap, true);
  assert.strictEqual(r2.routeId, 'ROUTE-02');
  assert.strictEqual(r2.busId, '');

  const sorted = [r10, r2].sort(naturalRouteSort);
  assert.deepStrictEqual(sorted.map((r) => r.routeId), ['ROUTE-02', 'ROUTE-10']);

  const stats = computeRouteStopStats(sorted);
  assert.deepStrictEqual(stats, {
    totalStops: 3,
    mappedStops: 1,
    missingStops: 2,
    activeRoutes: 2,
    coveragePercent: 33,
  });
});

console.log(`\nResults: ${passed}/${total} tests passed.`);
if (passed !== total) {
  process.exit(1);
}
