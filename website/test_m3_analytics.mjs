import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

console.log('==================================================');
console.log('RUNNING M3 ANALYTICS & ADMIN UX TESTS');
console.log('==================================================');

const analyticsPath = path.join(process.cwd(), 'src/pages/admin/AnalyticsReports.tsx');
const dashboardPath = path.join(process.cwd(), 'src/pages/admin/AdminDashboard.tsx');
const busSwapsPath = path.join(process.cwd(), 'src/pages/admin/BusSwaps.tsx');
const tempAssignPath = path.join(process.cwd(), 'src/pages/admin/TemporaryAssignments.tsx');

const analyticsSrc = fs.readFileSync(analyticsPath, 'utf8');
const dashboardSrc = fs.readFileSync(dashboardPath, 'utf8');
const busSwapsSrc = fs.readFileSync(busSwapsPath, 'utf8');
const tempAssignSrc = fs.readFileSync(tempAssignPath, 'utf8');

// ---------------------------------------------------------------------------
// Pure calculation helpers mirrored from AnalyticsReports.tsx
// ---------------------------------------------------------------------------
function getIsoDateDaysAgo(days, nowMs = Date.now()) {
  const d = new Date(nowMs - days * 24 * 60 * 60 * 1000);
  return d.toISOString().slice(0, 10);
}

function computeActiveUsersSince(installations, days, nowMs = Date.now()) {
  const cutoffDate = getIsoDateDaysAgo(days, nowMs);
  const count = installations.filter((inst) => {
    const date = (inst.lastActiveDate || '').trim();
    return /^\d{4}-\d{2}-\d{2}$/.test(date) && date >= cutoffDate;
  }).length;
  return { count, cutoffDate };
}

function aggregateFeatureEvents(dailyStats) {
  const counts = new Map();
  dailyStats.forEach((daily) => {
    if (!daily.events) return;
    Object.entries(daily.events).forEach(([event, rawCount]) => {
      const n = Number(rawCount) || 0;
      if (n <= 0) return;
      counts.set(event, (counts.get(event) || 0) + n);
    });
  });

  return Array.from(counts.entries())
    .sort((a, b) => b[1] - a[1] || a[0].localeCompare(b[0]))
    .map(([event, count]) => ({ event, count }));
}

function computeVersionDistribution(installations, dailyStats) {
  const deviceCounts = new Map();
  installations.forEach((inst) => {
    const ver = (inst.appVersion || 'unknown').trim() || 'unknown';
    deviceCounts.set(ver, (deviceCounts.get(ver) || 0) + 1);
  });

  const pingCounts = new Map();
  dailyStats.forEach((daily) => {
    if (!daily.versions) return;
    Object.entries(daily.versions).forEach(([ver, rawCount]) => {
      const cleanVer = (ver || 'unknown').trim() || 'unknown';
      const n = Number(rawCount) || 0;
      if (n <= 0) return;
      pingCounts.set(cleanVer, (pingCounts.get(cleanVer) || 0) + n);
    });
  });

  const allVersions = new Set([...deviceCounts.keys(), ...pingCounts.keys()]);
  const totalDevices = installations.length;

  return Array.from(allVersions)
    .map((version) => {
      const deviceCount = deviceCounts.get(version) || 0;
      const activePings = pingCounts.get(version) || 0;
      const devicePercent =
        totalDevices > 0 ? Math.round((deviceCount / totalDevices) * 100) : 0;
      return { version, deviceCount, devicePercent, activePings };
    })
    .sort(
      (a, b) =>
        b.deviceCount - a.deviceCount ||
        b.activePings - a.activePings ||
        a.version.localeCompare(b.version)
    );
}

