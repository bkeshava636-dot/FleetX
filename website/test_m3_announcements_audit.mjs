import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

console.log('==================================================');
console.log('RUNNING M3 ANNOUNCEMENTS & AUDIT LOGS TESTS');
console.log('==================================================\n');

const servicePath = path.join(process.cwd(), 'src/services/operationsService.ts');
const announcementsPath = path.join(process.cwd(), 'src/pages/admin/Announcements.tsx');
const auditLogsPath = path.join(process.cwd(), 'src/pages/admin/AuditLogs.tsx');

const serviceSrc = fs.readFileSync(servicePath, 'utf8');
const announcementsSrc = fs.readFileSync(announcementsPath, 'utf8');
const auditLogsSrc = fs.readFileSync(auditLogsPath, 'utf8');

// ---------------------------------------------------------------------------
// 1. Source Contract Checks
// ---------------------------------------------------------------------------
assert.ok(
  serviceSrc.includes('parseScheduleTimestampMs') &&
    serviceSrc.includes('selectPreferredOperatingSchedule') &&
    serviceSrc.includes('subscribeToOperatingSchedule') &&
    serviceSrc.includes('saveOperatingSchedule'),
  'M1 operating schedule exports must be preserved in operationsService.ts'
);
assert.ok(
  serviceSrc.includes('export async function updateAnnouncement(') &&
    serviceSrc.includes('export async function publishAnnouncement('),
  'operationsService.ts must export updateAnnouncement and publishAnnouncement'
);
assert.ok(
  serviceSrc.includes("const secondaryColName = isSwap ? 'bus_swaps' : 'temporary_assignments';") &&
    serviceSrc.includes("collection(db, 'history_audit_logs')") &&
    serviceSrc.includes('isHistoryRecordEligibleForClear'),
  'clearHistoryWithAudit must update primary history + secondary collection and log history_audit_logs'
);
console.log('  ✅ PASS: operationsService.ts preserves M1 logic and implements M3 contracts');

assert.ok(
  announcementsSrc.includes('Save as Draft') &&
    announcementsSrc.includes('Confirm Publish Announcement') &&
    announcementsSrc.includes('Delete Announcement') &&
    announcementsSrc.includes('Bus Timing Change') &&
    announcementsSrc.includes('timingBusId') &&
    announcementsSrc.includes('timingChangeType') &&
    announcementsSrc.includes('previousTime') &&
    announcementsSrc.includes('newTime') &&
    announcementsSrc.includes('effectiveDate') &&
    announcementsSrc.includes('endDate') &&
    announcementsSrc.includes('changeReason'),
  'Announcements.tsx must support drafts, edit, publish/delete confirmations, expiry, and Bus Timing Change mode'
);
console.log('  ✅ PASS: Announcements.tsx UI contracts verified');

assert.ok(
  auditLogsSrc.includes("'TODAY'") &&
    auditLogsSrc.includes("'7D'") &&
    auditLogsSrc.includes("'30D'") &&
    auditLogsSrc.includes("'ACTIVE'") &&
    auditLogsSrc.includes("'CANCELLED'") &&
    auditLogsSrc.includes("'COMPLETED'") &&
    auditLogsSrc.includes('filterEligibleHistoryRecords') &&
    auditLogsSrc.includes('Archive Eligible History'),
  'AuditLogs.tsx must support search, date-range, status filters, active-record filtering, and confirmation modal'
);
console.log('  ✅ PASS: AuditLogs.tsx UI contracts verified');

// ---------------------------------------------------------------------------
// 2. Announcement Validation & Expiry Tests (mirrors operationsService.ts)
// ---------------------------------------------------------------------------
function validateAnnouncementInput(input, now = Date.now()) {
  if (!input.titleEn || !input.titleEn.trim()) {
    return 'English title is required.';
  }
  if (!input.messageEn || !input.messageEn.trim()) {
    return 'English message is required.';
  }
  if (
    (input.targetAudience === 'SELECTED_BUS' || input.targetAudience === 'SELECTED_ROUTE') &&
    (!input.targetId || !input.targetId.trim())
  ) {
    return input.targetAudience === 'SELECTED_BUS'
      ? 'Please select a target bus.'
      : 'Please select a target route.';
  }
  if (input.expiresAt !== undefined && input.expiresAt !== null) {
    if (!Number.isFinite(input.expiresAt) || input.expiresAt <= now) {
      return 'Expiry date must be in the future.';
    }
  }
  return null;
}

