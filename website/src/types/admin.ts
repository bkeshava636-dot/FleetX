export type UserRole = 'ADMIN' | 'DRIVER' | 'STUDENT';

export interface UserProfile {
  uid: string;
  customId: string;
  name: string;
  email: string;
  role: UserRole;
  assignedBusId?: string | null;
  active: boolean;
}

export interface BusStop {
  stopId: string;
  masterStopId?: string;
  name: string;
  latitude: number;
  longitude: number;
  order: number;
  active: boolean;
  visibleOnMap: boolean;
}

export interface MasterStop {
  stopId: string;
  name: string;
  normalizedName: string;
  aliases: string[];
  legacyStopIds?: string[];
  latitude: number;
  longitude: number;
  address: string;
  active: boolean;
  needsReview?: boolean;
  reviewReason?: string | null;
  createdAt: number;
  updatedAt: number;
}

export interface RouteScheduleWindow {
  startTime: string;
  endTime: string;
  enabled: boolean;
}

export interface RouteSchedule {
  morning: RouteScheduleWindow;
  evening: RouteScheduleWindow;
  allRoutesPdfUrl?: string | null;
  allRoutesPdfName?: string | null;
}

export interface Route {
  routeId: string;
  name: string;
  description: string;
  active: boolean;
  busId: string;
  stops: BusStop[];
  schedules?: RouteSchedule;
  schedulePdfUrl?: string | null;
  schedulePdfName?: string | null;
}

export interface Bus {
  busId: string;
  busNumber: string;
  registrationNumber: string;
  routeId: string;
  driverId?: string | null;
  driverName?: string | null;
  capacity: number;
  active: boolean;
}

export interface LiveLocationTelemetry {
  busId: string;
  latitude: number;
  longitude: number;
  trackingStatus: 'ACTIVE' | 'INACTIVE' | 'WAITING_FOR_GPS' | 'STALE' | 'ARRIVED_AT_CAMPUS';
  lastUpdated: number;
}

export interface DashboardStats {
  totalBuses: number;
  activeBuses: number;
  totalDrivers: number;
  activeRoutes: number;
  totalStops: number;
  stopsWithCoordinates: number;
  stopsMissingCoordinates: number;
  transmittingBuses: number;
  pendingStopSubmissions: number;
  pendingDriverRequests: number;
  lastUpdatedMs: number;
}

export type AnnualAllocationStatus =
  | 'DRAFT'
  | 'PROCESSING'
  | 'REVIEW_REQUIRED'
  | 'VALIDATION_PENDING'
  | 'VALIDATED'
  | 'APPROVED'
  | 'PUBLISHED'
  | 'SUPERSEDED'
  | 'ARCHIVED';

export interface AnnualAllocationStopRef {
  masterStopId: string;
  order: number;
  morningTime?: string | null;
  eveningTime?: string | null;
  notes?: string | null;
}

export interface AnnualProposedRoute {
  proposedRouteId: string;
  routeId?: string | null;
  routeName: string;
  busId: string | null;
  driverId: string | null;
  morningStartTime?: string | null;
  eveningStartTime?: string | null;
  specialInstructions?: string | null;
  stops: AnnualAllocationStopRef[];
}

export interface ExtractedAllocationRoute {
  proposedRouteId: string;
  routeName: string;
  rawBusRef?: string | null;
  rawDriverName?: string | null;
  rawDriverPhone?: string | null;
  rawDriverId?: string | null;
  morningStartTime?: string | null;
  eveningStartTime?: string | null;
  specialInstructions?: string | null;
  rawStops: Array<{
    stopName: string;
    order: number;
    morningTime?: string | null;
    eveningTime?: string | null;
  }>;
  confidence: number;
  warnings: string[];
}

