import assert from 'node:assert/strict';
import { formatCallableError } from './src/lib/callableError.ts';

console.log('==================================================');
console.log('RUNNING CALLABLE ERROR FORMATTING TESTS');
console.log('==================================================');

// 1. Raw Firebase internal [0] error -> human-readable + preserved code
const internalErr = Object.assign(new Error('internal [0]'), { code: 'functions/internal' });
const formattedInternal = formatCallableError(internalErr, 'Failed to create draft.');
assert.ok(
  !formattedInternal.startsWith('internal'),
  `Expected human-readable message, got: ${formattedInternal}`
);
assert.ok(
  formattedInternal.includes('[functions/internal]'),
  `Expected preserved error code, got: ${formattedInternal}`
);
console.log('  ✅ PASS: 1. Raw internal [0] mapped to clear message with [functions/internal]');

// 2. Actionable backend HttpsError message preserved + code appended
const validationErr = Object.assign(
  new Error('Academic year 2026-2027 already has a draft.'),
  { code: 'functions/already-exists' }
);
const formattedValidation = formatCallableError(validationErr);
assert.equal(
  formattedValidation,
  'Academic year 2026-2027 already has a draft. [functions/already-exists]'
);
console.log('  ✅ PASS: 2. Actionable validation message preserved with code');

// 3. Generic message with details.message extracted
const detailsErr = { code: 'functions/failed-precondition', message: 'internal', details: { message: 'Resolve 2 errors before publishing.' } };
const formattedDetails = formatCallableError(detailsErr);
assert.equal(
  formattedDetails,
  'Resolve 2 errors before publishing. [functions/failed-precondition]'
);
console.log('  ✅ PASS: 3. Structured details.message surfaced');

// 4. Unknown / null error falls back cleanly
assert.equal(formatCallableError(null, 'Fallback message.'), 'Fallback message.');
assert.equal(formatCallableError(undefined, 'Fallback message.'), 'Fallback message.');
console.log('  ✅ PASS: 4. Null/undefined falls back cleanly');

console.log('ALL CALLABLE ERROR FORMATTING TESTS PASSED!');
