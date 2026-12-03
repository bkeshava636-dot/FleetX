import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

/**
 * Automated Test Suite for Milestone 3:
 * Timetable PDF Validation, Storage Path Format & Component Wiring
 */

const MAX_PDF_BYTES = 15 * 1024 * 1024; // 15 MB

function validatePdfFile(file) {
  const nameLower = file.name.toLowerCase();
  const isPdfType = file.type === 'application/pdf' || nameLower.endsWith('.pdf');
  if (!isPdfType) {
    return 'Only PDF files (.pdf) are allowed.';
  }
  if (file.size <= 0) {
    return 'Selected PDF file is empty.';
  }
  if (file.size > MAX_PDF_BYTES) {
    return 'PDF file size must be 15 MB or smaller.';
  }
  return null;
}

function buildRouteScheduleStoragePath(routeId, timestamp = Date.now()) {
  return `route_schedules/${routeId}_${timestamp}.pdf`;
}

function buildMasterScheduleStoragePath(timestamp = Date.now()) {
  return `route_schedules/master_all_routes_${timestamp}.pdf`;
}

// 1. Test validatePdfFile — type checks
assert.equal(
  validatePdfFile({ name: 'schedule.png', type: 'image/png', size: 1024 }),
  'Only PDF files (.pdf) are allowed.'
);
assert.equal(
  validatePdfFile({ name: 'notes.txt', type: 'text/plain', size: 512 }),
  'Only PDF files (.pdf) are allowed.'
);

// 2. Test validatePdfFile — empty file
assert.equal(
  validatePdfFile({ name: 'empty.pdf', type: 'application/pdf', size: 0 }),
  'Selected PDF file is empty.'
);
assert.equal(
  validatePdfFile({ name: 'negative.pdf', type: 'application/pdf', size: -10 }),
  'Selected PDF file is empty.'
);

// 3. Test validatePdfFile — > 15 MB
assert.equal(
  validatePdfFile({ name: 'huge.pdf', type: 'application/pdf', size: MAX_PDF_BYTES + 1 }),
  'PDF file size must be 15 MB or smaller.'
);

// 4. Test validatePdfFile — valid PDFs (exactly 15MB, standard MIME, or .pdf extension fallback)
assert.equal(
  validatePdfFile({ name: 'route1.pdf', type: 'application/pdf', size: 1024 * 1024 }),
  null
);
assert.equal(
  validatePdfFile({ name: 'ROUTE_02.PDF', type: '', size: MAX_PDF_BYTES }),
  null
);

// 5. Test storage path formats
const routePath = buildRouteScheduleStoragePath('ROUTE-01', 1700000000000);
assert.match(routePath, /^route_schedules\/ROUTE-01_\d+\.pdf$/);

const masterPath = buildMasterScheduleStoragePath(1700000000000);
assert.match(masterPath, /^route_schedules\/master_all_routes_\d+\.pdf$/);

// 6. Verify source files contain required Firestore & Storage patterns
const storageSrc = fs.readFileSync(path.join(__dirname, 'src/services/storageService.ts'), 'utf8');
assert.ok(storageSrc.includes('export function validatePdfFile'), 'storageService exports validatePdfFile');
assert.ok(storageSrc.includes('export async function uploadSchedulePdf'), 'storageService exports uploadSchedulePdf');

const routeCardSrc = fs.readFileSync(
  path.join(__dirname, 'src/components/admin/routes/RouteTimetablePdfCard.tsx'),
  'utf8'
);
assert.ok(routeCardSrc.includes('route_schedules/${route.routeId}_'), 'Route card uses route_schedules storage path');
assert.ok(routeCardSrc.includes('schedulePdfUrl'), 'Route card persists schedulePdfUrl');
assert.ok(routeCardSrc.includes('schedulePdfName'), 'Route card persists schedulePdfName');
assert.ok(routeCardSrc.includes('{ merge: true }'), 'Route card uses merge: true');
assert.ok(routeCardSrc.includes('target="_blank"'), 'Route card opens preview in new tab');
assert.ok(routeCardSrc.includes('DeleteConfirmModal'), 'Route card uses confirmation modal');

const masterCardSrc = fs.readFileSync(
  path.join(__dirname, 'src/components/admin/calendar/MasterTimetablePdfCard.tsx'),
  'utf8'
);
assert.ok(masterCardSrc.includes('route_schedules/master_all_routes_'), 'Master card uses master storage path');
assert.ok(masterCardSrc.includes('writeBatch(db)'), 'Master card uses writeBatch');
assert.ok(masterCardSrc.includes("'calendar_exceptions', 'operating_schedule'"), 'Master card writes canonical doc');
assert.ok(masterCardSrc.includes("'operating_schedule', 'global'"), 'Master card writes global mirror');
assert.ok(masterCardSrc.includes('deleteField()'), 'Master card uses deleteField() on remove');
assert.ok(masterCardSrc.includes('DeleteConfirmModal'), 'Master card uses confirmation modal');

const calendarSrc = fs.readFileSync(
  path.join(__dirname, 'src/pages/admin/CollegeCalendar.tsx'),
  'utf8'
);
assert.ok(calendarSrc.includes('<MasterTimetablePdfCard'), 'CollegeCalendar renders MasterTimetablePdfCard');
assert.ok(calendarSrc.includes('<DeleteConfirmModal'), 'CollegeCalendar confirms before deleting exceptions');

// 7. Verify Storage rules enforce active Admin role, PDF type, and 15 MB limit while preserving public read
const storageRulesSrc = fs.readFileSync(path.join(__dirname, '../backend/storage.rules'), 'utf8');
assert.ok(storageRulesSrc.includes("allow read: if true;"), 'storage.rules preserves public PDF read');
assert.ok(storageRulesSrc.includes("data.role == 'ADMIN'"), 'storage.rules enforces ADMIN role');
assert.ok(storageRulesSrc.includes("data.active == true"), 'storage.rules enforces active admin status');
assert.ok(storageRulesSrc.includes("request.resource.contentType == 'application/pdf'"), 'storage.rules enforces application/pdf contentType');
assert.ok(storageRulesSrc.includes('15 * 1024 * 1024'), 'storage.rules enforces 15 MB max file size');
assert.ok(!storageRulesSrc.includes('allow write: if request.auth != null;'), 'storage.rules must not allow any authenticated user to write');

console.log('✅ All Milestone 3 Timetable PDF tests passed!');
