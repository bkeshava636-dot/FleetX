import React, { useState } from 'react';
import {
  GitCompare,
  RotateCcw,
  ShieldCheck,
  Wrench,
  AlertTriangle,
} from 'lucide-react';
import { AllocationPublication } from '../../../types/admin';
import { formatCallableError } from '../../../lib/callableError';
import {
  comparePublicationSnapshots,
  createRollbackDraft,
  runOperationalReconciliation,
  repairOperationalMismatch,
  SnapshotComparisonResult,
  ReconciliationReport,
} from '../../../services/annualAllocationService';

interface AnnualHistoryReconcilePanelProps {
  publications: AllocationPublication[];
  onRollbackDraftCreated: (allocationId: string) => void;
  onToast: (type: 'success' | 'error', message: string) => void;
}

export const AnnualHistoryReconcilePanel: React.FC<AnnualHistoryReconcilePanelProps> = ({
  publications,
  onRollbackDraftCreated,
  onToast,
}) => {
  const publishedList = publications.filter((p) => p.publicationStatus === 'PUBLISHED');

  const [snapA, setSnapA] = useState(
    publishedList[1] ? `SNAP-${publishedList[1].publicationId}` : publishedList[0] ? `SNAP-${publishedList[0].publicationId}` : ''
  );
  const [snapB, setSnapB] = useState(
    publishedList[0] ? `SNAP-${publishedList[0].publicationId}` : ''
  );
  const [comparison, setComparison] = useState<SnapshotComparisonResult | null>(null);

  const [rollbackSnapId, setRollbackSnapId] = useState(
    publishedList[0] ? `SNAP-${publishedList[0].publicationId}` : ''
  );
  const [rollbackReason, setRollbackReason] = useState('');

  const [reconReport, setReconReport] = useState<ReconciliationReport | null>(null);
  const [repairReason, setRepairReason] = useState('Restore operational state to match latest published snapshot');
  const [isBusy, setIsBusy] = useState(false);

  const handleCompare = async () => {
    if (!snapA || !snapB) return;
    setIsBusy(true);
    try {
      const res = await comparePublicationSnapshots(snapA, snapB);
      setComparison(res.comparison);
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Comparison failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  const handleRollback = async () => {
    if (!rollbackSnapId || rollbackReason.trim().length < 5) {
      onToast('error', 'Select a historical snapshot and enter a reason (min 5 chars).');
      return;
    }
    setIsBusy(true);
    try {
      const res = await createRollbackDraft(rollbackSnapId, rollbackReason.trim());
      onToast(
        'success',
        `Created forward rollback draft ${res.allocation.allocationId} (v${res.allocation.version}). Validate & approve via M8.`
      );
      setRollbackReason('');
      onRollbackDraftCreated(res.allocation.allocationId);
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Rollback draft creation failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  const handleRunReconciliation = async () => {
    setIsBusy(true);
    try {
      const res = await runOperationalReconciliation();
      setReconReport(res.report);
      onToast(
        res.report.consistencyStatus === 'CONSISTENT' ? 'success' : 'error',
        `Reconciliation: ${res.report.consistencyStatus} (${res.report.errorCount} errors)`
      );
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Reconciliation failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  const handleRepair = async () => {
    if (!reconReport?.publicationId) return;
    setIsBusy(true);
    try {
      const res = await repairOperationalMismatch(reconReport.publicationId, repairReason);
      onToast('success', `Repaired operational state (fencingToken=${res.fencingToken}).`);
      await handleRunReconciliation();
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Repair failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  return (
    <div className="space-y-5">
      {/* Version Comparison & Forward Rollback */}
      <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
        <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
          <GitCompare className="w-3.5 h-3.5 text-fleet-cyan" />
          <span>Version Comparison & Forward-Versioned Rollback (M10)</span>
        </h4>

        {publishedList.length === 0 ? (
          <p className="text-xs text-fleet-muted">
            No published snapshots yet. Once an allocation is published in M8, you can compare versions or create a forward rollback draft here.
          </p>
        ) : (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            <div className="p-3 rounded-xl bg-fleet-navy/60 border border-white/10 space-y-2.5 text-xs">
              <p className="font-bold text-fleet-offwhite">Compare Two Published Snapshots</p>
              <div className="grid grid-cols-2 gap-2">
                <select
                  value={snapA}
                  onChange={(e) => setSnapA(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs"
                >
                  {publishedList.map((p) => (
                    <option key={p.publicationId} value={`SNAP-${p.publicationId}`}>
                      {p.academicYear} v{p.allocationVersion} ({p.publicationId})
                    </option>
                  ))}
                </select>
                <select
                  value={snapB}
                  onChange={(e) => setSnapB(e.target.value)}
                  className="px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs"
                >
                  {publishedList.map((p) => (
                    <option key={p.publicationId} value={`SNAP-${p.publicationId}`}>
                      {p.academicYear} v{p.allocationVersion} ({p.publicationId})
                    </option>
                  ))}
                </select>
              </div>
              <button
                type="button"
                disabled={isBusy}
                onClick={handleCompare}
                className="px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/15 text-xs font-semibold"
              >
                Compare Snapshots
              </button>

              {comparison && (
                <div className="pt-2 border-t border-white/10 space-y-1 text-[11px]">
                  <p className="font-mono text-fleet-cyan">
                    +{comparison.summary.addedRoutes} added · -{comparison.summary.removedRoutes} removed · ~{comparison.summary.modifiedRoutes} modified · {comparison.summary.unchangedRoutes} unchanged
                  </p>
                  {comparison.routeDiffs.map((rd) => (
                    <div key={rd.routeId} className="text-fleet-muted">
                      [{rd.changeType}] {rd.routeName}: {rd.details.join(' | ') || `${rd.stopDiffs.length} stop diffs`}
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="p-3 rounded-xl bg-fleet-navy/60 border border-white/10 space-y-2.5 text-xs">
              <p className="font-bold text-fleet-offwhite">Create Forward Rollback Draft</p>
              <select
                value={rollbackSnapId}
                onChange={(e) => setRollbackSnapId(e.target.value)}
                className="w-full px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs"
              >
                {publishedList.map((p) => (
                  <option key={p.publicationId} value={`SNAP-${p.publicationId}`}>
                    Restore {p.academicYear} v{p.allocationVersion} ({p.publicationId})
                  </option>
                ))}
              </select>
              <input
                type="text"
                value={rollbackReason}
                onChange={(e) => setRollbackReason(e.target.value)}
                placeholder="Reason for rollback (min 5 chars)..."
                className="w-full px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs"
              />
              <button
                type="button"
                disabled={isBusy}
                onClick={handleRollback}
                className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-amber-500/20 border border-amber-500/40 text-xs font-bold text-amber-200 hover:bg-amber-500/30"
              >
                <RotateCcw className="w-3.5 h-3.5" />
                <span>Create Rollback Draft (V+1)</span>
              </button>
            </div>
          </div>
        )}
      </div>

      {/* Firestore & RTDB Reconciliation Dashboard */}
      <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
              <ShieldCheck className="w-3.5 h-3.5 text-fleet-cyan" />
              <span>Firestore & RTDB Operational Reconciliation</span>
            </h4>
            <p className="text-[11px] text-fleet-muted/80 mt-0.5">
              Read-only comparison of live routes, buses, drivers, and RTDB /operational_state against the latest published snapshot.
            </p>
          </div>
          <button
            type="button"
            disabled={isBusy}
            onClick={handleRunReconciliation}
            className="px-3 py-1.5 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-50"
          >
            Run Reconciliation
          </button>
        </div>

        {reconReport && (
          <div className="p-3 rounded-xl bg-fleet-navy/70 border border-white/10 text-xs space-y-2.5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="font-bold text-fleet-offwhite">
                Status: <span className="text-fleet-cyan">{reconReport.consistencyStatus}</span>
              </span>
              <span className="font-mono text-[11px] text-fleet-muted">
                {reconReport.passedChecks}/{reconReport.totalChecks} checks passed · {reconReport.errorCount} errors
              </span>
            </div>

            {reconReport.findings.map((f, idx) => (
              <div key={idx} className="p-2.5 rounded-lg bg-rose-500/10 border border-rose-500/25 text-[11px] space-y-1">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="font-bold text-rose-200">
                    <AlertTriangle className="w-3 h-3 inline mr-1" />
                    [{f.status}] {f.entityType} ({f.entityId})
                  </p>
                  <span
                    className={`px-2 py-0.5 rounded-full font-mono text-[10px] border ${
                      f.manualMasterFixRequired
                        ? 'bg-amber-500/20 text-amber-200 border-amber-500/40'
                        : 'bg-cyan-500/20 text-cyan-200 border-cyan-500/40'
                    }`}
                  >
                    {f.manualMasterFixRequired ? 'Master Data Problem (Manual Fix)' : 'Operational (Safe Repair)'}
                  </span>
                </div>
                {(f.routeId || f.masterStopId || f.stopName) && (
                  <p className="font-mono text-[10px] text-fleet-muted">
                    {f.routeName || f.routeId ? `Route: ${f.routeName || f.routeId}` : ''}
                    {f.stopName ? ` · Stop: ${f.stopName}` : ''}
                    {f.masterStopId ? ` · Master: ${f.masterStopId}` : ''}
                  </p>
                )}
                <p className="text-rose-100/80">{f.explanation}</p>
                <p className="font-mono text-fleet-muted">
                  Expected: {f.expectedValue || '—'} | Actual: {f.actualValue || '—'}
                </p>
                <p className="text-fleet-cyan/90">Action: {f.suggestedResolution}</p>
              </div>
            ))}

            {reconReport.consistencyStatus === 'INCONSISTENT' && reconReport.publicationId && (
              <div className="flex items-center gap-2 pt-1">
                <input
                  type="text"
                  value={repairReason}
                  onChange={(e) => setRepairReason(e.target.value)}
                  className="flex-1 px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs"
                />
                <button
                  type="button"
                  disabled={isBusy}
                  onClick={handleRepair}
                  className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-emerald-500/20 border border-emerald-500/40 text-xs font-bold text-emerald-200"
                >
                  <Wrench className="w-3.5 h-3.5" />
                  <span>Apply Controlled Repair</span>
                </button>
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
};
