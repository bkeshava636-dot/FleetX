import {
  collection,
  onSnapshot,
  QuerySnapshot,
  DocumentData,
} from 'firebase/firestore';
import { httpsCallable } from 'firebase/functions';
import { db, functions } from '../lib/firebase';
import {
  AnnualAllocation,
  AllocationPublication,
  AnnualProposedRoute,
  ExtractedAllocationRoute,
} from '../types/admin';

function parseAllocationDoc(id: string, data: DocumentData): AnnualAllocation {
  return {
    allocationId: String(data.allocationId || id),
    academicYear: String(data.academicYear || ''),
    academicYearKey: String(data.academicYearKey || data.academicYear || ''),
    effectiveFrom: String(data.effectiveFrom || ''),
    effectiveTo: data.effectiveTo ? String(data.effectiveTo) : null,
    status: data.status || 'DRAFT',
    version: Number(data.version) || 1,
    parentAllocationId: data.parentAllocationId ? String(data.parentAllocationId) : null,
    sourceDocument: data.sourceDocument || null,
    proposedRoutes: Array.isArray(data.proposedRoutes) ? data.proposedRoutes : [],
    extractedRoutes: Array.isArray(data.extractedRoutes) ? data.extractedRoutes : [],
    matchingSummary: data.matchingSummary || null,
    matchingMetadata: data.matchingMetadata || null,
    matchingResults: Array.isArray(data.matchingResults) ? data.matchingResults : [],
    validationReport: data.validationReport || null,
    validationHistory: Array.isArray(data.validationHistory) ? data.validationHistory : [],
    notes: String(data.notes || ''),
    createdAt: Number(data.createdAt) || 0,
    updatedAt: Number(data.updatedAt) || 0,
    createdBy: String(data.createdBy || ''),
    createdByName: data.createdByName ? String(data.createdByName) : undefined,
    updatedBy: data.updatedBy ? String(data.updatedBy) : undefined,
  };
}

function parsePublicationDoc(id: string, data: DocumentData): AllocationPublication {
  return {
    publicationId: String(data.publicationId || id),
    academicYear: String(data.academicYear || ''),
    allocationId: String(data.allocationId || ''),
    allocationVersion: Number(data.allocationVersion) || 1,
    publicationStatus: data.publicationStatus || 'PENDING',
    approvedBy: String(data.approvedBy || ''),
    approvedByName: data.approvedByName ? String(data.approvedByName) : undefined,
    approvedAt: Number(data.approvedAt) || 0,
    publishedAt: data.publishedAt ? Number(data.publishedAt) : null,
    publicationResult: data.publicationResult ? String(data.publicationResult) : null,
    reconciliationStatus: data.reconciliationStatus || 'NOT_STARTED',
    previousPublicationId: data.previousPublicationId
      ? String(data.previousPublicationId)
      : null,
  };
}

export function subscribeToAnnualAllocations(
  onData: (allocations: AnnualAllocation[]) => void,
  onError: (error: Error) => void
): () => void {
  const ref = collection(db, 'annual_allocations');
  return onSnapshot(
    ref,
    (snapshot: QuerySnapshot<DocumentData>) => {
      const items = snapshot.docs.map((d) => parseAllocationDoc(d.id, d.data()));
      items.sort((a, b) => {
        if (b.academicYear !== a.academicYear) {
          return b.academicYear.localeCompare(a.academicYear);
        }
        return b.version - a.version;
      });
      onData(items);
    },
    (err) => onError(err)
  );
}

export function subscribeToAllocationPublications(
  onData: (publications: AllocationPublication[]) => void,
  onError: (error: Error) => void
): () => void {
  const ref = collection(db, 'allocation_publications');
  return onSnapshot(
    ref,
    (snapshot: QuerySnapshot<DocumentData>) => {
      const items = snapshot.docs.map((d) => parsePublicationDoc(d.id, d.data()));
      items.sort((a, b) => b.approvedAt - a.approvedAt);
      onData(items);
    },
    (err) => onError(err)
  );
}

export async function createAnnualAllocationDraft(payload: {
  academicYear: string;
  effectiveFrom: string;
  effectiveTo?: string | null;
  notes?: string;
}): Promise<{ success: boolean; allocation: AnnualAllocation }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocation: AnnualAllocation }>(
    functions,
    'createAnnualAllocationDraft'
  );
  const res = await fn(payload);
  return res.data;
}

export async function updateAnnualAllocationDraft(payload: {
  allocationId: string;
  effectiveFrom?: string;
  effectiveTo?: string | null;
  notes?: string;
  proposedRoutes?: AnnualProposedRoute[];
}): Promise<{ success: boolean; allocation: AnnualAllocation }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocation: AnnualAllocation }>(
    functions,
    'updateAnnualAllocationDraft'
  );
  const res = await fn(payload);
  return res.data;
}

