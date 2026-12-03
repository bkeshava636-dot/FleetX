import React, { useEffect, useMemo, useState } from 'react';
import { formatCallableError } from '../../lib/callableError';
import {
  getAllocationRouteCount,
  getRollbackAwareDriverLabel,
  getRollbackAwareBusLabel,
} from '../../lib/allocationUiHelpers';
import {
  CalendarRange,
  Plus,
  Copy,
  Archive,
  Save,
  ShieldAlert,
  CheckCircle2,
  Clock,
  FileSpreadsheet,
  History,
  Layers,
  Route as RouteIcon,
  Bus,
  UserCheck,
  Upload,
  X,
} from 'lucide-react';
import {
  subscribeToAnnualAllocations,
  subscribeToAllocationPublications,
  createAnnualAllocationDraft,
  updateAnnualAllocationDraft,
  duplicateAnnualAllocationVersion,
  archiveAnnualAllocation,
  deleteAnnualAllocation,
  parseAllocationDocument,
  runAllocationMatching,
  confirmAllocationMatch,
  runAllocationValidation,
  resolveValidationIssue,
  saveAnnualRouteDraftReview,
} from '../../services/annualAllocationService';
import { AnnualRouteMapReview } from '../../components/admin/allocations/AnnualRouteMapReview';
import { AnnualPublicationPanel } from '../../components/admin/allocations/AnnualPublicationPanel';
import { AnnualHistoryReconcilePanel } from '../../components/admin/allocations/AnnualHistoryReconcilePanel';
import { subscribeToDrivers } from '../../services/driverService';
import { subscribeToBuses } from '../../services/fleetService';
import { subscribeToMasterStops } from '../../services/stopsService';
import {
  subscribeToStabilizationWindow,
  activateStabilizationWindow,
  deactivateStabilizationWindow,
  StabilizationWindowConfig,
} from '../../services/stabilizationService';
import { uploadAllocationDocument, validateAllocationDocumentFile } from '../../services/storageService';
import {
  AnnualAllocation,
  AnnualAllocationStatus,
  AllocationPublication,
  MasterStop,
} from '../../types/admin';
import { BusRecord, DriverRecord } from '../../types/fleet';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { EmptyState } from '../../components/common/EmptyState';
import { ErrorState } from '../../components/common/ErrorState';

const EDITABLE_STATUSES: AnnualAllocationStatus[] = [
  'DRAFT',
  'PROCESSING',
  'REVIEW_REQUIRED',
  'VALIDATION_PENDING',
  'VALIDATED',
];

function getStatusBadgeClasses(status: AnnualAllocationStatus): string {
  switch (status) {
    case 'PUBLISHED':
      return 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30';
    case 'APPROVED':
      return 'bg-cyan-500/15 text-cyan-300 border-cyan-500/30';
    case 'VALIDATED':
      return 'bg-blue-500/15 text-blue-300 border-blue-500/30';
    case 'REVIEW_REQUIRED':
    case 'VALIDATION_PENDING':
    case 'PROCESSING':
      return 'bg-amber-500/15 text-amber-300 border-amber-500/30';
    case 'SUPERSEDED':
    case 'ARCHIVED':
      return 'bg-slate-500/15 text-slate-300 border-slate-500/30';
    case 'DRAFT':
    default:
      return 'bg-indigo-500/15 text-indigo-300 border-indigo-500/30';
  }
}

