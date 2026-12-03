import React, { useState } from 'react';
import {
  ShieldCheck,
  AlertTriangle,
  CheckCircle2,
  Rocket,
  Lock,
  RefreshCw,
} from 'lucide-react';
import {
  AnnualAllocation,
  AllocationPublication,
} from '../../../types/admin';
import { formatCallableError } from '../../../lib/callableError';
import { getApprovalButtonState } from '../../../lib/allocationUiHelpers';
import {
  checkAllocationReadiness,
  approveAnnualAllocation,
  publishAnnualAllocation,
  PublicationReadinessResult,
} from '../../../services/annualAllocationService';

interface AnnualPublicationPanelProps {
  allocation: AnnualAllocation;
  publications: AllocationPublication[];
  onToast: (type: 'success' | 'error', message: string) => void;
}

export const AnnualPublicationPanel: React.FC<AnnualPublicationPanelProps> = ({
  allocation,
  publications,
  onToast,
}) => {
  const [readiness, setReadiness] = useState<PublicationReadinessResult | null>(null);
  const [ackWarnings, setAckWarnings] = useState(false);
  const [confirmApprove, setConfirmApprove] = useState(false);
  const [isBusy, setIsBusy] = useState(false);
  const [publishError, setPublishError] = useState<string | null>(null);
  const [activePubId, setActivePubId] = useState<string | null>(null);

  const latestPub = publications.find(
    (p) => p.allocationId === allocation.allocationId
  ) || null;

  const handleCheckReadiness = async () => {
    setIsBusy(true);
    setPublishError(null);
    try {
      const res = await checkAllocationReadiness(allocation.allocationId);
      setReadiness(res);
      onToast(
        res.status === 'NOT_READY' || res.status === 'BLOCKED' ? 'error' : 'success',
        `Readiness: ${res.status}`
      );
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Readiness check failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  const handleApprove = async () => {
    setIsBusy(true);
    setPublishError(null);
    try {
      await approveAnnualAllocation({
        allocationId: allocation.allocationId,
        expectedVersion: allocation.version,
        confirmed: confirmApprove,
        warningsAcknowledged: ackWarnings,
      });
      onToast('success', `Explicitly approved ${allocation.allocationId}. Ready for publication.`);
    } catch (err: unknown) {
      onToast('error', formatCallableError(err, 'Approval failed.'));
    } finally {
      setIsBusy(false);
    }
  };

  const handlePublish = async (retryPubId?: string) => {
    const pubId = retryPubId || activePubId || `PUB-${allocation.allocationId}-${Date.now()}`;
    setActivePubId(pubId);
    setIsBusy(true);
    setPublishError(null);
    try {
      const res = await publishAnnualAllocation({
        allocationId: allocation.allocationId,
        publicationId: pubId,
      });
      onToast(
        'success',
        `Published ${res.publication.academicYear} (${res.publication.publicationId})!`
      );
    } catch (err: unknown) {
      const msg = formatCallableError(err, 'Publication failed.');
      setPublishError(msg);
      onToast('error', msg);
    } finally {
      setIsBusy(false);
    }
  };

  return (
    <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
            <Rocket className="w-3.5 h-3.5 text-fleet-cyan" />
            <span>Approval & Publication Workflow</span>
          </h4>
          <p className="text-[11px] text-fleet-muted/80 mt-0.5">
            Requires readiness check, explicit admin approval, and transactional lock + fencing token before updating live Firestore & RTDB.
          </p>
        </div>

        <button
          type="button"
          disabled={isBusy}
          onClick={handleCheckReadiness}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/15 text-xs font-semibold text-fleet-offwhite disabled:opacity-50"
        >
          <ShieldCheck className="w-3.5 h-3.5 text-fleet-cyan" />
          <span>1. Check Readiness</span>
        </button>
      </div>

      {/* Step 1 & 2: Readiness & Final Summary */}
      {readiness && (
        <div className="p-3 rounded-xl bg-fleet-navy/70 border border-white/10 text-xs space-y-2">
          <div className="flex items-center justify-between">
            <span className="font-bold text-fleet-offwhite">
              Readiness: <span className="text-fleet-cyan">{readiness.status}</span>
            </span>
            <span className="font-mono text-[11px] text-fleet-muted">
              {readiness.summary.routeCount} routes · {readiness.summary.driverCount} drivers · {readiness.summary.busCount} buses · {readiness.summary.stopCount} stops
            </span>
          </div>
          {readiness.blockers.length > 0 && (
            <div className="text-rose-300 space-y-0.5">
              {readiness.blockers.map((b, i) => (
                <p key={i}>• Blocker: {b}</p>
              ))}
            </div>
          )}
          {readiness.warnings.length > 0 && (
            <div className="text-amber-300 space-y-0.5">
              {readiness.warnings.map((w, i) => (
                <p key={i}>• Warning: {w}</p>
              ))}
            </div>
          )}
        </div>
      )}

      {/* Step 3: Explicit Admin Approval */}
      {allocation.status !== 'APPROVED' && allocation.status !== 'PUBLISHED' && (() => {
        const approvalState = getApprovalButtonState({
          readiness,
          confirmApprove,
          ackWarnings,
          isBusy,
          validationStale: Boolean(allocation.validationReport?.isStale),
        });
        return (
          <div className="p-3 rounded-xl bg-fleet-navy/60 border border-white/10 text-xs space-y-2.5">
            <p className="font-bold text-fleet-offwhite">2. Explicit Administrator Approval</p>
            <div className="space-y-1.5 text-[11px] text-fleet-muted">
              <label className="flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={ackWarnings}
                  onChange={(e) => setAckWarnings(e.target.checked)}
                />
                <span>I acknowledge any outstanding validation warnings.</span>
              </label>
              <label className="flex items-center gap-2">
                <input
                  type="checkbox"
                  checked={confirmApprove}
                  onChange={(e) => setConfirmApprove(e.target.checked)}
                />
                <span>
                  I explicitly approve <strong>{allocation.academicYear} (v{allocation.version})</strong> for live FleetX publication.
                </span>
              </label>
            </div>
            {approvalState.blockReason && (
              <p className="text-[11px] text-amber-300 flex items-center gap-1.5">
                <AlertTriangle className="w-3.5 h-3.5 shrink-0" />
                <span>{approvalState.blockReason}</span>
              </p>
            )}
            <button
              type="button"
              disabled={approvalState.disabled}
              onClick={handleApprove}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-cyan-500/20 border border-cyan-500/40 text-xs font-bold text-cyan-200 hover:bg-cyan-500/30 disabled:opacity-40 disabled:cursor-not-allowed"
            >
              <CheckCircle2 className="w-3.5 h-3.5" />
              <span>Approve Allocation</span>
            </button>
          </div>
        );
      })()}

      {/* Step 4: Publication Execution & Failure/Recovery */}
      {allocation.status === 'APPROVED' && (
        <div className="p-3 rounded-xl bg-emerald-500/10 border border-emerald-500/30 text-xs space-y-2.5">
          <div className="flex items-center justify-between">
            <span className="font-bold text-emerald-200 flex items-center gap-1.5">
              <Lock className="w-3.5 h-3.5" />
              <span>Approved by {allocation.approvalRecord?.approvedByName || 'Admin'} — Ready to Publish</span>
            </span>
            <button
              type="button"
              disabled={isBusy}
              onClick={() => handlePublish()}
              className="inline-flex items-center gap-1.5 px-4 py-1.5 rounded-xl bg-emerald-500 text-slate-950 text-xs font-bold hover:opacity-90 disabled:opacity-50"
            >
              <Rocket className="w-3.5 h-3.5" />
              <span>{isBusy ? 'Publishing...' : 'Publish to Live FleetX'}</span>
            </button>
          </div>
          {publishError && (
            <div className="p-2 rounded-lg bg-rose-500/20 border border-rose-500/40 text-rose-200 flex items-center justify-between gap-2">
              <span>
                <AlertTriangle className="w-3.5 h-3.5 inline mr-1" />
                {publishError}
              </span>
              {activePubId && (
                <button
                  type="button"
                  disabled={isBusy}
                  onClick={() => handlePublish(activePubId)}
                  className="px-2.5 py-1 rounded bg-rose-500/30 hover:bg-rose-500/40 text-[11px] font-bold"
                >
                  <RefreshCw className="w-3 h-3 inline mr-1" />
                  Retry Recovery
                </button>
              )}
            </div>
          )}
        </div>
      )}

      {/* Step 5: Completion / Latest Publication State */}
      {latestPub && (
        <div className="p-3 rounded-xl bg-fleet-navy/70 border border-white/10 text-xs space-y-1">
          <div className="flex items-center justify-between">
            <span className="font-bold text-fleet-offwhite">
              Publication: {latestPub.publicationId}
            </span>
            <span className="font-mono text-[11px] text-emerald-300">
              {latestPub.publicationStatus}
            </span>
          </div>
          <p className="text-[11px] text-fleet-muted">
            Approved by {latestPub.approvedByName || latestPub.approvedBy} ·{' '}
            {latestPub.publishedAt
              ? `Published ${new Date(latestPub.publishedAt).toLocaleString()}`
              : 'Not yet finalized'}
          </p>
        </div>
      )}
    </div>
  );
};