export async function duplicateAnnualAllocationVersion(payload: {
  sourceAllocationId: string;
  notes?: string;
}): Promise<{ success: boolean; allocation: AnnualAllocation }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocation: AnnualAllocation }>(
    functions,
    'duplicateAnnualAllocationVersion'
  );
  const res = await fn(payload);
  return res.data;
}

export async function archiveAnnualAllocation(payload: {
  allocationId: string;
}): Promise<{ success: boolean; allocation: AnnualAllocation }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocation: AnnualAllocation }>(
    functions,
    'archiveAnnualAllocation'
  );
  const res = await fn(payload);
  return res.data;
}

export async function deleteAnnualAllocation(payload: {
  allocationId: string;
}): Promise<{ success: boolean; allocationId: string }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocationId: string }>(
    functions,
    'deleteAnnualAllocation'
  );
  const res = await fn(payload);
  return res.data;
}

export async function parseAllocationDocument(payload: {
  allocationId: string;
  fileName: string;
  mimeType: string;
  storagePath?: string | null;
  fileBase64?: string;
}): Promise<{
  success: boolean;
  allocationId: string;
  sourceDocument: AnnualAllocation['sourceDocument'];
  extractedRoutes: ExtractedAllocationRoute[];
}> {
  const fn = httpsCallable<
    typeof payload,
    {
      success: boolean;
      allocationId: string;
      sourceDocument: AnnualAllocation['sourceDocument'];
      extractedRoutes: ExtractedAllocationRoute[];
    }
  >(functions, 'parseAllocationDocument');
  const res = await fn(payload);
  return res.data;
}

export async function runAllocationMatching(payload: {
  allocationId: string;
  resetConfirmed?: boolean;
}): Promise<{
  success: boolean;
  allocationId: string;
  matchingSummary: AnnualAllocation['matchingSummary'];
}> {
  const fn = httpsCallable<
    typeof payload,
    {
      success: boolean;
      allocationId: string;
      matchingSummary: AnnualAllocation['matchingSummary'];
    }
  >(functions, 'runAllocationMatching');
  const res = await fn(payload);
  return res.data;
}

export async function confirmAllocationMatch(payload: {
  allocationId: string;
  proposedRouteId: string;
  targetType: 'DRIVER' | 'BUS' | 'STOP';
  selectedId?: string;
  stopIndex?: number;
  stopAction?: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
}): Promise<{ success: boolean; allocationId: string }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocationId: string }>(
    functions,
    'confirmAllocationMatch'
  );
  const res = await fn(payload);
  return res.data;
}

export async function runAllocationValidation(payload: {
  allocationId: string;
}): Promise<{
  success: boolean;
  allocationId: string;
  validationReport: AnnualAllocation['validationReport'];
}> {
  const fn = httpsCallable<
    typeof payload,
    {
      success: boolean;
      allocationId: string;
      validationReport: AnnualAllocation['validationReport'];
    }
  >(functions, 'runAllocationValidation');
  const res = await fn(payload);
  return res.data;
}

export async function resolveValidationIssue(payload: {
  allocationId: string;
  issueId: string;
  reason: string;
}): Promise<{
  success: boolean;
  allocationId: string;
  validationReport: AnnualAllocation['validationReport'];
}> {
  const fn = httpsCallable<
    typeof payload,
    {
      success: boolean;
      allocationId: string;
      validationReport: AnnualAllocation['validationReport'];
    }
  >(functions, 'resolveValidationIssue');
  const res = await fn(payload);
  return res.data;
}

export async function saveAnnualRouteDraftReview(payload: {
  allocationId: string;
  proposedRouteId: string;
  stops: Array<{
    rawStopName: string;
    order: number;
    originalOrder?: number;
    morningTime?: string | null;
    eveningTime?: string | null;
    action: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
    selectedMasterStopId: string | null;
    draftCoordinateOverride?: {
      latitude: number;
      longitude: number;
      masterLatitude?: number;
      masterLongitude?: number;
      reason: string;
      flagMasterCorrection?: boolean;
    } | null;
  }>;
  reason?: string;
}): Promise<{ success: boolean; allocationId: string; validationStale?: boolean }> {
  const fn = httpsCallable<
    typeof payload,
    { success: boolean; allocationId: string; validationStale?: boolean }
  >(functions, 'saveAnnualRouteDraftReview');
  const res = await fn(payload);
  return res.data;
}

