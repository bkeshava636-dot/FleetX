import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Database,
  Play,
  RefreshCw,
  ShieldAlert,
  ShieldCheck,
  X,
} from 'lucide-react';
import { useAdminAuth } from '../../context/AdminAuthContext';
import {
  computeRouteStateFingerprint,
  CoordinateSafetyReport,
  executeStopMasterMigration,
  formatMigrationError,
  runStopMigrationDryRun,
  StopMigrationDryRunResult,
  StopMigrationExecuteResult,
} from '../../services/stopMigrationService';
import { MasterStop, Route } from '../../types/admin';

type MigrationUiStatus =
  | 'IDLE'
  | 'DRY_RUN_READY'
  | 'STALE'
  | 'IN_PROGRESS'
  | 'COMPLETED'
  | 'PARTIAL_FAILURE'
  | 'FAILED';

type PreviewTab = 'MASTERS' | 'ROUTES' | 'DUPLICATES' | 'COORDINATES';

interface StopMasterMigrationPanelProps {
  routes: Route[];
  masterStops: MasterStop[];
  onNotify?: (type: 'success' | 'error', message: string) => void;
}

export const StopMasterMigrationPanel: React.FC<StopMasterMigrationPanelProps> = ({
  routes,
  masterStops,
  onNotify,
}) => {
  const { currentUser, profile, isAdmin } = useAdminAuth();
  const isActiveAdmin = Boolean(
    currentUser && isAdmin && profile?.role === 'ADMIN' && profile?.active === true
  );

  const [status, setStatus] = useState<MigrationUiStatus>('IDLE');
  const [isDryRunning, setIsDryRunning] = useState(false);
  const [isExecuting, setIsExecuting] = useState(false);
  const [dryRunResult, setDryRunResult] = useState<StopMigrationDryRunResult | null>(null);
  const [safetyReport, setSafetyReport] = useState<CoordinateSafetyReport | null>(null);
  const [executeResult, setExecuteResult] = useState<StopMigrationExecuteResult | null>(null);
  const [dryRunFingerprint, setDryRunFingerprint] = useState<string | null>(null);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const [showDetails, setShowDetails] = useState(true);
  const [activeTab, setActiveTab] = useState<PreviewTab>('MASTERS');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const inFlightRef = useRef(false);

  const currentFingerprint = useMemo(
    () => computeRouteStateFingerprint(routes, masterStops.length),
    [routes, masterStops.length]
  );

  const liveEmbeddedStopsCount = useMemo(
    () => routes.reduce((acc, r) => acc + (Array.isArray(r.stops) ? r.stops.length : 0), 0),
    [routes]
  );

  const routeNameMap = useMemo(() => {
    const map = new Map<string, string>();
    for (const r of routes) map.set(r.routeId, r.name || r.routeId);
    return map;
  }, [routes]);

  // Mark preview stale if Firestore routes or master stops change after dry-run
  useEffect(() => {
    if (
      dryRunResult &&
      dryRunFingerprint &&
      dryRunFingerprint !== currentFingerprint &&
      status === 'DRY_RUN_READY'
    ) {
      setStatus('STALE');
    }
  }, [currentFingerprint, dryRunFingerprint, dryRunResult, status]);

  const isStale = Boolean(
    dryRunResult && dryRunFingerprint && dryRunFingerprint !== currentFingerprint
  );

  const hasPendingWork = Boolean(
    dryRunResult &&
      (dryRunResult.summary.newMasterStopsCount > 0 ||
        dryRunResult.summary.routesToUpdateCount > 0)
  );

  const canExecute = Boolean(
    isActiveAdmin &&
      !isDryRunning &&
      !isExecuting &&
      status === 'DRY_RUN_READY' &&
      !isStale &&
      safetyReport?.isSafe &&
      hasPendingWork
  );

  if (!isActiveAdmin) {
    return null;
  }

  const handleDryRun = async () => {
    if (inFlightRef.current) return;
    inFlightRef.current = true;
    setIsDryRunning(true);
    setErrorMessage(null);
    setExecuteResult(null);

    try {
      const { result, safety } = await runStopMigrationDryRun();
      setDryRunResult(result);
      setSafetyReport(safety);
      setDryRunFingerprint(currentFingerprint);
      setStatus('DRY_RUN_READY');
      setShowDetails(true);
      onNotify?.(
        safety.isSafe ? 'success' : 'error',
        safety.isSafe
          ? `Dry run complete: ${result.summary.newMasterStopsCount} master(s), ${result.summary.routesToUpdateCount} route update(s).`
          : 'Dry run completed with coordinate safety or ambiguity blockers.'
      );
    } catch (err) {
      const msg = formatMigrationError(err);
      setErrorMessage(msg);
      setStatus('FAILED');
      onNotify?.('error', msg);
    } finally {
      setIsDryRunning(false);
      inFlightRef.current = false;
    }
  };

  const handleExecuteMigration = async () => {
    if (!canExecute || inFlightRef.current) return;
    inFlightRef.current = true;
    setIsExecuting(true);
    setConfirmOpen(false);
    setErrorMessage(null);
    setStatus('IN_PROGRESS');

    try {
      const res = await executeStopMasterMigration();
      setExecuteResult(res);
      if ((res.ambiguousDuplicates || []).length > 0) {
        setStatus('PARTIAL_FAILURE');
        onNotify?.('error', 'Migration completed with ambiguous duplicates requiring review.');
      } else {
        setStatus('COMPLETED');
        onNotify?.(
          'success',
          `Migration complete: ${res.summary.newMasterStopsCount} masters created, ${res.summary.routesToUpdateCount} routes updated.`
        );
      }
    } catch (err) {
      const msg = formatMigrationError(err);
      setErrorMessage(msg);
      setStatus('FAILED');
      onNotify?.('error', msg);
    } finally {
      setIsExecuting(false);
      inFlightRef.current = false;
    }
  };

  const exactMerges = useMemo(
    () => (dryRunResult?.newMasterStops || []).filter((m) => (m.legacyStopIds || []).length > 1),
    [dryRunResult]
  );

  const coordBuckets = useMemo(() => {
    const masters = dryRunResult?.newMasterStops || [];
    const valid = masters.filter(
      (m) =>
        typeof m.latitude === 'number' &&
        typeof m.longitude === 'number' &&
        Number.isFinite(m.latitude) &&
        Number.isFinite(m.longitude) &&
        !(m.latitude === 0 && m.longitude === 0)
    );
    const missing = masters.filter((m) => m.latitude === null && m.longitude === null);
    const invalid = masters.filter(
      (m) => !valid.includes(m) && !missing.includes(m)
    );
    return { valid, missing, invalid };
  }, [dryRunResult]);

  const statusBadgeClass: Record<MigrationUiStatus, string> = {
    IDLE: 'bg-slate-100 text-slate-700 border-slate-200',
    DRY_RUN_READY: 'bg-blue-50 text-blue-700 border-blue-200',
    STALE: 'bg-amber-50 text-amber-800 border-amber-200',
    IN_PROGRESS: 'bg-indigo-50 text-indigo-700 border-indigo-200',
    COMPLETED: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    PARTIAL_FAILURE: 'bg-amber-50 text-amber-800 border-amber-200',
    FAILED: 'bg-red-50 text-red-700 border-red-200',
  };

  return (
    <div className="bg-white rounded-2xl border border-slate-200/80 shadow-sm p-5 space-y-4">
      <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-3">
        <div className="flex items-start gap-3">
          <div className="w-10 h-10 rounded-xl bg-blue-50 border border-blue-100 flex items-center justify-center shrink-0">
            <Database className="w-5 h-5 text-blue-600" />
          </div>
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">Stop Master Migration</h2>
              <span
                className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border ${statusBadgeClass[status]}`}
              >
                {status.replace('_', ' ')}
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              Preview canonical <code className="font-mono">stops</code> creation and{' '}
              <code className="font-mono">masterStopId</code> route links via{' '}
              <code className="font-mono">migrateStopsToMaster</code> before writing to Firestore.
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={handleDryRun}
            disabled={isDryRunning || isExecuting}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-semibold bg-slate-900 hover:bg-slate-800 text-white disabled:opacity-50 transition-colors"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isDryRunning ? 'animate-spin' : ''}`} />
            <span>{isDryRunning ? 'Running Dry Run...' : 'Run Dry Run'}</span>
          </button>

          <button
            type="button"
            onClick={() => setConfirmOpen(true)}
            disabled={!canExecute}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl text-xs font-semibold bg-blue-600 hover:bg-blue-700 text-white disabled:opacity-40 disabled:cursor-not-allowed transition-colors"
          >
            <Play className="w-3.5 h-3.5" />
            <span>{isExecuting ? 'Executing...' : 'Execute Stop Master Migration'}</span>
          </button>
        </div>
      </div>

      {/* Overview KPIs */}
      <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-7 gap-2.5">
        <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/70">
          <div className="text-[11px] text-slate-500 font-medium">Routes</div>
          <div className="text-lg font-bold text-slate-900">
            {dryRunResult ? dryRunResult.summary.totalRoutes : routes.length}
          </div>
        </div>
        <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/70">
          <div className="text-[11px] text-slate-500 font-medium">Embedded Stops</div>
          <div className="text-lg font-bold text-slate-900">
            {dryRunResult ? dryRunResult.summary.totalEmbeddedStops : liveEmbeddedStopsCount}
          </div>
        </div>
        <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/70">
          <div className="text-[11px] text-slate-500 font-medium">Existing Masters</div>
          <div className="text-lg font-bold text-slate-900">{masterStops.length}</div>
        </div>
        <div className="p-3 rounded-xl bg-blue-50/70 border border-blue-200/70">
          <div className="text-[11px] text-blue-700 font-medium">Proposed Masters</div>
          <div className="text-lg font-bold text-blue-900">
            {dryRunResult ? dryRunResult.summary.newMasterStopsCount : '—'}
          </div>
        </div>
        <div className="p-3 rounded-xl bg-slate-50 border border-slate-200/70">
          <div className="text-[11px] text-slate-500 font-medium">Exact Merges</div>
          <div className="text-lg font-bold text-slate-900">
            {dryRunResult ? dryRunResult.summary.mergedDuplicateCount : '—'}
          </div>
        </div>
        <div className="p-3 rounded-xl bg-amber-50/70 border border-amber-200/70">
          <div className="text-[11px] text-amber-800 font-medium">Fuzzy Suggestions</div>
          <div className="text-lg font-bold text-amber-900">
            {dryRunResult ? dryRunResult.summary.potentialFuzzyDuplicatesCount : '—'}
          </div>
        </div>
        <div className="p-3 rounded-xl bg-amber-50/70 border border-amber-200/70">
          <div className="text-[11px] text-amber-800 font-medium">Coord Review</div>
          <div className="text-lg font-bold text-amber-900">
            {safetyReport ? safetyReport.needsReviewCount : '—'}
          </div>
        </div>
      </div>

      {/* Banners */}
      {isStale && (
        <div className="flex items-start gap-2.5 p-3 rounded-xl bg-amber-50 border border-amber-200 text-xs text-amber-900">
          <AlertTriangle className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
          <div>
            <strong>Dry-run preview is stale.</strong> Route or Stop Master data changed since this
            preview was generated. Run Dry Run again before executing.
          </div>
        </div>
      )}

      {errorMessage && (
        <div className="flex items-start gap-2.5 p-3 rounded-xl bg-red-50 border border-red-200 text-xs text-red-800">
          <ShieldAlert className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          <div>{errorMessage}</div>
        </div>
      )}

      {safetyReport && (
        <div
          className={`flex items-start gap-2.5 p-3 rounded-xl border text-xs ${
            safetyReport.isSafe
              ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
              : 'bg-red-50 border-red-200 text-red-900'
          }`}
        >
          {safetyReport.isSafe ? (
            <ShieldCheck className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
          ) : (
            <ShieldAlert className="w-4 h-4 text-red-600 shrink-0 mt-0.5" />
          )}
          <div className="space-y-1">
            <div className="font-semibold">
              {safetyReport.isSafe
                ? 'Coordinate Safety Gate Passed'
                : 'Coordinate Safety Gate Failed — Execution Blocked'}
            </div>
            <div>
              Valid: <strong>{safetyReport.validCoordinatesCount}</strong> | Missing (
              <code className="font-mono">null</code>):{' '}
              <strong>{safetyReport.missingCoordinatesCount}</strong> | Invalid:{' '}
              <strong>{safetyReport.invalidCoordinatesCount}</strong> | Forbidden (0,0):{' '}
              <strong>{safetyReport.zeroZeroCount}</strong>
            </div>
            {safetyReport.issues.length > 0 && (
              <ul className="list-disc pl-4 space-y-0.5">
                {safetyReport.issues.map((issue, idx) => (
                  <li key={idx}>{issue}</li>
                ))}
              </ul>
            )}
          </div>
        </div>
      )}

      {executeResult && status === 'COMPLETED' && (
        <div className="flex items-start gap-2.5 p-3 rounded-xl bg-emerald-50 border border-emerald-200 text-xs text-emerald-900">
          <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0 mt-0.5" />
          <div>
            <strong>Migration Completed:</strong> Created{' '}
            <strong>{executeResult.summary.newMasterStopsCount}</strong> canonical Stop Master
            document(s) and updated <strong>{executeResult.summary.routesToUpdateCount}</strong>{' '}
            route(s).
          </div>
        </div>
      )}

      {/* Detailed Preview Tables */}
      {dryRunResult && (
        <div className="border border-slate-200 rounded-xl overflow-hidden">
          <div className="flex flex-wrap items-center justify-between gap-2 px-3 py-2 bg-slate-50 border-b border-slate-200">
            <div className="flex flex-wrap items-center gap-1.5">
              {(
                [
                  ['MASTERS', `Proposed Masters (${dryRunResult.newMasterStops.length})`],
                  ['ROUTES', `Route Updates (${dryRunResult.routeUpdates.length})`],
                  ['DUPLICATES', `Duplicates (${exactMerges.length + dryRunResult.potentialFuzzyDuplicates.length})`],
                  ['COORDINATES', `Coordinates (${dryRunResult.newMasterStops.length})`],
                ] as const
              ).map(([tabKey, label]) => (
                <button
                  key={tabKey}
                  type="button"
                  onClick={() => {
                    setActiveTab(tabKey);
                    setShowDetails(true);
                  }}
                  className={`px-2.5 py-1 rounded-lg text-xs font-semibold transition-colors ${
                    activeTab === tabKey
                      ? 'bg-white text-slate-900 shadow-sm border border-slate-200'
                      : 'text-slate-600 hover:text-slate-900'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>
            <button
              type="button"
              onClick={() => setShowDetails((s) => !s)}
              className="inline-flex items-center gap-1 text-xs font-semibold text-slate-600 hover:text-slate-900"
            >
              <span>{showDetails ? 'Collapse' : 'Expand'}</span>
              {showDetails ? <ChevronUp className="w-3.5 h-3.5" /> : <ChevronDown className="w-3.5 h-3.5" />}
            </button>
          </div>

          {showDetails && (
            <div className="max-h-80 overflow-auto p-3 text-xs">
              {activeTab === 'MASTERS' && (
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500">
                      <th className="py-1.5 pr-3">Master ID</th>
                      <th className="py-1.5 pr-3">Stop Name</th>
                      <th className="py-1.5 pr-3">Latitude</th>
                      <th className="py-1.5 pr-3">Longitude</th>
                      <th className="py-1.5 pr-3">Review Required</th>
                      <th className="py-1.5">Source Stops</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dryRunResult.newMasterStops.map((m) => (
                      <tr key={m.stopId} className="border-b border-slate-100">
                        <td className="py-1.5 pr-3 font-mono text-[11px]">{m.stopId}</td>
                        <td className="py-1.5 pr-3 font-medium text-slate-900">{m.name}</td>
                        <td className="py-1.5 pr-3 font-mono">
                          {m.latitude === null ? <span className="text-amber-700">null</span> : m.latitude}
                        </td>
                        <td className="py-1.5 pr-3 font-mono">
                          {m.longitude === null ? <span className="text-amber-700">null</span> : m.longitude}
                        </td>
                        <td className="py-1.5 pr-3">
                          {m.needsReview ? (
                            <span className="px-1.5 py-0.5 rounded bg-amber-50 text-amber-800 border border-amber-200">
                              Yes ({m.reviewReason || 'REVIEW'})
                            </span>
                          ) : (
                            <span className="text-emerald-700 font-semibold">No</span>
                          )}
                        </td>
                        <td className="py-1.5 text-slate-600">{(m.legacyStopIds || []).join(', ') || '—'}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}

              {activeTab === 'ROUTES' && (
                <table className="w-full text-left border-collapse">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500">
                      <th className="py-1.5 pr-3">Route ID</th>
                      <th className="py-1.5 pr-3">Route Name</th>
                      <th className="py-1.5 pr-3">Existing Stops</th>
                      <th className="py-1.5 pr-3">Stops to Link</th>
                      <th className="py-1.5">Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {dryRunResult.routeUpdates.map((ru) => (
                      <tr key={ru.routeId} className="border-b border-slate-100">
                        <td className="py-1.5 pr-3 font-mono">{ru.routeId}</td>
                        <td className="py-1.5 pr-3 font-medium text-slate-900">
                          {routeNameMap.get(ru.routeId) || ru.routeId}
                        </td>
                        <td className="py-1.5 pr-3">{ru.stops.length}</td>
                        <td className="py-1.5 pr-3">
                          {ru.stops.filter((s) => Boolean(s.masterStopId)).length}
                        </td>
                        <td className="py-1.5 text-blue-700 font-semibold">Pending Link</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              )}

              {activeTab === 'DUPLICATES' && (
                <div className="space-y-4">
                  <div>
                    <h4 className="font-bold text-slate-900 mb-1">
                      Exact Duplicate Merges ({exactMerges.length} masters)
                    </h4>
                    {exactMerges.length === 0 ? (
                      <p className="text-slate-500">No exact duplicate merges.</p>
                    ) : (
                      <ul className="space-y-1">
                        {exactMerges.map((m) => (
                          <li key={m.stopId} className="p-2 rounded-lg bg-slate-50 border border-slate-200">
                            <span className="font-mono font-semibold">{m.stopId}</span> ({m.name}) ←{' '}
                            {(m.legacyStopIds || []).join(', ')}
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                  <div>
                    <h4 className="font-bold text-amber-900 mb-1">
                      Fuzzy Duplicate Suggestions ({dryRunResult.potentialFuzzyDuplicates.length} — Never Auto-Merged)
                    </h4>
                    {dryRunResult.potentialFuzzyDuplicates.length === 0 ? (
                      <p className="text-slate-500">No fuzzy duplicate suggestions.</p>
                    ) : (
                      <ul className="space-y-1">
                        {dryRunResult.potentialFuzzyDuplicates.map((f, idx) => (
                          <li key={idx} className="p-2 rounded-lg bg-amber-50/70 border border-amber-200">
                            <strong>{f.nameA}</strong> (<code className="font-mono">{f.stopA}</code>) ↔{' '}
                            <strong>{f.nameB}</strong> (<code className="font-mono">{f.stopB}</code>) — Similarity:{' '}
                            <strong>{f.similarity}</strong>
                          </li>
                        ))}
                      </ul>
                    )}
                  </div>
                  {dryRunResult.ambiguousDuplicates.length > 0 && (
                    <div>
                      <h4 className="font-bold text-red-900 mb-1">
                        Ambiguous Matches ({dryRunResult.ambiguousDuplicates.length})
                      </h4>
                      <ul className="space-y-1">
                        {dryRunResult.ambiguousDuplicates.map((a, idx) => (
                          <li key={idx} className="p-2 rounded-lg bg-red-50 border border-red-200">
                            {a.routeId} / {a.name}: {a.reason}
                          </li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

              {activeTab === 'COORDINATES' && (
                <div className="space-y-2">
                  <div>
                    <strong>Valid Coordinates ({coordBuckets.valid.length}):</strong>{' '}
                    {coordBuckets.valid.map((m) => `${m.name} (${m.latitude}, ${m.longitude})`).join('; ') || 'None'}
                  </div>
                  <div>
                    <strong>Missing Coordinates (null, needsReview=true) ({coordBuckets.missing.length}):</strong>{' '}
                    {coordBuckets.missing.slice(0, 20).map((m) => m.name).join(', ')}
                    {coordBuckets.missing.length > 20 ? ` ... (+${coordBuckets.missing.length - 20} more)` : ''}
                  </div>
                  <div>
                    <strong>Invalid / (0,0) Coordinates ({coordBuckets.invalid.length}):</strong>{' '}
                    {coordBuckets.invalid.length === 0 ? 'None' : coordBuckets.invalid.map((m) => m.stopId).join(', ')}
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      )}

      {/* Confirmation Modal */}
      {confirmOpen && dryRunResult && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-5 shadow-xl border border-slate-200 space-y-4">
            <div className="flex items-start justify-between gap-2">
              <div className="flex items-center gap-2 text-amber-700">
                <AlertTriangle className="w-5 h-5 shrink-0" />
                <h3 className="text-sm font-bold">Confirm Production Migration</h3>
              </div>
              <button
                type="button"
                onClick={() => setConfirmOpen(false)}
                className="text-slate-400 hover:text-slate-600"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <p className="text-xs font-semibold text-slate-900">
              You are about to modify production Firestore data.
            </p>

            <ul className="text-xs text-slate-700 space-y-1 bg-slate-50 p-3 rounded-xl border border-slate-200">
              <li>Canonical Stop Master docs to create: <strong>{dryRunResult.summary.newMasterStopsCount}</strong></li>
              <li>Route documents to update: <strong>{dryRunResult.summary.routesToUpdateCount}</strong></li>
              <li>Embedded stops processed: <strong>{dryRunResult.summary.totalEmbeddedStops}</strong></li>
              <li>Exact duplicate merges: <strong>{dryRunResult.summary.mergedDuplicateCount}</strong></li>
              <li>Fuzzy suggestions kept separate: <strong>{dryRunResult.summary.potentialFuzzyDuplicatesCount}</strong></li>
              <li>Stops requiring coordinate review: <strong>{safetyReport?.needsReviewCount ?? 0}</strong></li>
            </ul>

            <div className="flex items-center justify-end gap-2">
              <button
                type="button"
                onClick={() => setConfirmOpen(false)}
                className="px-3.5 py-2 rounded-xl text-xs font-semibold border border-slate-200 text-slate-700 hover:bg-slate-50"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleExecuteMigration}
                disabled={!canExecute}
                className="px-4 py-2 rounded-xl text-xs font-semibold bg-red-600 hover:bg-red-700 text-white disabled:opacity-50"
              >
                Confirm & Execute Migration
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