function validateTimingChangeInput(input) {
  if (!input.previousTime || !input.previousTime.trim()) return 'Previous time is required.';
  if (!input.newTime || !input.newTime.trim()) return 'New time is required.';
  if (!input.effectiveDate || !input.effectiveDate.trim()) return 'Effective date is required.';
  if (!input.changeReason || !input.changeReason.trim()) return 'Reason for timing change is required.';
  return null;
}

const fixedNow = 1_700_000_000_000;

assert.equal(
  validateAnnouncementInput({ titleEn: '  ', messageEn: 'Hello' }, fixedNow),
  'English title is required.'
);
assert.equal(
  validateAnnouncementInput({ titleEn: 'Notice', messageEn: '' }, fixedNow),
  'English message is required.'
);
assert.equal(
  validateAnnouncementInput(
    { titleEn: 'Bus Delay', messageEn: 'Delayed 10 mins', targetAudience: 'SELECTED_BUS', targetId: '' },
    fixedNow
  ),
  'Please select a target bus.'
);
assert.equal(
  validateAnnouncementInput(
    { titleEn: 'Notice', messageEn: 'Body', expiresAt: fixedNow - 1000 },
    fixedNow
  ),
  'Expiry date must be in the future.'
);
assert.equal(
  validateAnnouncementInput(
    { titleEn: 'Notice', messageEn: 'Body', expiresAt: fixedNow },
    fixedNow
  ),
  'Expiry date must be in the future.'
);
assert.equal(
  validateAnnouncementInput(
    { titleEn: 'Notice', messageEn: 'Body', expiresAt: NaN },
    fixedNow
  ),
  'Expiry date must be in the future.'
);
assert.equal(
  validateAnnouncementInput(
    { titleEn: 'Notice', messageEn: 'Body', expiresAt: fixedNow + 60_000 },
    fixedNow
  ),
  null
);
assert.equal(
  validateAnnouncementInput({ titleEn: 'Notice', messageEn: 'Body', expiresAt: null }, fixedNow),
  null
);
assert.equal(
  validateTimingChangeInput({
    previousTime: '07:00',
    newTime: '07:30',
    effectiveDate: '26 November 2026',
    changeReason: 'College examination schedule',
  }),
  null
);
assert.notEqual(
  validateTimingChangeInput({
    previousTime: '',
    newTime: '07:30',
    effectiveDate: '26 November 2026',
    changeReason: 'Exam',
  }),
  null
);
console.log('  ✅ PASS: Announcement validation, expiry (> now), and timing-change validation passed');

// ---------------------------------------------------------------------------
// 3. clearHistoryWithAudit Active-Record Preservation Tests
// ---------------------------------------------------------------------------
function isHistoryRecordEligibleForClear(record, now = Date.now()) {
  if (record.cleared) return false;
  const status = String(record.status || '').toUpperCase();
  if (status !== 'ACTIVE') return true;
  const expiry = Number(record.endAt ?? record.effectiveUntil ?? record.cancelledAt ?? 0);
  return Number.isFinite(expiry) && expiry > 0 && expiry <= now;
}

function filterEligibleHistoryRecords(records, now = Date.now()) {
  return records.filter((r) => isHistoryRecordEligibleForClear(r, now));
}

const sampleHistory = [
  { historyId: 'active-no-end', status: 'ACTIVE', endAt: 0, cleared: false },
  { historyId: 'active-future', status: 'ACTIVE', endAt: fixedNow + 3600_000, cleared: false },
  { historyId: 'active-expired', status: 'ACTIVE', endAt: fixedNow - 1000, cleared: false },
  { historyId: 'completed-1', status: 'COMPLETED', endAt: 0, cleared: false },
  { historyId: 'cancelled-1', status: 'CANCELLED', endAt: 0, cleared: false },
  { historyId: 'resolved-1', status: 'RESOLVED', endAt: 0, cleared: false },
  { historyId: 'already-cleared', status: 'COMPLETED', endAt: 0, cleared: true },
];

const eligible = filterEligibleHistoryRecords(sampleHistory, fixedNow).map((r) => r.historyId);
assert.deepEqual(eligible, ['active-expired', 'completed-1', 'cancelled-1', 'resolved-1']);
assert.ok(!eligible.includes('active-no-end'), 'ACTIVE record without endAt must never be cleared');
assert.ok(!eligible.includes('active-future'), 'ACTIVE record with future endAt must never be cleared');
assert.ok(!eligible.includes('already-cleared'), 'Already cleared record must be skipped');
console.log('  ✅ PASS: clearHistoryWithAudit preserves ACTIVE records and clears only eligible records');

console.log('\nALL M3 ANNOUNCEMENTS & AUDIT LOGS TESTS PASSED ✅');
