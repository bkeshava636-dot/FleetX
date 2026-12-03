import { httpsCallable } from 'firebase/functions';
import { functions } from '../lib/firebase';
import { Route } from '../types/admin';

export interface MigrationMasterStop {
  stopId: string;
  name: string;
  normalizedName: string;
  aliases: string[];
  legacyStopIds: string[];
  latitude: number | null;
  longitude: number | null;
  address?: string;
  active: boolean;
  needsReview: boolean;
  reviewReason: string | null;
}

export interface MigrationRouteUpdate {
  routeId: string;
  stops: Array<{
    stopId: string;
    masterStopId?: string;
    name?: string;
    order?: number;
    latitude?: number | null;
    longitude?: number | null;
  }>;
}

export interface MigrationAmbiguousDuplicate {
  routeId: string;
  stopId?: string;
  name: string;
  lat?: number;
  lng?: number;
  reason: string;
}

export interface MigrationFuzzyDuplicate {
  stopA: string;
  nameA: string;
  stopB: string;
  nameB: string;
  similarity: number;
}

export interface StopMigrationSummary {
  totalRoutes: number;
  totalEmbeddedStops: number;
  proposedMasterStops: number;
  newMasterStopsCount: number;
  coordinateBearingStops: number;
  missingCoordinateStops: number;
  mergedDuplicateCount: number;
  potentialFuzzyDuplicatesCount: number;
  ambiguousDuplicatesCount: number;
  routesToUpdateCount: number;
}

export interface StopMigrationDryRunResult {
  dryRun: true;
  summary: StopMigrationSummary;
  newMasterStops: MigrationMasterStop[];
  ambiguousDuplicates: MigrationAmbiguousDuplicate[];
  potentialFuzzyDuplicates: MigrationFuzzyDuplicate[];
  routeUpdates: MigrationRouteUpdate[];
}

export interface StopMigrationExecuteResult {
  dryRun: false;
  summary: StopMigrationSummary;
  ambiguousDuplicates: MigrationAmbiguousDuplicate[];
  potentialFuzzyDuplicates: MigrationFuzzyDuplicate[];
}

export interface CoordinateSafetyReport {
  isSafe: boolean;
  validCoordinatesCount: number;
  missingCoordinatesCount: number;
  invalidCoordinatesCount: number;
  zeroZeroCount: number;
  needsReviewCount: number;
  missingReviewFlagFailures: number;
  issues: string[];
}

export function computeRouteStateFingerprint(routes: Route[], masterStopsCount: number): string {
  const parts = routes
    .slice()
    .sort((a, b) => a.routeId.localeCompare(b.routeId))
    .map((r) => {
      const stopParts = (r.stops || []).map(
        (s) => `${s.stopId}:${s.masterStopId || ''}:${s.latitude ?? 'null'}:${s.longitude ?? 'null'}`
      );
      return `${r.routeId}[${stopParts.join(',')}]`;
    });
  return `m=${masterStopsCount}|${parts.join(';')}`;
}

export function validateMigrationDryRunResponse(raw: unknown): {
  result: StopMigrationDryRunResult;
  safety: CoordinateSafetyReport;
} {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Invalid dry-run response: empty payload.');
  }
  const data = raw as Partial<StopMigrationDryRunResult>;
  if (data.dryRun !== true || !data.summary || !Array.isArray(data.newMasterStops) || !Array.isArray(data.routeUpdates)) {
    throw new Error('Invalid dry-run response: missing required summary, newMasterStops, or routeUpdates fields.');
  }

  let validCoordinatesCount = 0;
  let missingCoordinatesCount = 0;
  let invalidCoordinatesCount = 0;
  let zeroZeroCount = 0;
  let needsReviewCount = 0;
  let missingReviewFlagFailures = 0;
  const issues: string[] = [];

  for (const m of data.newMasterStops) {
    if (m.needsReview) needsReviewCount++;

    const lat = m.latitude;
    const lng = m.longitude;

    if (lat === null && lng === null) {
      missingCoordinatesCount++;
      if (!m.needsReview) {
        missingReviewFlagFailures++;
        issues.push(`${m.stopId}: missing coordinates must set needsReview=true.`);
      }
      continue;
    }

    if (lat === 0 && lng === 0) {
      zeroZeroCount++;
      invalidCoordinatesCount++;
      issues.push(`${m.stopId}: contains forbidden (0, 0) coordinates.`);
      continue;
    }

    if (
      typeof lat !== 'number' ||
      typeof lng !== 'number' ||
      !Number.isFinite(lat) ||
      !Number.isFinite(lng) ||
      lat < -90 ||
      lat > 90 ||
      lng < -180 ||
      lng > 180
    ) {
      invalidCoordinatesCount++;
      issues.push(`${m.stopId}: invalid coordinates (${String(lat)}, ${String(lng)}).`);
      continue;
    }

    validCoordinatesCount++;
  }

  const ambiguous = Array.isArray(data.ambiguousDuplicates) ? data.ambiguousDuplicates : [];
  if (ambiguous.length > 0) {
    issues.push(`${ambiguous.length} ambiguous duplicate(s) require manual resolution before execution.`);
  }

  const isSafe =
    invalidCoordinatesCount === 0 &&
    zeroZeroCount === 0 &&
    missingReviewFlagFailures === 0 &&
    ambiguous.length === 0;

  return {
    result: {
      dryRun: true,
      summary: data.summary,
      newMasterStops: data.newMasterStops,
      ambiguousDuplicates: ambiguous,
      potentialFuzzyDuplicates: Array.isArray(data.potentialFuzzyDuplicates) ? data.potentialFuzzyDuplicates : [],
      routeUpdates: data.routeUpdates,
    },
    safety: {
      isSafe,
      validCoordinatesCount,
      missingCoordinatesCount,
      invalidCoordinatesCount,
      zeroZeroCount,
      needsReviewCount,
      missingReviewFlagFailures,
      issues,
    },
  };
}

export function formatMigrationError(err: unknown): string {
  const code = (err as { code?: string })?.code || '';
  const msg = err instanceof Error ? err.message : String(err || 'Unexpected error');

  if (code.includes('unauthenticated')) {
    return 'Your administrator session has expired. Please sign in again.';
  }
  if (code.includes('permission-denied')) {
    return 'Access denied: only active administrators can run Stop Master migration.';
  }
  if (code.includes('unavailable')) {
    return 'Migration service is temporarily unavailable. Please retry shortly.';
  }
  if (code.includes('deadline-exceeded') || msg.toLowerCase().includes('timeout')) {
    return 'Migration request timed out. Inspect current Stop Master and route state before retrying.';
  }
  return msg || 'Failed to communicate with migrateStopsToMaster.';
}

export async function runStopMigrationDryRun(timeoutMs = 30000): Promise<{
  result: StopMigrationDryRunResult;
  safety: CoordinateSafetyReport;
}> {
  const callable = httpsCallable<{ dryRun: true }, StopMigrationDryRunResult>(
    functions,
    'migrateStopsToMaster',
    { timeout: timeoutMs }
  );
  const response = await callable({ dryRun: true });
  return validateMigrationDryRunResponse(response.data);
}

export async function executeStopMasterMigration(timeoutMs = 60000): Promise<StopMigrationExecuteResult> {
  const callable = httpsCallable<{ dryRun: false }, StopMigrationExecuteResult>(
    functions,
    'migrateStopsToMaster',
    { timeout: timeoutMs }
  );
  const response = await callable({ dryRun: false });
  const data = response.data;
  if (!data || data.dryRun !== false || !data.summary) {
    throw new Error('Unexpected response from migrateStopsToMaster execution.');
  }
  return data;
}