export interface PublicationReadinessResult {
  allocationId: string;
  academicYear: string;
  allocationVersion: number;
  status: 'NOT_READY' | 'READY_WITH_WARNINGS' | 'READY_FOR_APPROVAL' | 'BLOCKED';
  blockers: string[];
  warnings: string[];
  summary: {
    routeCount: number;
    driverCount: number;
    busCount: number;
    stopCount: number;
    validationRunId: string | null;
    sourceDocumentVersion: number;
  };
}

export async function checkAllocationReadiness(allocationId: string): Promise<PublicationReadinessResult> {
  const fn = httpsCallable<{ allocationId: string }, PublicationReadinessResult>(
    functions,
    'checkAllocationReadiness'
  );
  const res = await fn({ allocationId });
  return res.data;
}

export async function approveAnnualAllocation(payload: {
  allocationId: string;
  expectedVersion: number;
  confirmed: boolean;
  warningsAcknowledged: boolean;
}): Promise<{ success: boolean; allocationId: string }> {
  const fn = httpsCallable<typeof payload, { success: boolean; allocationId: string }>(
    functions,
    'approveAnnualAllocation'
  );
  const res = await fn(payload);
  return res.data;
}

export async function publishAnnualAllocation(payload: {
  allocationId: string;
  publicationId?: string;
}): Promise<{ success: boolean; publication: AllocationPublication }> {
  const fn = httpsCallable<
    typeof payload,
    { success: boolean; publication: AllocationPublication }
  >(functions, 'publishAnnualAllocation');
  const res = await fn(payload);
  return res.data;
}

export interface SnapshotComparisonResult {
  snapshotA: { snapshotId: string; publicationId: string; academicYear: string; allocationVersion: number };
  snapshotB: { snapshotId: string; publicationId: string; academicYear: string; allocationVersion: number };
  summary: {
    addedRoutes: number;
    removedRoutes: number;
    modifiedRoutes: number;
    unchangedRoutes: number;
    driverChanges: number;
    busChanges: number;
    stopChanges: number;
  };
  routeDiffs: Array<{
    routeId: string;
    routeName: string;
    changeType: 'ADDED' | 'REMOVED' | 'MODIFIED' | 'UNCHANGED';
    details: string[];
    stopDiffs: Array<{ stopId: string; name: string; changeType: string; oldOrder: number | null; newOrder: number | null; details?: string[] }>;
  }>;
}

export interface ReconciliationReport {
  reportId: string;
  reconciledAt: number;
  publicationId: string | null;
  snapshotId: string | null;
  allocationId?: string;
  allocationVersion?: number;
  consistencyStatus: 'CONSISTENT' | 'INCONSISTENT' | 'RECOVERY_REQUIRED' | 'UNKNOWN';
  totalChecks: number;
  passedChecks: number;
  errorCount: number;
  warningCount: number;
  recoveryRequiredCount: number;
  findings: Array<{
    entityType: string;
    entityId: string;
    routeId?: string | null;
    routeName?: string | null;
    stopId?: string | null;
    stopName?: string | null;
    masterStopId?: string | null;
    manualMasterFixRequired?: boolean;
    status: string;
    severity: string;
    expectedValue: string | null;
    actualValue: string | null;
    explanation: string;
    suggestedResolution: string;
  }>;
}

export async function comparePublicationSnapshots(
  snapshotIdA: string,
  snapshotIdB: string
): Promise<{ success: boolean; comparison: SnapshotComparisonResult }> {
  const fn = httpsCallable<
    { snapshotIdA: string; snapshotIdB: string },
    { success: boolean; comparison: SnapshotComparisonResult }
  >(functions, 'comparePublicationSnapshots');
  const res = await fn({ snapshotIdA, snapshotIdB });
  return res.data;
}

export async function createRollbackDraft(
  sourceSnapshotId: string,
  reason: string
): Promise<{ success: boolean; allocation: AnnualAllocation }> {
  const fn = httpsCallable<
    { sourceSnapshotId: string; reason: string },
    { success: boolean; allocation: AnnualAllocation }
  >(functions, 'createRollbackDraft');
  const res = await fn({ sourceSnapshotId, reason });
  return res.data;
}

export async function runOperationalReconciliation(): Promise<{
  success: boolean;
  report: ReconciliationReport;
}> {
  const fn = httpsCallable<Record<string, never>, { success: boolean; report: ReconciliationReport }>(
    functions,
    'runOperationalReconciliation'
  );
  const res = await fn({});
  return res.data;
}

export async function repairOperationalMismatch(
  publicationId: string,
  reason: string
): Promise<{ success: boolean; repairId: string; fencingToken: number }> {
  const fn = httpsCallable<
    { publicationId: string; reason: string },
    { success: boolean; repairId: string; fencingToken: number }
  >(functions, 'repairOperationalMismatch');
  const res = await fn({ publicationId, reason });
  return res.data;
}
