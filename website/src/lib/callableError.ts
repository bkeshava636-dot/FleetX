/**
 * Formats Firebase Cloud Functions callable errors (and generic Errors) into
 * human-readable messages while preserving the Firebase error code for debugging.
 */

interface CallableErrorLike {
  code?: unknown;
  message?: unknown;
  details?: unknown;
}

const GENERIC_RAW_MESSAGES = new Set([
  '',
  'internal',
  'internal [0]',
  'unknown',
  'unavailable',
  'not-found',
  'permission-denied',
  'unauthenticated',
  'failed-precondition',
  'invalid-argument',
  'already-exists',
  'deadline-exceeded',
]);

const CODE_MESSAGES: Record<string, string> = {
  'functions/internal': 'Server or emulator endpoint unreachable / returned an internal error. Check that Cloud Functions are running and try again.',
  internal: 'Server or emulator endpoint unreachable / returned an internal error. Check that Cloud Functions are running and try again.',
  'functions/unavailable': 'Service is temporarily unavailable. Please retry in a moment.',
  unavailable: 'Service is temporarily unavailable. Please retry in a moment.',
  'functions/not-found': 'Requested Cloud Function or record was not found.',
  'not-found': 'Requested Cloud Function or record was not found.',
  'functions/permission-denied': 'Permission denied. Admin privileges are required for this action.',
  'permission-denied': 'Permission denied. Admin privileges are required for this action.',
  'functions/unauthenticated': 'Your session has expired. Please sign in again.',
  unauthenticated: 'Your session has expired. Please sign in again.',
  'functions/failed-precondition': 'Precondition failed. Complete required prior steps before retrying.',
  'failed-precondition': 'Precondition failed. Complete required prior steps before retrying.',
  'functions/invalid-argument': 'Invalid input provided. Please review your entries and try again.',
  'invalid-argument': 'Invalid input provided. Please review your entries and try again.',
  'functions/already-exists': 'A matching record already exists.',
  'already-exists': 'A matching record already exists.',
  'functions/deadline-exceeded': 'The request timed out. Please try again.',
  'deadline-exceeded': 'The request timed out. Please try again.',
};

function extractDetailsMessage(details: unknown): string | null {
  if (typeof details === 'string' && details.trim()) {
    return details.trim();
  }
  if (details && typeof details === 'object' && 'message' in details) {
    const m = (details as { message?: unknown }).message;
    if (typeof m === 'string' && m.trim()) return m.trim();
  }
  return null;
}

export function formatCallableError(err: unknown, fallback = 'Request failed. Please try again.'): string {
  if (!err) return fallback;

  const obj = typeof err === 'object' ? (err as CallableErrorLike) : null;
  const rawCode = obj && typeof obj.code === 'string' ? obj.code.trim() : '';
  const rawMessage =
    err instanceof Error
      ? err.message.trim()
      : obj && typeof obj.message === 'string'
        ? obj.message.trim()
        : typeof err === 'string'
          ? err.trim()
          : '';
  const detailMsg = obj ? extractDetailsMessage(obj.details) : null;

  const normalizedMsg = rawMessage.toLowerCase();
  const isGenericRaw = GENERIC_RAW_MESSAGES.has(normalizedMsg) || /^internal\s*\[\d+\]$/i.test(rawMessage);

  let readable = '';
  if (!isGenericRaw && rawMessage) {
    readable = rawMessage;
  } else if (detailMsg) {
    readable = detailMsg;
  } else if (rawCode && CODE_MESSAGES[rawCode]) {
    readable = CODE_MESSAGES[rawCode];
  } else {
    readable = fallback;
  }

  if (rawCode && !readable.includes(`[${rawCode}]`)) {
    return `${readable} [${rawCode}]`;
  }
  return readable;
}