export interface AnnualAllocation {
  allocationId: string;
  academicYear: string;
  academicYearKey: string;
  effectiveFrom: string;
  effectiveTo?: string | null;
  status: AnnualAllocationStatus;
  version: number;
  parentAllocationId?: string | null;
  sourceDocument?: {
    fileName?: string;
    mimeType?: string;
    docType?: string;
    sizeBytes?: number;
    storagePath?: string | null;
    extractionMethod?: string;
    ocrUsed?: boolean;
    aiUsed?: boolean;
    overallConfidence?: number;
    extractedRouteCount?: number;
    extractionWarnings?: string[];
    extractionErrors?: string[];
    parsedAt?: number;
    parsedBy?: string;
  } | null;
  proposedRoutes: AnnualProposedRoute[];
  extractedRoutes?: ExtractedAllocationRoute[];
  matchingSummary?: {
    totalRoutes: number;
    totalDrivers: number;
    matchedDrivers: number;
    ambiguousDrivers: number;
    unmatchedDrivers: number;
    inactiveDrivers: number;
    missingDriverInfo: number;
    totalBuses: number;
    matchedBuses: number;
    ambiguousBuses: number;
    unmatchedBuses: number;
    inactiveBuses: number;
    conflictingBuses: number;
    totalStops: number;
    matchedStops: number;
    ambiguousStops: number;
    newStopCandidates: number;
    needsReviewStops: number;
    itemsAwaitingReview: number;
  } | null;
  matchingMetadata?: {
    matchedAt: number;
    matchedBy: string;
    sourceDocumentVersion?: number;
    sourceFileName?: string | null;
  } | null;
  matchingResults?: Array<{
    proposedRouteId: string;
    routeName: string;
    driverMatch: {
      rawDriverId?: string | null;
      rawDriverPhone?: string | null;
      rawDriverName?: string | null;
      status: string;
      matchedDriverId: string | null;
      candidates: Array<{ uid: string; name: string; permanentDriverId?: string | null; phoneNumber?: string | null; active: boolean }>;
      method: string;
      confidence: number;
      reason: string;
      requiresConfirmation: boolean;
    };
    driverDecision?: {
      confirmed: boolean;
      selectedDriverId: string;
      confirmedBy: string;
      confirmedByName?: string;
      confirmedAt: number;
    };
    busMatch: {
      rawBusRef?: string | null;
      status: string;
      matchedBusId: string | null;
      candidates: Array<{ busId: string; busNumber: string; registrationNumber: string; active: boolean }>;
      method: string;
      confidence: number;
      reason: string;
      requiresConfirmation: boolean;
      conflictFlag?: boolean;
      conflictRoutes?: string[];
    };
    busDecision?: {
      confirmed: boolean;
      selectedBusId: string;
      confirmedBy: string;
      confirmedByName?: string;
      confirmedAt: number;
    };
    stopMatches: Array<{
      rawStopName: string;
      order: number;
      originalOrder?: number;
      morningTime?: string | null;
      eveningTime?: string | null;
      status: string;
      matchedMasterStopId: string | null;
      candidates: Array<{ stopId: string; name: string; latitude: number; longitude: number; hasCoordinates?: boolean }>;
      method: string;
      confidence: number;
      reason: string;
      requiresConfirmation: boolean;
      draftCoordinateOverride?: {
        latitude: number;
        longitude: number;
        masterLatitude?: number;
        masterLongitude?: number;
        reason: string;
        flagMasterCorrection?: boolean;
        updatedBy?: string;
        updatedByName?: string;
        updatedAt?: number;
      } | null;
      adminDecision?: {
        confirmed: boolean;
        action: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
        selectedMasterStopId: string | null;
        confirmedBy: string;
        confirmedByName?: string;
        confirmedAt: number;
      };
    }>;
  }>;
  validationReport?: {
    validationRunId: string;
    allocationId: string;
    sourceDocumentVersion: number;
    validatedAt: number;
    validatedBy: string;
    status:
      | 'NOT_VALIDATED'
      | 'VALIDATING'
      | 'VALIDATION_FAILED'
      | 'VALIDATION_WITH_WARNINGS'
      | 'VALIDATED'
      | 'REVIEW_REQUIRED';
    isStale?: boolean;
    staleReason?: string | null;
    totalChecks: number;
    passedChecks: number;
    warningCount: number;
    errorCount: number;
    unresolvedIssueCount: number;
    overview: {
      totalRoutes: number;
      validRoutes: number;
      routesWithErrors: number;
      routesWithWarnings: number;
      driverConflicts: number;
      busConflicts: number;
      stopIssues: number;
      missingCoordinates: number;
      unresolvedMatchingIssues: number;
    };
    findings: Array<{
      issueId: string;
      category: string;
      severity: 'ERROR' | 'WARNING' | 'INFO';
      affectedRouteId: string | null;
      affectedRouteName: string | null;
      entityType: string | null;
      entityId: string | null;
      extractedValue: string | null;
      masterValue: string | null;
      explanation: string;
      suggestedResolution: string;
      adminActionRequired: boolean;
      resolved: boolean;
      resolutionReason: string | null;
      resolvedBy: string | null;
      resolvedAt: number | null;
    }>;
  } | null;
  validationHistory?: Array<{
    validationRunId: string;
    sourceDocumentVersion: number;
    validatedAt: number;
    validatedBy: string;
    status: string;
    errorCount: number;
    warningCount: number;
    unresolvedIssueCount: number;
  }>;
  approvalRecord?: {
    allocationId: string;
    approvedByUid: string;
    approvedByName: string;
    approvedAt: number;
    allocationVersion: number;
    validationRunId: string | null;
    sourceDocumentVersion: number;
    warningsAcknowledged: boolean;
    warningCount: number;
    status: string;
  } | null;
  publishedAt?: number | null;
  notes: string;
  createdAt: number;
  updatedAt: number;
  createdBy: string;
  createdByName?: string;
  updatedBy?: string;
}

export interface AllocationPublication {
  publicationId: string;
  academicYear: string;
  allocationId: string;
  allocationVersion: number;
  publicationStatus: 'PENDING' | 'PUBLISHED' | 'FAILED' | 'ROLLED_BACK';
  approvedBy: string;
  approvedByName?: string;
  approvedAt: number;
  publishedAt?: number | null;
  publicationResult?: string | null;
  reconciliationStatus: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'FAILED';
  previousPublicationId?: string | null;
}