// 1. Test WAU (7d) & MAU (30d) computation from student_installations.lastActiveDate
const fixedNow = Date.parse('2026-11-26T12:00:00Z');
const installations = [
  { installationId: '1', appVersion: '1.2.0', lastActiveDate: '2026-11-26' }, // today (7d & 30d)
  { installationId: '2', appVersion: '1.2.0', lastActiveDate: '2026-11-19' }, // exact 7dAgo (7d & 30d)
  { installationId: '3', appVersion: '1.1.0', lastActiveDate: '2026-11-18' }, // 8d ago (30d only)
  { installationId: '4', appVersion: '1.1.0', lastActiveDate: '2026-10-27' }, // exact 30dAgo (30d only)
  { installationId: '5', appVersion: '1.0.0', lastActiveDate: '2026-10-26' }, // 31d ago (neither)
  { installationId: '6', appVersion: '1.0.0', lastActiveDate: '' },           // invalid (neither)
  { installationId: '7', appVersion: '1.2.0', lastActiveDate: 'invalid' },    // invalid (neither)
];

const wau = computeActiveUsersSince(installations, 7, fixedNow);
assert.equal(wau.cutoffDate, '2026-11-19');
assert.equal(wau.count, 2, '7-day WAU should count only valid dates >= 7dAgo');

const mau = computeActiveUsersSince(installations, 30, fixedNow);
assert.equal(mau.cutoffDate, '2026-10-27');
assert.equal(mau.count, 4, '30-day MAU should count only valid dates >= 30dAgo');
console.log('  ✅ PASS: 7-day WAU and 30-day MAU cohort calculations');

// 2. Test Feature Usage Events aggregation & sorting
const dailyStats = [
  {
    date: '2026-11-26',
    events: { app_opened: 120, live_tracking_opened: 95, stop_selected: 40, zero_event: 0 },
    versions: { '1.2.0': 100, '1.1.0': 20 },
  },
  {
    date: '2026-11-25',
    events: { app_opened: 80, live_tracking_opened: 110, bus_details_viewed: 55 },
    versions: { '1.2.0': 60, '1.0.0': 20 },
  },
];

const eventsAgg = aggregateFeatureEvents(dailyStats);
assert.deepEqual(eventsAgg, [
  { event: 'live_tracking_opened', count: 205 },
  { event: 'app_opened', count: 200 },
  { event: 'bus_details_viewed', count: 55 },
  { event: 'stop_selected', count: 40 },
]);
console.log('  ✅ PASS: Feature Usage Events aggregation and descending sort');

// 3. Test App Version Distribution (installations + versions map)
const versionDist = computeVersionDistribution(installations, dailyStats);
assert.deepEqual(versionDist, [
  { version: '1.2.0', deviceCount: 3, devicePercent: 43, activePings: 160 },
  { version: '1.0.0', deviceCount: 2, devicePercent: 29, activePings: 20 },
  { version: '1.1.0', deviceCount: 2, devicePercent: 29, activePings: 20 },
]);
console.log('  ✅ PASS: App Version Distribution combines installations & daily pings');

// 4. Verify UI source contracts
assert.ok(
  analyticsSrc.includes('computeActiveUsersSince') &&
    analyticsSrc.includes('aggregateFeatureEvents') &&
    analyticsSrc.includes('computeVersionDistribution') &&
    analyticsSrc.includes('eventsSummary') &&
    analyticsSrc.includes('[7, 14, 30]'),
  'AnalyticsReports.tsx must implement WAU/MAU, events, versions, 7D/14D/30D selector, and CSV eventsSummary'
);
assert.ok(
  dashboardSrc.includes('/admin/stop-requests') &&
    dashboardSrc.includes('/admin/bus-swaps') &&
    dashboardSrc.includes('/admin/temporary-assignments') &&
    !dashboardSrc.includes('v1.0.45'),
  'AdminDashboard.tsx must link stop-requests, bus-swaps, temporary-assignments, and remove v1.0.45'
);
assert.ok(
  busSwapsSrc.includes('pendingAction') &&
    busSwapsSrc.includes('Confirm Resolve') &&
    busSwapsSrc.includes('Confirm Cancel'),
  'BusSwaps.tsx must render confirmation modal before Resolve/Cancel'
);
assert.ok(
  tempAssignSrc.includes('pendingCancel') &&
    tempAssignSrc.includes('Confirm Cancel'),
  'TemporaryAssignments.tsx must render confirmation modal before Cancel'
);
console.log('  ✅ PASS: AnalyticsReports, AdminDashboard, BusSwaps, TemporaryAssignments contracts verified');
console.log('ALL M3 ANALYTICS & UX TESTS PASSED!');
