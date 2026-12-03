export interface ReadinessLike {
  status: 'NOT_READY' | 'READY_WITH_WARNINGS' | 'READY_FOR_APPROVAL' | string;
  blockers: string[];
  warnings?: string[];
}

export interface ApprovalButtonState {
  disabled: boolean;
  blockReason: string | null;
}

/**
 * Computes whether the M8 Approve Allocation button should be disabled and
 * returns the exact human-readable reason when blocked.
 */
export function getApprovalButtonState(params: {
  readiness: ReadinessLike | null | undefined;
  confirmApprove: boolean;
  ackWarnings: boolean;
  isBusy: boolean;
  validationStale?: boolean;
}): ApprovalButtonState {
  const { readiness, confirmApprove, ackWarnings, isBusy, validationStale } = params;

  if (isBusy) {
    return { disabled: true, blockReason: 'Action in progress...' };
  }
  if (!readiness) {
    return {
      disabled: true,
      blockReason: 'Run "1. Check Readiness" first to verify there are no blockers.',
    };
  }
  if (validationStale) {
    return {
      disabled: true,
      blockReason: 'Draft was modified after validation. Re-run M6 Validation and Check Readiness.',
    };
  }
  if (readiness.status === 'NOT_READY' || (readiness.blockers && readiness.blockers.length > 0)) {
    const firstBlocker =
      readiness.blockers && readiness.blockers.length > 0
        ? readiness.blockers[0]
        : 'Resolve all blocking errors before approving.';
    return {
      disabled: true,
      blockReason: `Approval blocked: ${firstBlocker}`,
    };
  }
  if (readiness.status === 'READY_WITH_WARNINGS' && !ackWarnings) {
    return {
      disabled: true,
      blockReason: 'Acknowledge outstanding validation warnings above to enable approval.',
    };
  }
  if (!confirmApprove) {
    return {
      disabled: true,
      blockReason: 'Check the explicit administrator approval box above to continue.',
    };
  }
  return { disabled: false, blockReason: null };
}

export interface AllocationRouteCountLike {
  proposedRoutes?: unknown[] | null;
  matchingResults?: unknown[] | null;
  extractedRoutes?: unknown[] | null;
}

/**
 * Returns the actual route count across draft stages without extra queries.
 */
export function getAllocationRouteCount(allocation: AllocationRouteCountLike | null | undefined): number {
  if (!allocation) return 0;
  const proposed = Array.isArray(allocation.proposedRoutes) ? allocation.proposedRoutes.length : 0;
  if (proposed > 0) return proposed;
  const matched = Array.isArray(allocation.matchingResults) ? allocation.matchingResults.length : 0;
  if (matched > 0) return matched;
  const extracted = Array.isArray(allocation.extractedRoutes) ? allocation.extractedRoutes.length : 0;
  return extracted;
}

export interface DriverMatchLike {
  rawDriverName?: string | null;
  rawDriverPhone?: string | null;
  rawDriverId?: string | null;
  matchedDriverId?: string | null;
}

export interface DriverDecisionLike {
  selectedDriverId?: string | null;
}

export interface DriverLookupItem {
  driverId?: string;
  uid?: string;
  id?: string;
  name?: string | null;
}

export function getRollbackAwareDriverLabel(
  driverMatch: DriverMatchLike | null | undefined,
  driverDecision: DriverDecisionLike | null | undefined,
  drivers: DriverLookupItem[] = []
): string {
  if (driverMatch?.rawDriverName) return driverMatch.rawDriverName;
  if (driverMatch?.rawDriverPhone) return driverMatch.rawDriverPhone;
  if (driverMatch?.rawDriverId) return driverMatch.rawDriverId;

  const resolvedId = driverDecision?.selectedDriverId || driverMatch?.matchedDriverId || null;
  if (resolvedId) {
    const found = drivers.find(
      (d) => d.driverId === resolvedId || d.uid === resolvedId || d.id === resolvedId
    );
    return found?.name ? `${found.name} (${resolvedId})` : resolvedId;
  }
  return 'Missing';
}

export interface BusMatchLike {
  rawBusRef?: string | null;
  matchedBusId?: string | null;
}

export interface BusDecisionLike {
  selectedBusId?: string | null;
}

export interface BusLookupItem {
  busId: string;
  busNumber?: string | null;
}

export function getRollbackAwareBusLabel(
  busMatch: BusMatchLike | null | undefined,
  busDecision: BusDecisionLike | null | undefined,
  buses: BusLookupItem[] = []
): string {
  if (busMatch?.rawBusRef) return busMatch.rawBusRef;

  const resolvedId = busDecision?.selectedBusId || busMatch?.matchedBusId || null;
  if (resolvedId) {
    const found = buses.find((b) => b.busId === resolvedId);
    return found?.busNumber && found.busNumber !== resolvedId
      ? `${found.busNumber} (${resolvedId})`
      : resolvedId;
  }
  return 'Missing';
}

export interface MapReviewStopMatchLike {
  status?: string;
  matchedMasterStopId?: string | null;
  adminDecision?: {
    confirmed?: boolean;
    action?: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE' | string;
    selectedMasterStopId?: string | null;
  } | null;
}

/**
 * Resolves the effective Stop Master link and action for M7 Map Review.
 * Ensures a manually confirmed LINK_MASTER decision on a stop originally
 * classified as NEW_STOP_CANDIDATE is never overwritten by the legacy status.
 */
export function resolveMapReviewStopLink(sm: MapReviewStopMatchLike): {
  selectedMasterStopId: string | null;
  action: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
} {
  const decision = sm.adminDecision;
  const masterId =
    decision?.confirmed && decision.action === 'LINK_MASTER'
      ? decision.selectedMasterStopId || sm.matchedMasterStopId || null
      : sm.matchedMasterStopId || null;

  const action: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE' =
    decision?.confirmed
      ? decision.action === 'NEW_STOP_CANDIDATE' && !masterId
        ? 'NEW_STOP_CANDIDATE'
        : 'LINK_MASTER'
      : masterId
        ? 'LINK_MASTER'
        : sm.status === 'NEW_STOP_CANDIDATE'
          ? 'NEW_STOP_CANDIDATE'
          : 'LINK_MASTER';

  return { selectedMasterStopId: masterId, action };
}