export const AnnualAllocations: React.FC = () => {
  const [allocations, setAllocations] = useState<AnnualAllocation[]>([]);
  const [publications, setPublications] = useState<AllocationPublication[]>([]);
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'DRAFTS' | 'PUBLICATIONS'>('DRAFTS');

  const [isLoading, setIsLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [toast, setToast] = useState<{ type: 'success' | 'error'; message: string } | null>(null);

  // Create Academic Year Modal
  const [createOpen, setCreateOpen] = useState(false);
  const [newYear, setNewYear] = useState('2026-2027');
  const [newEffectiveFrom, setNewEffectiveFrom] = useState('2026-08-01');
  const [newEffectiveTo, setNewEffectiveTo] = useState('');
  const [newNotes, setNewNotes] = useState('');
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [createError, setCreateError] = useState<string | null>(null);

  // Edit Metadata State
  const [editEffectiveFrom, setEditEffectiveFrom] = useState('');
  const [editEffectiveTo, setEditEffectiveTo] = useState('');
  const [editNotes, setEditNotes] = useState('');
  const [isSaving, setIsSaving] = useState(false);
  const [isParsing, setIsParsing] = useState(false);
  const [isMatching, setIsMatching] = useState(false);
  const [isValidating, setIsValidating] = useState(false);
  const [validationFilter, setValidationFilter] = useState<string>('ALL');
  const [resolutionReasons, setResolutionReasons] = useState<Record<string, string>>({});
  const [drivers, setDrivers] = useState<DriverRecord[]>([]);
  const [buses, setBuses] = useState<BusRecord[]>([]);
  const [masterStops, setMasterStops] = useState<MasterStop[]>([]);
  const [stabilization, setStabilization] = useState<StabilizationWindowConfig | null>(null);
  const [isUpdatingStabilization, setIsUpdatingStabilization] = useState(false);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 4000);
    return () => clearTimeout(t);
  }, [toast]);

  useEffect(() => {
    setIsLoading(true);
    setErrorMessage(null);

    const unsubAlloc = subscribeToAnnualAllocations(
      (items) => {
        setAllocations(items);
        setIsLoading(false);
        setSelectedId((prev) => {
          if (prev && items.some((a) => a.allocationId === prev)) return prev;
          return items.length > 0 ? items[0].allocationId : null;
        });
      },
      (err) => {
        setErrorMessage(err.message || 'Failed to load annual allocations.');
        setIsLoading(false);
      }
    );

    const unsubPubs = subscribeToAllocationPublications(
      (items) => setPublications(items),
      () => {}
    );
    const unsubDrivers = subscribeToDrivers((items) => setDrivers(items), () => {});
    const unsubBuses = subscribeToBuses((items) => setBuses(items), () => {});
    const unsubStops = subscribeToMasterStops((items) => setMasterStops(items), () => {});
    const unsubStabilization = subscribeToStabilizationWindow(
      (cfg) => setStabilization(cfg),
      () => {}
    );

    return () => {
      unsubAlloc();
      unsubPubs();
      unsubDrivers();
      unsubBuses();
      unsubStops();
      unsubStabilization();
    };
  }, []);

  const selectedAllocation = useMemo(
    () => allocations.find((a) => a.allocationId === selectedId) || allocations[0] || null,
    [allocations, selectedId]
  );

  useEffect(() => {
    if (!selectedAllocation) return;
    setEditEffectiveFrom(selectedAllocation.effectiveFrom || '');
    setEditEffectiveTo(selectedAllocation.effectiveTo || '');
    setEditNotes(selectedAllocation.notes || '');
  }, [selectedAllocation?.allocationId, selectedAllocation?.updatedAt]);

  const publishedAllocation = useMemo(
    () => allocations.find((a) => a.status === 'PUBLISHED') || null,
    [allocations]
  );

  const distinctAcademicYears = useMemo(
    () => new Set(allocations.map((a) => a.academicYearKey)).size,
    [allocations]
  );

  const selectedYearVersions = useMemo(() => {
    if (!selectedAllocation) return [];
    return allocations
      .filter((a) => a.academicYearKey === selectedAllocation.academicYearKey)
      .sort((a, b) => b.version - a.version);
  }, [allocations, selectedAllocation]);

  const isSelectedEditable = selectedAllocation
    ? EDITABLE_STATUSES.includes(selectedAllocation.status)
    : false;

  const handleCreateAcademicYear = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSubmitting(true);
    setCreateError(null);
    try {
      const res = await createAnnualAllocationDraft({
        academicYear: newYear.trim(),
        effectiveFrom: newEffectiveFrom.trim(),
        effectiveTo: newEffectiveTo.trim() || null,
        notes: newNotes.trim(),
      });
      setSelectedId(res.allocation.allocationId);
      setCreateOpen(false);
      setCreateError(null);
      setNewNotes('');
      setToast({
        type: 'success',
        message: `Created ${res.allocation.academicYear} (v${res.allocation.version}) as DRAFT.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to create academic year.');
      setCreateError(msg);
      setToast({ type: 'error', message: msg });
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleSaveMetadata = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedAllocation || !isSelectedEditable) return;
    setIsSaving(true);
    try {
      await updateAnnualAllocationDraft({
        allocationId: selectedAllocation.allocationId,
        effectiveFrom: editEffectiveFrom.trim(),
        effectiveTo: editEffectiveTo.trim() || null,
        notes: editNotes.trim(),
      });
      setToast({
        type: 'success',
        message: `Saved draft metadata for ${selectedAllocation.allocationId}.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to update draft metadata.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsSaving(false);
    }
  };

  const handleDuplicateVersion = async () => {
    if (!selectedAllocation) return;
    setIsSaving(true);
    try {
      const res = await duplicateAnnualAllocationVersion({
        sourceAllocationId: selectedAllocation.allocationId,
      });
      setSelectedId(res.allocation.allocationId);
      setToast({
        type: 'success',
        message: `Created new draft version ${res.allocation.allocationId} (v${res.allocation.version}).`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to duplicate allocation version.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsSaving(false);
    }
  };

  const handleArchiveDraft = async () => {
    if (!selectedAllocation || !isSelectedEditable) return;
    setIsSaving(true);
    try {
      await archiveAnnualAllocation({ allocationId: selectedAllocation.allocationId });
      setToast({
        type: 'success',
        message: `Archived ${selectedAllocation.allocationId}.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to archive draft.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsSaving(false);
    }
  };

  const canDeleteSelected =
    !!selectedAllocation &&
    selectedAllocation.status !== 'PUBLISHED' &&
    selectedAllocation.status !== 'APPROVED' &&
    selectedAllocation.status !== 'SUPERSEDED';

  const handleDeleteAllocation = async () => {
    if (!selectedAllocation || !canDeleteSelected) return;
    if (
      !window.confirm(
        `Permanently delete allocation "${selectedAllocation.allocationId}" (${selectedAllocation.status})? This cannot be undone.`
      )
    ) {
      return;
    }
    setIsSaving(true);
    try {
      await deleteAnnualAllocation({ allocationId: selectedAllocation.allocationId });
      setToast({
        type: 'success',
        message: `Deleted ${selectedAllocation.allocationId}.`,
      });
      setSelectedId(null);
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to delete allocation.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsSaving(false);
    }
  };

  const handleDocumentUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file || !selectedAllocation || !isSelectedEditable) return;
    const validationErr = validateAllocationDocumentFile(file);
    if (validationErr) {
      setToast({ type: 'error', message: validationErr });
      return;
    }
    setIsParsing(true);
    try {
      const [{ storagePath }, base64] = await Promise.all([
        uploadAllocationDocument(selectedAllocation.allocationId, file),
        new Promise<string>((resolve, reject) => {
          const reader = new FileReader();
          reader.onload = () => {
            const result = String(reader.result || '');
            const commaIdx = result.indexOf(',');
            resolve(commaIdx >= 0 ? result.slice(commaIdx + 1) : result);
          };
          reader.onerror = () => reject(new Error('Failed to read selected file.'));
          reader.readAsDataURL(file);
        }),
      ]);

      const res = await parseAllocationDocument({
        allocationId: selectedAllocation.allocationId,
        fileName: file.name,
        mimeType: file.type || 'application/octet-stream',
        storagePath,
        fileBase64: base64,
      });

      const count = res.extractedRoutes.length;
      const conf = Math.round(((res.sourceDocument?.overallConfidence || 0) * 100));
      setToast({
        type: count > 0 ? 'success' : 'error',
        message:
          count > 0
            ? `Extracted ${count} routes from ${file.name} (${conf}% confidence).`
            : res.sourceDocument?.extractionErrors?.[0] || `No routes extracted from ${file.name}.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Document extraction failed.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsParsing(false);
    }
  };

  const handleRunMatching = async () => {
    if (!selectedAllocation || !isSelectedEditable) return;
    setIsMatching(true);
    try {
      const res = await runAllocationMatching({
        allocationId: selectedAllocation.allocationId,
      });
      const awaiting = res.matchingSummary?.itemsAwaitingReview ?? 0;
      setToast({
        type: 'success',
        message: `Matching complete (${res.matchingSummary?.totalRoutes ?? 0} routes, ${awaiting} items awaiting review).`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Entity matching failed.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsMatching(false);
    }
  };

  const handleConfirmMatch = async (payload: {
    proposedRouteId: string;
    targetType: 'DRIVER' | 'BUS' | 'STOP';
    selectedId?: string;
    stopIndex?: number;
    stopAction?: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
  }) => {
    if (!selectedAllocation || !isSelectedEditable) return;
    setIsMatching(true);
    try {
      await confirmAllocationMatch({
        allocationId: selectedAllocation.allocationId,
        ...payload,
      });
      setToast({
        type: 'success',
        message: `Confirmed ${payload.targetType.toLowerCase()} match for ${payload.proposedRouteId}.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to confirm match.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsMatching(false);
    }
  };

  const handleRunValidation = async () => {
    if (!selectedAllocation || !isSelectedEditable) return;
    setIsValidating(true);
    try {
      const res = await runAllocationValidation({
        allocationId: selectedAllocation.allocationId,
      });
      const rpt = res.validationReport;
      setToast({
        type: rpt?.errorCount ? 'error' : 'success',
        message: `Validation ${rpt?.status || 'done'}: ${rpt?.errorCount ?? 0} errors, ${rpt?.warningCount ?? 0} warnings.`,
      });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Validation failed.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsValidating(false);
    }
  };

  const handleResolveIssue = async (issueId: string) => {
    if (!selectedAllocation || !isSelectedEditable) return;
    const reason = (resolutionReasons[issueId] || '').trim();
    if (reason.length < 5) {
      setToast({ type: 'error', message: 'Enter at least 5 characters explaining the resolution.' });
      return;
    }
    setIsValidating(true);
    try {
      await resolveValidationIssue({
        allocationId: selectedAllocation.allocationId,
        issueId,
        reason,
      });
      setResolutionReasons((prev) => ({ ...prev, [issueId]: '' }));
      setToast({ type: 'success', message: `Marked ${issueId} as reviewed.` });
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Failed to resolve validation issue.');
      setToast({ type: 'error', message: msg });
    } finally {
      setIsValidating(false);
    }
  };

  if (isLoading) {
    return <LoadingSpinner label="Loading Annual Allocations..." className="py-20" />;
  }

  if (errorMessage) {
    return (
      <ErrorState
        title="Unable to Load Annual Allocations"
        message={errorMessage}
        onRetry={() => window.location.reload()}
      />
    );
  }

  return (
    <div className="space-y-6">
      {toast && (
        <div
          className={`fixed bottom-5 right-5 z-50 px-4 py-3 rounded-xl border shadow-lg text-xs font-semibold flex items-center gap-2 ${
            toast.type === 'success'
              ? 'bg-emerald-950/95 border-emerald-500/40 text-emerald-200'
              : 'bg-rose-950/95 border-rose-500/40 text-rose-200'
          }`}
        >
          {toast.type === 'success' ? (
            <CheckCircle2 className="w-4 h-4 text-emerald-400" />
          ) : (
            <ShieldAlert className="w-4 h-4 text-rose-400" />
          )}
          <span>{toast.message}</span>
        </div>
      )}

      {/* Draft-Only Safety Banner */}
      <div className="bg-amber-500/10 border border-amber-500/30 rounded-2xl p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div className="flex items-start gap-3">
          <ShieldAlert className="w-5 h-5 text-amber-400 shrink-0 mt-0.5" />
          <div>
            <p className="text-xs font-bold text-amber-200 uppercase tracking-wider">
              Drafts are isolated from live bus operations until published
            </p>
            <p className="text-xs text-amber-100/80 mt-0.5">
              Creating or editing annual allocation drafts does not modify live FleetX routes, buses, drivers, stops, or student/driver tracking. Live publication is reserved for M8.
            </p>
          </div>
        </div>
        <button
          type="button"
          onClick={() => setCreateOpen(true)}
          className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 transition-opacity shrink-0"
        >
          <Plus className="w-4 h-4" />
          <span>New Academic Year</span>
        </button>
      </div>

      {/* Overview Metrics */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        <div className="bg-fleet-deep border border-white/10 rounded-2xl p-4">
          <p className="text-[11px] font-mono uppercase tracking-wider text-fleet-muted">
            Academic Years
          </p>
          <p className="text-2xl font-bold text-fleet-offwhite mt-1">{distinctAcademicYears}</p>
        </div>
        <div className="bg-fleet-deep border border-white/10 rounded-2xl p-4">
          <p className="text-[11px] font-mono uppercase tracking-wider text-fleet-muted">
            Total Draft Versions
          </p>
          <p className="text-2xl font-bold text-fleet-offwhite mt-1">{allocations.length}</p>
        </div>
        <div className="bg-fleet-deep border border-white/10 rounded-2xl p-4">
          <p className="text-[11px] font-mono uppercase tracking-wider text-fleet-muted">
            Currently Published
          </p>
          <p className="text-sm font-bold text-emerald-300 mt-2">
            {publishedAllocation
              ? `${publishedAllocation.academicYear} (v${publishedAllocation.version})`
              : 'None Published Yet'}
          </p>
        </div>
        <div className="bg-fleet-deep border border-white/10 rounded-2xl p-4">
          <p className="text-[11px] font-mono uppercase tracking-wider text-fleet-muted">
            Publication Records
          </p>
          <p className="text-2xl font-bold text-fleet-offwhite mt-1">{publications.length}</p>
        </div>
      </div>

      {/* Post-Allocation Stabilization Window */}
      {(() => {
        const now = Date.now();
        const isActive = Boolean(stabilization?.enabled && stabilization?.endsAt && stabilization.endsAt > now);
        const daysLeft = isActive && stabilization?.endsAt
          ? Math.max(1, Math.ceil((stabilization.endsAt - now) / (24 * 60 * 60 * 1000)))
          : 0;
        const endsLabel = stabilization?.endsAt
          ? new Date(stabilization.endsAt).toLocaleDateString()
          : '';
        return (
          <div className="bg-fleet-deep border border-white/10 rounded-2xl p-4 flex flex-col md:flex-row md:items-center md:justify-between gap-3">
            <div>
              <div className="flex items-center gap-2">
                <span
                  className={`px-2 py-0.5 rounded-full text-[11px] font-semibold border ${
                    isActive
                      ? 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30'
                      : 'bg-slate-500/15 text-slate-300 border-slate-500/30'
                  }`}
                >
                  {isActive ? `Stabilization Active · ${daysLeft}d left` : 'Stabilization Inactive'}
                </span>
                <span className="text-xs font-semibold text-fleet-offwhite">
                  Post-Allocation Stop Collection Window
                </span>
              </div>
              <p className="text-xs text-fleet-muted mt-1">
                {isActive
                  ? `Students & drivers are prompted to propose new stops and coordinates until ${endsLabel}.`
                  : 'Auto-starts for 14 days on publish, or start manually below to highlight Propose Stop in the app.'}
              </p>
            </div>
            <div className="flex flex-wrap items-center gap-2">
              <button
                type="button"
                disabled={isUpdatingStabilization}
                onClick={async () => {
                  setIsUpdatingStabilization(true);
                  try {
                    await activateStabilizationWindow({
                      durationDays: 14,
                      allocationId: publishedAllocation?.allocationId || selectedAllocation?.allocationId,
                      academicYear: publishedAllocation?.academicYear || selectedAllocation?.academicYear,
                      updatedBy: 'admin',
                    });
                    setToast({ type: 'success', message: '14-day (2-week) stabilization window activated.' });
                  } catch (e: unknown) {
                    setToast({ type: 'error', message: formatCallableError(e, 'Failed to update stabilization window.') });
                  } finally {
                    setIsUpdatingStabilization(false);
                  }
                }}
                className="px-3 py-1.5 rounded-xl bg-white/5 hover:bg-white/10 border border-white/15 text-xs font-semibold text-fleet-offwhite disabled:opacity-50"
              >
                Start 14 Days
              </button>
              <button
                type="button"
                disabled={isUpdatingStabilization}
                onClick={async () => {
                  setIsUpdatingStabilization(true);
                  try {
                    await activateStabilizationWindow({
                      durationDays: 30,
                      allocationId: publishedAllocation?.allocationId || selectedAllocation?.allocationId,
                      academicYear: publishedAllocation?.academicYear || selectedAllocation?.academicYear,
                      updatedBy: 'admin',
                    });
                    setToast({ type: 'success', message: '30-day (1-month) stabilization window activated.' });
                  } catch (e: unknown) {
                    setToast({ type: 'error', message: formatCallableError(e, 'Failed to update stabilization window.') });
                  } finally {
                    setIsUpdatingStabilization(false);
                  }
                }}
                className="px-3 py-1.5 rounded-xl bg-white/5 hover:bg-white/10 border border-white/15 text-xs font-semibold text-fleet-offwhite disabled:opacity-50"
              >
                Start 30 Days
              </button>
              {isActive && (
                <button
                  type="button"
                  disabled={isUpdatingStabilization}
                  onClick={async () => {
                    setIsUpdatingStabilization(true);
                    try {
                      await deactivateStabilizationWindow('admin');
                      setToast({ type: 'success', message: 'Stabilization window ended.' });
                    } catch (e: unknown) {
                      setToast({ type: 'error', message: formatCallableError(e, 'Failed to end stabilization window.') });
                    } finally {
                      setIsUpdatingStabilization(false);
                    }
                  }}
                  className="px-3 py-1.5 rounded-xl bg-rose-500/10 hover:bg-rose-500/20 border border-rose-500/30 text-xs font-semibold text-rose-200 disabled:opacity-50"
                >
                  End Window
                </button>
              )}
            </div>
          </div>
        );
      })()}

      {/* Tab Toggle */}
      <div className="flex items-center gap-2 border-b border-white/10 pb-3">
        <button
          type="button"
          onClick={() => setActiveTab('DRAFTS')}
          className={`px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-2 transition-colors ${
            activeTab === 'DRAFTS'
              ? 'bg-fleet-cyan/15 text-fleet-cyan border border-fleet-cyan/30'
              : 'text-fleet-muted hover:text-fleet-offwhite hover:bg-white/5'
          }`}
        >
          <CalendarRange className="w-4 h-4" />
          <span>Academic Years & Drafts ({allocations.length})</span>
        </button>
        <button
          type="button"
          onClick={() => setActiveTab('PUBLICATIONS')}
          className={`px-4 py-2 rounded-xl text-xs font-semibold flex items-center gap-2 transition-colors ${
            activeTab === 'PUBLICATIONS'
              ? 'bg-fleet-cyan/15 text-fleet-cyan border border-fleet-cyan/30'
              : 'text-fleet-muted hover:text-fleet-offwhite hover:bg-white/5'
          }`}
        >
          <History className="w-4 h-4" />
          <span>Publication History ({publications.length})</span>
        </button>
      </div>

      {activeTab === 'PUBLICATIONS' ? (
        <div className="space-y-5">
          <AnnualHistoryReconcilePanel
            publications={publications}
            onRollbackDraftCreated={(newAllocId) => {
              setSelectedId(newAllocId);
              setActiveTab('DRAFTS');
            }}
            onToast={(type, message) => setToast({ type, message })}
          />
          <div className="bg-fleet-deep border border-white/10 rounded-2xl overflow-hidden">
          {publications.length === 0 ? (
            <EmptyState
              icon={History}
              title="No Publication Records Yet"
              description="Publication history will appear here once an approved annual allocation is published in M8."
            />
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-xs">
                <thead>
                  <tr className="border-b border-white/10 text-fleet-muted font-mono uppercase text-[11px]">
                    <th className="py-3 px-4">Publication ID</th>
                    <th className="py-3 px-4">Academic Year</th>
                    <th className="py-3 px-4">Allocation</th>
                    <th className="py-3 px-4">Status</th>
                    <th className="py-3 px-4">Approved By</th>
                    <th className="py-3 px-4">Published At</th>
                    <th className="py-3 px-4">Reconciliation</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-white/10">
                  {publications.map((pub) => (
                    <tr key={pub.publicationId} className="hover:bg-white/[0.02]">
                      <td className="py-3 px-4 font-mono text-fleet-offwhite">
                        {pub.publicationId}
                      </td>
                      <td className="py-3 px-4 font-semibold">{pub.academicYear}</td>
                      <td className="py-3 px-4 font-mono">
                        {pub.allocationId} (v{pub.allocationVersion})
                      </td>
                      <td className="py-3 px-4">{pub.publicationStatus}</td>
                      <td className="py-3 px-4">{pub.approvedByName || pub.approvedBy}</td>
                      <td className="py-3 px-4 text-fleet-muted">
                        {pub.publishedAt ? new Date(pub.publishedAt).toLocaleString() : '—'}
                      </td>
                      <td className="py-3 px-4 font-mono">{pub.reconciliationStatus}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
        </div>
      ) : allocations.length === 0 ? (
        <EmptyState
          icon={CalendarRange}
          title="No Annual Allocations Configured"
          description="Create your first academic year to begin staging annual bus, driver, and route drafts without affecting live operations."
          actionLabel="New Academic Year"
          onAction={() => setCreateOpen(true)}
        />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
          {/* Left: Academic Year & Version List */}
          <div className="lg:col-span-5 bg-fleet-deep border border-white/10 rounded-2xl overflow-hidden">
            <div className="px-4 py-3 border-b border-white/10 flex items-center justify-between">
              <span className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                <Layers className="w-3.5 h-3.5" />
                <span>Allocations ({allocations.length})</span>
              </span>
            </div>
            <div className="divide-y divide-white/10 max-h-[600px] overflow-y-auto">
              {allocations.map((item) => {
                const isSelected = selectedAllocation?.allocationId === item.allocationId;
                return (
                  <button
                    key={item.allocationId}
                    type="button"
                    onClick={() => setSelectedId(item.allocationId)}
                    className={`w-full text-left p-4 transition-colors ${
                      isSelected ? 'bg-fleet-cyan/10' : 'hover:bg-white/[0.03]'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="text-sm font-bold text-fleet-offwhite">
                        {item.academicYear} · v{item.version}
                      </span>
                      <span
                        className={`px-2 py-0.5 rounded-full border text-[10px] font-mono font-bold ${getStatusBadgeClasses(
                          item.status
                        )}`}
                      >
                        {item.status}
                      </span>
                    </div>
                    <div className="mt-1.5 flex items-center justify-between text-[11px] text-fleet-muted">
                      <span>Effective: {item.effectiveFrom}</span>
                      <span>Routes: {getAllocationRouteCount(item)}</span>
                    </div>
                    <div className="mt-1 text-[10px] font-mono text-fleet-muted/70">
                      Created {new Date(item.createdAt).toLocaleDateString()} · {item.allocationId}
                    </div>
                  </button>
                );
              })}
            </div>
          </div>

          {/* Right: Allocation Details & Draft Management */}
          {selectedAllocation && (
            <div className="lg:col-span-7 space-y-5">
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <h3 className="text-lg font-bold text-fleet-offwhite">
                        {selectedAllocation.academicYear} (Version {selectedAllocation.version})
                      </h3>
                      <span
                        className={`px-2.5 py-0.5 rounded-full border text-[10px] font-mono font-bold ${getStatusBadgeClasses(
                          selectedAllocation.status
                        )}`}
                      >
                        {selectedAllocation.status}
                      </span>
                    </div>
                    <p className="text-xs font-mono text-fleet-muted mt-1">
                      ID: {selectedAllocation.allocationId}
                      {selectedAllocation.parentAllocationId
                        ? ` · Duplicated from ${selectedAllocation.parentAllocationId}`
                        : ''}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <button
                      type="button"
                      disabled={isSaving}
                      onClick={handleDuplicateVersion}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white/5 hover:bg-white/10 border border-white/15 text-xs font-semibold text-fleet-offwhite transition-colors disabled:opacity-50"
                    >
                      <Copy className="w-3.5 h-3.5" />
                      <span>Duplicate as New Version</span>
                    </button>
                    {isSelectedEditable && (
                      <button
                        type="button"
                        disabled={isSaving}
                        onClick={handleArchiveDraft}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-rose-500/10 hover:bg-rose-500/20 border border-rose-500/30 text-xs font-semibold text-rose-200 transition-colors disabled:opacity-50"
                      >
                        <Archive className="w-3.5 h-3.5" />
                        <span>Archive Draft</span>
                      </button>
                    )}
                    {canDeleteSelected && (
                      <button
                        type="button"
                        disabled={isSaving}
                        onClick={handleDeleteAllocation}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-red-500/10 hover:bg-red-500/20 border border-red-500/30 text-xs font-semibold text-red-200 transition-colors disabled:opacity-50"
                      >
                        <span>Delete</span>
                      </button>
                    )}
                  </div>
                </div>

                {!isSelectedEditable && (
                  <div className="px-3 py-2 rounded-xl bg-white/5 border border-white/10 text-xs text-fleet-muted">
                    This record has status <strong className="text-fleet-offwhite">{selectedAllocation.status}</strong> and is locked to preserve history. Use <strong>Duplicate as New Version</strong> to create an editable draft.
                  </div>
                )}

                <form onSubmit={handleSaveMetadata} className="space-y-3">
                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                    <div>
                      <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                        Effective From
                      </label>
                      <input
                        type="date"
                        required
                        disabled={!isSelectedEditable || isSaving}
                        value={editEffectiveFrom}
                        onChange={(e) => setEditEffectiveFrom(e.target.value)}
                        className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite disabled:opacity-60"
                      />
                    </div>
                    <div>
                      <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                        Effective To (Optional)
                      </label>
                      <input
                        type="date"
                        disabled={!isSelectedEditable || isSaving}
                        value={editEffectiveTo}
                        onChange={(e) => setEditEffectiveTo(e.target.value)}
                        className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite disabled:opacity-60"
                      />
                    </div>
                  </div>
                  <div>
                    <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                      Notes
                    </label>
                    <textarea
                      rows={3}
                      disabled={!isSelectedEditable || isSaving}
                      value={editNotes}
                      onChange={(e) => setEditNotes(e.target.value)}
                      placeholder="Notes for this annual allocation draft..."
                      className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite disabled:opacity-60"
                    />
                  </div>
                  {isSelectedEditable && (
                    <div className="flex justify-end">
                      <button
                        type="submit"
                        disabled={isSaving}
                        className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-50"
                      >
                        <Save className="w-3.5 h-3.5" />
                        <span>{isSaving ? 'Saving...' : 'Save Draft Metadata'}</span>
                      </button>
                    </div>
                  )}
                </form>
              </div>

              {/* Document Extraction (M4: PDF / Excel / CSV) */}
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                    <FileSpreadsheet className="w-3.5 h-3.5" />
                    <span>Document Extraction (PDF / Excel / CSV)</span>
                  </h4>
                  {isSelectedEditable && (
                    <label
                      className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-fleet-cyan/15 hover:bg-fleet-cyan/25 border border-fleet-cyan/30 text-xs font-semibold text-fleet-cyan cursor-pointer transition-colors ${
                        isParsing ? 'opacity-50 pointer-events-none' : ''
                      }`}
                    >
                      <Upload className="w-3.5 h-3.5" />
                      <span>{isParsing ? 'Extracting...' : 'Upload & Extract'}</span>
                      <input
                        type="file"
                        accept=".pdf,.xlsx,.xls,.csv"
                        disabled={isParsing}
                        onChange={handleDocumentUpload}
                        className="hidden"
                      />
                    </label>
                  )}
                </div>

                {selectedAllocation.sourceDocument ? (
                  <div className="p-3 rounded-xl bg-fleet-navy/70 border border-white/10 text-xs space-y-1.5">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <span className="font-semibold text-fleet-offwhite">
                        {selectedAllocation.sourceDocument.fileName}
                      </span>
                      <span className="font-mono text-[11px] text-fleet-cyan">
                        {selectedAllocation.sourceDocument.extractionMethod || 'PARSED'} ·{' '}
                        {Math.round(
                          (selectedAllocation.sourceDocument.overallConfidence || 0) * 100
                        )}
                        % confidence
                      </span>
                    </div>
                    {selectedAllocation.sourceDocument.extractionErrors &&
                      selectedAllocation.sourceDocument.extractionErrors.length > 0 && (
                        <div className="text-rose-300 text-[11px]">
                          {selectedAllocation.sourceDocument.extractionErrors.join(' ')}
                        </div>
                      )}
                  </div>
                ) : (
                  <p className="text-xs text-fleet-muted">
                    Upload the official annual bus allocation PDF, Excel (.xlsx/.xls), or CSV to extract routes, buses, drivers, and stops into this staged draft.
                  </p>
                )}

                {selectedAllocation.extractedRoutes &&
                  selectedAllocation.extractedRoutes.length > 0 && (
                    <div className="divide-y divide-white/10 border border-white/10 rounded-xl max-h-60 overflow-y-auto">
                      {selectedAllocation.extractedRoutes.map((er) => (
                        <div key={er.proposedRouteId} className="p-3 text-xs space-y-1">
                          <div className="flex items-center justify-between gap-2">
                            <span className="font-semibold text-fleet-offwhite">
                              {er.routeName}
                            </span>
                            <span className="font-mono text-[10px] px-2 py-0.5 rounded-full bg-white/5 border border-white/10 text-fleet-cyan">
                              {Math.round(er.confidence * 100)}% conf · {er.rawStops.length} stops
                            </span>
                          </div>
                          <div className="text-[11px] text-fleet-muted">
                            Bus: {er.rawBusRef || '—'} · Driver: {er.rawDriverName || '—'}{' '}
                            {er.rawDriverPhone ? `(${er.rawDriverPhone})` : ''}
                          </div>
                          {er.warnings.length > 0 && (
                            <div className="text-[11px] text-amber-300">
                              {er.warnings.join(' · ')}
                            </div>
                          )}
                        </div>
                      ))}
                    </div>
                  )}
              </div>

              {/* Entity Matching & Admin Review (M5) */}
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                      <UserCheck className="w-3.5 h-3.5" />
                      <span>Entity Matching & Review (Drivers, Buses & Stops)</span>
                    </h4>
                    <p className="text-[11px] text-fleet-muted/80 mt-0.5">
                      Matching links extracted rows to permanent master records without modifying live operations or approving publication.
                    </p>
                  </div>
                  {isSelectedEditable &&
                    selectedAllocation.extractedRoutes &&
                    selectedAllocation.extractedRoutes.length > 0 && (
                      <button
                        type="button"
                        disabled={isMatching}
                        onClick={handleRunMatching}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-50"
                      >
                        <span>{isMatching ? 'Matching...' : 'Run Matching'}</span>
                      </button>
                    )}
                </div>

                {selectedAllocation.matchingSummary && (
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-2 text-[11px]">
                    <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                      <p className="text-fleet-muted font-mono">Drivers</p>
                      <p className="font-bold text-fleet-offwhite mt-0.5">
                        {selectedAllocation.matchingSummary.matchedDrivers}/{selectedAllocation.matchingSummary.totalDrivers} matched
                      </p>
                      <p className="text-[10px] text-amber-300">
                        {selectedAllocation.matchingSummary.ambiguousDrivers} ambig · {selectedAllocation.matchingSummary.inactiveDrivers} inactive
                      </p>
                    </div>
                    <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                      <p className="text-fleet-muted font-mono">Buses</p>
                      <p className="font-bold text-fleet-offwhite mt-0.5">
                        {selectedAllocation.matchingSummary.matchedBuses}/{selectedAllocation.matchingSummary.totalBuses} matched
                      </p>
                      <p className="text-[10px] text-amber-300">
                        {selectedAllocation.matchingSummary.unmatchedBuses} unmatched · {selectedAllocation.matchingSummary.conflictingBuses} conflicts
                      </p>
                    </div>
                    <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                      <p className="text-fleet-muted font-mono">Stops</p>
                      <p className="font-bold text-fleet-offwhite mt-0.5">
                        {selectedAllocation.matchingSummary.matchedStops}/{selectedAllocation.matchingSummary.totalStops} matched
                      </p>
                      <p className="text-[10px] text-amber-300">
                        {selectedAllocation.matchingSummary.newStopCandidates} new · {selectedAllocation.matchingSummary.needsReviewStops} review
                      </p>
                    </div>
                    <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                      <p className="text-fleet-muted font-mono">Awaiting Review</p>
                      <p className="text-base font-bold text-amber-300 mt-0.5">
                        {selectedAllocation.matchingSummary.itemsAwaitingReview}
                      </p>
                    </div>
                  </div>
                )}

                {selectedAllocation.matchingResults && selectedAllocation.matchingResults.length > 0 ? (
                  <div className="space-y-3 max-h-96 overflow-y-auto pr-1">
                    {selectedAllocation.matchingResults.map((rm) => (
                      <div key={rm.proposedRouteId} className="p-3 rounded-xl bg-fleet-navy/60 border border-white/10 space-y-2.5 text-xs">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-bold text-fleet-offwhite">{rm.routeName}</span>
                          {rm.busMatch.conflictFlag && (
                            <span className="px-2 py-0.5 rounded-full bg-rose-500/20 border border-rose-500/40 text-[10px] font-mono text-rose-200">
                              Bus Conflict ({(rm.busMatch.conflictRoutes || []).join(', ')})
                            </span>
                          )}
                        </div>

                        {/* Driver Review Row */}
                        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-white/10 pt-2">
                          <div>
                            <span className="font-mono text-[10px] text-fleet-muted">DRIVER: </span>
                            <span className="text-fleet-offwhite">
                              {getRollbackAwareDriverLabel(rm.driverMatch, rm.driverDecision, drivers)}
                            </span>
                            <span className="ml-2 text-[10px] font-mono text-fleet-cyan">
                              ({rm.driverDecision?.confirmed ? 'ADMIN CONFIRMED' : rm.driverMatch.status} · {Math.round(rm.driverMatch.confidence * 100)}%)
                            </span>
                          </div>
                          {isSelectedEditable && (
                            <select
                              disabled={isMatching}
                              value={rm.driverDecision?.selectedDriverId || rm.driverMatch.matchedDriverId || ''}
                              onChange={(e) => {
                                if (e.target.value) {
                                  handleConfirmMatch({
                                    proposedRouteId: rm.proposedRouteId,
                                    targetType: 'DRIVER',
                                    selectedId: e.target.value,
                                  });
                                }
                              }}
                              className="px-2 py-1 rounded-lg bg-fleet-deep border border-white/15 text-[11px] text-fleet-offwhite"
                            >
                              <option value="">Select permanent driver...</option>
                              {drivers.filter((d) => d.active).map((d) => (
                                <option key={d.uid} value={d.uid}>
                                  {d.name} ({d.phoneNumber || d.customId})
                                </option>
                              ))}
                            </select>
                          )}
                        </div>

                        {/* Bus Review Row */}
                        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-white/10 pt-2">
                          <div>
                            <span className="font-mono text-[10px] text-fleet-muted">BUS: </span>
                            <span className="text-fleet-offwhite">
                              {getRollbackAwareBusLabel(rm.busMatch, rm.busDecision, buses)}
                            </span>
                            <span className="ml-2 text-[10px] font-mono text-fleet-cyan">
                              ({rm.busDecision?.confirmed ? 'ADMIN CONFIRMED' : rm.busMatch.status} · {Math.round(rm.busMatch.confidence * 100)}%)
                            </span>
                          </div>
                          {isSelectedEditable && (
                            <select
                              disabled={isMatching}
                              value={rm.busDecision?.selectedBusId || rm.busMatch.matchedBusId || ''}
                              onChange={(e) => {
                                if (e.target.value) {
                                  handleConfirmMatch({
                                    proposedRouteId: rm.proposedRouteId,
                                    targetType: 'BUS',
                                    selectedId: e.target.value,
                                  });
                                }
                              }}
                              className="px-2 py-1 rounded-lg bg-fleet-deep border border-white/15 text-[11px] text-fleet-offwhite"
                            >
                              <option value="">Select existing bus...</option>
                              {buses.filter((b) => b.active).map((b) => (
                                <option key={b.busId} value={b.busId}>
                                  {b.busId} ({b.registrationNumber})
                                </option>
                              ))}
                            </select>
                          )}
                        </div>

                        {/* Stop Review Rows */}
                        <div className="border-t border-white/10 pt-2 space-y-1.5">
                          <span className="font-mono text-[10px] text-fleet-muted block">
                            STOPS ({rm.stopMatches.length}):
                          </span>
                          {rm.stopMatches.map((sm, sIdx) => (
                            <div key={`${rm.proposedRouteId}-s-${sIdx}`} className="flex flex-wrap items-center justify-between gap-2 text-[11px]">
                              <div>
                                <span className="font-mono text-fleet-muted mr-1.5">#{sm.order}</span>
                                <span className="text-fleet-offwhite">{sm.rawStopName}</span>
                                <span className="ml-2 font-mono text-[10px] text-fleet-cyan">
                                  ({sm.adminDecision?.confirmed ? `CONFIRMED: ${sm.adminDecision.action}` : sm.status})
                                </span>
                              </div>
                              {isSelectedEditable && (
                                <div className="flex items-center gap-1.5">
                                  <select
                                    disabled={isMatching}
                                    value={sm.adminDecision?.selectedMasterStopId || sm.matchedMasterStopId || ''}
                                    onChange={(e) => {
                                      if (e.target.value) {
                                        handleConfirmMatch({
                                          proposedRouteId: rm.proposedRouteId,
                                          targetType: 'STOP',
                                          stopIndex: sIdx,
                                          stopAction: 'LINK_MASTER',
                                          selectedId: e.target.value,
                                        });
                                      }
                                    }}
                                    className="px-2 py-1 rounded-lg bg-fleet-deep border border-white/15 text-[11px] text-fleet-offwhite max-w-[180px]"
                                  >
                                    <option value="">Link master stop...</option>
                                    {masterStops.filter((ms) => ms.active).map((ms) => (
                                      <option key={ms.stopId} value={ms.stopId}>
                                        {ms.name}
                                      </option>
                                    ))}
                                  </select>
                                  <button
                                    type="button"
                                    disabled={isMatching}
                                    onClick={() =>
                                      handleConfirmMatch({
                                        proposedRouteId: rm.proposedRouteId,
                                        targetType: 'STOP',
                                        stopIndex: sIdx,
                                        stopAction: 'NEW_STOP_CANDIDATE',
                                      })
                                    }
                                    className="px-2 py-1 rounded-lg bg-amber-500/15 border border-amber-500/30 text-[10px] text-amber-200 hover:bg-amber-500/25"
                                  >
                                    New Stop
                                  </button>
                                </div>
                              )}
                            </div>
                          ))}
                        </div>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="text-xs text-fleet-muted">
                    Extract a PDF/Excel/CSV document above, then click <strong>Run Matching</strong> to link drivers, buses, and stops against master records.
                  </p>
                )}
              </div>

              {/* Validation & Document Comparison (M6) */}
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                      <CheckCircle2 className="w-3.5 h-3.5" />
                      <span>Validation & Document Comparison</span>
                    </h4>
                    <p className="text-[11px] text-fleet-muted/80 mt-0.5">
                      Cross-checks extracted document data against matched master records without modifying live operations.
                    </p>
                  </div>
                  {isSelectedEditable &&
                    selectedAllocation.extractedRoutes &&
                    selectedAllocation.extractedRoutes.length > 0 && (
                      <button
                        type="button"
                        disabled={isValidating}
                        onClick={handleRunValidation}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-50"
                      >
                        <span>{isValidating ? 'Validating...' : 'Run Validation'}</span>
                      </button>
                    )}
                </div>

                {selectedAllocation.validationReport ? (
                  <div className="space-y-3">
                    {selectedAllocation.validationReport.isStale && (
                      <div className="p-2.5 rounded-xl bg-amber-500/15 border border-amber-500/30 text-xs text-amber-200">
                        Stale validation report ({selectedAllocation.validationReport.staleReason || 'draft changed'}). Re-run validation before M7/M8.
                      </div>
                    )}

                    <div className="grid grid-cols-2 sm:grid-cols-5 gap-2 text-[11px]">
                      <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                        <p className="text-fleet-muted font-mono">Status</p>
                        <p className="font-bold text-fleet-cyan mt-0.5">
                          {selectedAllocation.validationReport.status}
                        </p>
                      </div>
                      <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                        <p className="text-fleet-muted font-mono">Valid Routes</p>
                        <p className="font-bold text-fleet-offwhite mt-0.5">
                          {selectedAllocation.validationReport.overview.validRoutes}/{selectedAllocation.validationReport.overview.totalRoutes}
                        </p>
                      </div>
                      <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                        <p className="text-fleet-muted font-mono">Errors / Warn</p>
                        <p className="font-bold text-rose-300 mt-0.5">
                          {selectedAllocation.validationReport.errorCount} err ·{' '}
                          <span className="text-amber-300">{selectedAllocation.validationReport.warningCount} warn</span>
                        </p>
                      </div>
                      <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                        <p className="text-fleet-muted font-mono">Conflicts</p>
                        <p className="font-bold text-fleet-offwhite mt-0.5">
                          {selectedAllocation.validationReport.overview.driverConflicts} drv · {selectedAllocation.validationReport.overview.busConflicts} bus
                        </p>
                      </div>
                      <div className="p-2.5 rounded-xl bg-fleet-navy/70 border border-white/10">
                        <p className="text-fleet-muted font-mono">Coords / Stops</p>
                        <p className="font-bold text-fleet-offwhite mt-0.5">
                          {selectedAllocation.validationReport.overview.missingCoordinates} coords · {selectedAllocation.validationReport.overview.stopIssues} stops
                        </p>
                      </div>
                    </div>

                    {/* Category Filters */}
                    <div className="flex flex-wrap gap-1.5 text-[11px]">
                      {[
                        'ALL',
                        'DRIVERS',
                        'BUSES',
                        'STOPS',
                        'ROUTES',
                        'DOCUMENT_COMPARISON',
                        'COORDINATES',
                        'DUPLICATE_ASSIGNMENTS',
                      ].map((cat) => (
                        <button
                          key={cat}
                          type="button"
                          onClick={() => setValidationFilter(cat)}
                          className={`px-2.5 py-1 rounded-lg font-mono border transition-colors ${
                            validationFilter === cat
                              ? 'bg-fleet-cyan/20 border-fleet-cyan/40 text-fleet-cyan'
                              : 'bg-fleet-navy/50 border-white/10 text-fleet-muted hover:text-fleet-offwhite'
                          }`}
                        >
                          {cat}
                        </button>
                      ))}
                    </div>

                    {/* Findings List */}
                    <div className="space-y-2 max-h-80 overflow-y-auto pr-1">
                      {selectedAllocation.validationReport.findings
                        .filter((f) => validationFilter === 'ALL' || f.category === validationFilter)
                        .map((f) => (
                          <div
                            key={f.issueId}
                            className="p-3 rounded-xl bg-fleet-navy/60 border border-white/10 text-xs space-y-1.5"
                          >
                            <div className="flex flex-wrap items-center justify-between gap-2">
                              <div className="flex items-center gap-2">
                                <span
                                  className={`px-2 py-0.5 rounded-full font-mono text-[10px] font-bold border ${
                                    f.severity === 'ERROR'
                                      ? 'bg-rose-500/20 text-rose-200 border-rose-500/40'
                                      : f.severity === 'WARNING'
                                        ? 'bg-amber-500/20 text-amber-200 border-amber-500/40'
                                        : 'bg-blue-500/20 text-blue-200 border-blue-500/40'
                                  }`}
                                >
                                  {f.severity}
                                </span>
                                <span className="font-mono text-[10px] text-fleet-muted">
                                  {f.category} {f.affectedRouteName ? `· ${f.affectedRouteName}` : ''}
                                </span>
                              </div>
                              {f.resolved && (
                                <span className="text-[10px] font-mono text-emerald-300">
                                  REVIEWED ({f.resolutionReason})
                                </span>
                              )}
                            </div>
                            <p className="text-fleet-offwhite">{f.explanation}</p>
                            {(f.extractedValue || f.masterValue) && (
                              <p className="text-[11px] font-mono text-fleet-muted">
                                Doc: {f.extractedValue || '—'} | FleetX: {f.masterValue || '—'}
                              </p>
                            )}
                            <p className="text-[11px] text-fleet-cyan/90">
                              Resolution: {f.suggestedResolution}
                            </p>
                            {isSelectedEditable && !f.resolved && f.severity === 'WARNING' && (
                              <div className="flex items-center gap-2 pt-1">
                                <input
                                  type="text"
                                  value={resolutionReasons[f.issueId] || ''}
                                  onChange={(e) =>
                                    setResolutionReasons((prev) => ({
                                      ...prev,
                                      [f.issueId]: e.target.value,
                                    }))
                                  }
                                  placeholder="Explain why this warning is acceptable..."
                                  className="flex-1 px-2.5 py-1 rounded-lg bg-fleet-deep border border-white/15 text-[11px] text-fleet-offwhite"
                                />
                                <button
                                  type="button"
                                  disabled={isValidating}
                                  onClick={() => handleResolveIssue(f.issueId)}
                                  className="px-2.5 py-1 rounded-lg bg-emerald-500/20 border border-emerald-500/40 text-[11px] text-emerald-200 hover:bg-emerald-500/30"
                                >
                                  Mark Reviewed
                                </button>
                              </div>
                            )}
                          </div>
                        ))}
                    </div>
                  </div>
                ) : (
                  <p className="text-xs text-fleet-muted">
                    Run entity matching above, then click <strong>Run Validation</strong> to inspect conflicts, missing coordinates, and document-to-configuration diffs.
                  </p>
                )}
              </div>

              {/* Map-Based Annual Route Review (M7) */}
              <AnnualRouteMapReview
                allocation={selectedAllocation}
                masterStops={masterStops}
                isEditable={isSelectedEditable}
                isBusy={isMatching || isValidating}
                onRunValidation={handleRunValidation}
                onSaveRouteReview={async ({ proposedRouteId, stops, reason }) => {
                  await saveAnnualRouteDraftReview({
                    allocationId: selectedAllocation.allocationId,
                    proposedRouteId,
                    stops,
                    reason,
                  });
                  setToast({
                    type: 'success',
                    message: `Saved map review changes for ${proposedRouteId}. Re-run validation.`,
                  });
                }}
              />

              {/* Approval & Publication Workflow (M8) */}
              <AnnualPublicationPanel
                allocation={selectedAllocation}
                publications={publications}
                onToast={(type, message) => setToast({ type, message })}
              />

              {/* Proposed Routes Preview */}
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-3">
                <div className="flex items-center justify-between">
                  <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                    <RouteIcon className="w-3.5 h-3.5" />
                    <span>Proposed Routes & Assignments ({selectedAllocation.proposedRoutes.length})</span>
                  </h4>
                  <span className="text-[11px] font-mono text-fleet-muted flex items-center gap-1">
                    <FileSpreadsheet className="w-3.5 h-3.5" />
                    <span>Map review arrives in M7</span>
                  </span>
                </div>

                {selectedAllocation.proposedRoutes.length === 0 ? (
                  <p className="text-xs text-fleet-muted py-4">
                    No proposed routes staged in this draft yet.
                  </p>
                ) : (
                  <div className="divide-y divide-white/10 border border-white/10 rounded-xl">
                    {selectedAllocation.proposedRoutes.map((pr) => (
                      <div key={pr.proposedRouteId} className="p-3 text-xs flex flex-wrap items-center justify-between gap-2">
                        <div>
                          <p className="font-semibold text-fleet-offwhite">{pr.routeName}</p>
                          <p className="text-[11px] text-fleet-muted flex items-center gap-3 mt-0.5">
                            <span className="inline-flex items-center gap-1">
                              <Bus className="w-3 h-3" /> {pr.busId || 'Unassigned'}
                            </span>
                            <span className="inline-flex items-center gap-1">
                              <UserCheck className="w-3 h-3" /> {pr.driverId || 'Unassigned'}
                            </span>
                          </p>
                        </div>
                        <span className="font-mono text-[11px] text-fleet-cyan">
                          {pr.stops.length} stops
                        </span>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              {/* Version History */}
              <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-3">
                <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
                  <Clock className="w-3.5 h-3.5" />
                  <span>Version History — {selectedAllocation.academicYear}</span>
                </h4>
                <div className="space-y-2">
                  {selectedYearVersions.map((ver) => (
                    <div
                      key={ver.allocationId}
                      onClick={() => setSelectedId(ver.allocationId)}
                      className={`p-3 rounded-xl border text-xs cursor-pointer flex items-center justify-between ${
                        ver.allocationId === selectedAllocation.allocationId
                          ? 'bg-fleet-cyan/10 border-fleet-cyan/30'
                          : 'bg-fleet-navy/60 border-white/10 hover:bg-white/5'
                      }`}
                    >
                      <div>
                        <span className="font-bold text-fleet-offwhite">v{ver.version}</span>
                        <span className="ml-2 font-mono text-[11px] text-fleet-muted">
                          {ver.allocationId}
                        </span>
                      </div>
                      <span
                        className={`px-2 py-0.5 rounded-full border text-[10px] font-mono font-bold ${getStatusBadgeClasses(
                          ver.status
                        )}`}
                      >
                        {ver.status}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Create Academic Year Modal */}
      {createOpen && (
        <div className="fixed inset-0 z-50 bg-slate-950/75 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-fleet-deep border border-white/15 rounded-2xl max-w-md w-full p-5 space-y-4 shadow-2xl">
            <div className="flex items-center justify-between">
              <h3 className="text-base font-bold text-fleet-offwhite">Create Academic Year</h3>
              <button
                type="button"
                onClick={() => setCreateOpen(false)}
                className="p-1 rounded-lg text-fleet-muted hover:text-fleet-offwhite"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <form onSubmit={handleCreateAcademicYear} className="space-y-3">
              {createError && (
                <div
                  role="alert"
                  className="p-3 rounded-xl bg-rose-500/15 border border-rose-500/30 text-xs text-rose-200 flex items-start gap-2"
                >
                  <ShieldAlert className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
                  <span>{createError}</span>
                </div>
              )}
              <div>
                <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                  Academic Year (YYYY-YYYY)
                </label>
                <input
                  type="text"
                  required
                  value={newYear}
                  onChange={(e) => setNewYear(e.target.value)}
                  placeholder="2026-2027"
                  className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
                />
              </div>
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                    Effective From
                  </label>
                  <input
                    type="date"
                    required
                    value={newEffectiveFrom}
                    onChange={(e) => setNewEffectiveFrom(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
                  />
                </div>
                <div>
                  <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                    Effective To (Optional)
                  </label>
                  <input
                    type="date"
                    value={newEffectiveTo}
                    onChange={(e) => setNewEffectiveTo(e.target.value)}
                    className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
                  />
                </div>
              </div>
              <div>
                <label className="block text-[11px] font-mono uppercase text-fleet-muted mb-1">
                  Notes
                </label>
                <textarea
                  rows={2}
                  value={newNotes}
                  onChange={(e) => setNewNotes(e.target.value)}
                  placeholder="Initial draft notes..."
                  className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
                />
              </div>
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setCreateOpen(false)}
                  className="px-3 py-2 rounded-xl text-xs font-semibold text-fleet-muted hover:text-fleet-offwhite"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSubmitting}
                  className="px-4 py-2 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-50"
                >
                  {isSubmitting ? 'Creating...' : 'Create Draft'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};

export default AnnualAllocations;
