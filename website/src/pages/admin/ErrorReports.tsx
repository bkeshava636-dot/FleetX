import React, { useEffect, useMemo, useState } from 'react';
import {
  collection,
  deleteDoc,
  doc,
  limit,
  onSnapshot,
  orderBy,
  query,
  updateDoc,
} from 'firebase/firestore';
import {
  Bug,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Copy,
  Search,
  Trash2,
} from 'lucide-react';
import { db } from '../../lib/firebase';
import { LoadingSpinner } from '../../components/common/LoadingSpinner';
import { EmptyState } from '../../components/common/EmptyState';

interface AppErrorReport {
  errorId: string;
  source: string;
  userRole: string;
  busId: string;
  routeId: string;
  screen: string;
  summary: string;
  stackTrace: string;
  appVersion: string;
  deviceModel: string;
  androidVersion: string;
  isAutoReported: boolean;
  userNote: string;
  timestamp: number;
  status: 'NEW' | 'RESOLVED' | string;
}

function formatClipboardText(r: AppErrorReport): string {
  const lines = [
    '=== FleetX Error Report ===',
    `ID: ${r.errorId}`,
    `Time: ${new Date(r.timestamp).toISOString()}`,
    `Source: ${r.source} | Role: ${r.userRole} | Status: ${r.status}`,
    r.screen ? `Screen: ${r.screen}` : null,
    r.busId ? `Bus: ${r.busId}${r.routeId ? ` | Route: ${r.routeId}` : ''}` : null,
    `App: ${r.appVersion} | Device: ${r.deviceModel} (Android ${r.androidVersion})`,
    `Summary: ${r.summary}`,
    r.userNote ? `User Note: ${r.userNote}` : null,
    r.stackTrace ? `--- Stack Trace ---\n${r.stackTrace}` : null,
  ];
  return lines.filter(Boolean).join('\n');
}

export const ErrorReports: React.FC = () => {
  const [reports, setReports] = useState<AppErrorReport[]>([]);
  const [loading, setLoading] = useState(true);
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'NEW' | 'RESOLVED'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [copiedId, setCopiedId] = useState<string | null>(null);

  useEffect(() => {
    const q = query(
      collection(db, 'app_error_reports'),
      orderBy('timestamp', 'desc'),
      limit(100)
    );
    const unsub = onSnapshot(
      q,
      (snapshot) => {
        const items: AppErrorReport[] = snapshot.docs.map((d) => {
          const data = d.data();
          return {
            errorId: (data.errorId as string) || d.id,
            source: (data.source as string) || 'UI_ERROR',
            userRole: (data.userRole as string) || 'UNKNOWN',
            busId: (data.busId as string) || '',
            routeId: (data.routeId as string) || '',
            screen: (data.screen as string) || '',
            summary: (data.summary as string) || '',
            stackTrace: (data.stackTrace as string) || '',
            appVersion: (data.appVersion as string) || '',
            deviceModel: (data.deviceModel as string) || '',
            androidVersion: (data.androidVersion as string) || '',
            isAutoReported: Boolean(data.isAutoReported ?? true),
            userNote: (data.userNote as string) || '',
            timestamp: Number(data.timestamp || 0),
            status: (data.status as string) || 'NEW',
          };
        });
        setReports(items);
        setLoading(false);
      },
      () => {
        setLoading(false);
      }
    );
    return () => unsub();
  }, []);

  const filtered = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return reports.filter((r) => {
      const matchStatus = statusFilter === 'ALL' || r.status === statusFilter;
      const matchSearch =
        !q ||
        r.summary.toLowerCase().includes(q) ||
        r.screen.toLowerCase().includes(q) ||
        r.busId.toLowerCase().includes(q) ||
        r.userRole.toLowerCase().includes(q) ||
        r.appVersion.toLowerCase().includes(q) ||
        r.deviceModel.toLowerCase().includes(q);
      return matchStatus && matchSearch;
    });
  }, [reports, statusFilter, searchQuery]);

  const handleCopy = async (report: AppErrorReport) => {
    try {
      await navigator.clipboard.writeText(formatClipboardText(report));
      setCopiedId(report.errorId);
      setTimeout(() => setCopiedId((prev) => (prev === report.errorId ? null : prev)), 2000);
    } catch {
      // Fallback ignored
    }
  };

  const handleResolve = async (errorId: string) => {
    await updateDoc(doc(db, 'app_error_reports', errorId), { status: 'RESOLVED' });
  };

  const handleDelete = async (errorId: string) => {
    await deleteDoc(doc(db, 'app_error_reports', errorId));
  };

  if (loading) {
    return <LoadingSpinner />;
  }

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900 dark:text-slate-100 flex items-center gap-2">
            <Bug className="w-6 h-6 text-blue-600" />
            App Error Reports
          </h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
            Automatic crash &amp; error diagnostics from Student and Driver apps (hidden from public users).
          </p>
        </div>

        <div className="flex items-center gap-2">
          {(['ALL', 'NEW', 'RESOLVED'] as const).map((tab) => {
            const count =
              tab === 'ALL'
                ? reports.length
                : reports.filter((r) => r.status === tab).length;
            const active = statusFilter === tab;
            return (
              <button
                key={tab}
                onClick={() => setStatusFilter(tab)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold border transition-colors ${
                  active
                    ? 'bg-blue-600 text-white border-blue-600'
                    : 'bg-white dark:bg-slate-900 text-slate-600 dark:text-slate-300 border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800'
                }`}
              >
                {tab} ({count})
              </button>
            );
          })}
        </div>
      </div>

      <div className="relative">
        <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
          placeholder="Search by error summary, screen, bus, role, or version..."
          className="w-full pl-9 pr-4 py-2 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-blue-500"
        />
      </div>

      {filtered.length === 0 ? (
        <EmptyState
          icon={Bug}
          title="No error reports found"
          description="Automatic and user-reported errors from the Android app will appear here."
        />
      ) : (
        <div className="space-y-3">
          {filtered.map((report) => {
            const isExpanded = expandedId === report.errorId;
            const isNew = report.status === 'NEW';
            const isCopied = copiedId === report.errorId;
            return (
              <div
                key={report.errorId}
                className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-slate-900 p-4 space-y-3"
              >
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="space-y-1 min-w-0 flex-1">
                    <div className="flex flex-wrap items-center gap-2">
                      <span
                        className={`px-2 py-0.5 rounded text-[11px] font-mono font-semibold ${
                          isNew
                            ? 'bg-red-100 text-red-700 dark:bg-red-950/60 dark:text-red-300'
                            : 'bg-emerald-100 text-emerald-700 dark:bg-emerald-950/60 dark:text-emerald-300'
                        }`}
                      >
                        {report.status}
                      </span>
                      <span className="px-2 py-0.5 rounded bg-slate-100 dark:bg-slate-800 text-slate-700 dark:text-slate-300 text-[11px] font-mono">
                        {report.source}
                      </span>
                      <span className="px-2 py-0.5 rounded bg-blue-50 dark:bg-blue-950/60 text-blue-700 dark:text-blue-300 text-[11px] font-mono">
                        {report.userRole}
                      </span>
                      <span className="text-xs text-slate-500 dark:text-slate-400 font-mono">
                        {new Date(report.timestamp).toLocaleString()}
                      </span>
                    </div>

                    <p className="text-sm font-semibold text-slate-900 dark:text-slate-100 break-words">
                      {report.summary}
                    </p>

                    <p className="text-xs text-slate-500 dark:text-slate-400 font-mono">
                      {[
                        report.screen && `Screen: ${report.screen}`,
                        report.busId && `Bus: ${report.busId}`,
                        report.appVersion && `App: ${report.appVersion}`,
                        report.deviceModel && `${report.deviceModel} (Android ${report.androidVersion})`,
                      ]
                        .filter(Boolean)
                        .join(' · ')}
                    </p>

                    {report.userNote && (
                      <p className="text-xs text-slate-700 dark:text-slate-300 bg-slate-50 dark:bg-slate-800/60 px-2.5 py-1.5 rounded">
                        User note: {report.userNote}
                      </p>
                    )}
                  </div>

                  <div className="flex items-center gap-2 shrink-0">
                    <button
                      onClick={() => handleCopy(report)}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium border border-slate-200 dark:border-slate-700 hover:bg-slate-50 dark:hover:bg-slate-800 text-slate-700 dark:text-slate-200"
                    >
                      {isCopied ? (
                        <>
                          <Check className="w-3.5 h-3.5 text-emerald-600" />
                          Copied
                        </>
                      ) : (
                        <>
                          <Copy className="w-3.5 h-3.5" />
                          Copy Error
                        </>
                      )}
                    </button>

                    {isNew && (
                      <button
                        onClick={() => handleResolve(report.errorId)}
                        className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium bg-blue-600 hover:bg-blue-700 text-white"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5" />
                        Resolve
                      </button>
                    )}

                    <button
                      onClick={() => handleDelete(report.errorId)}
                      title="Delete report"
                      className="p-1.5 rounded-lg text-slate-400 hover:text-red-600 hover:bg-red-50 dark:hover:bg-red-950/40"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>

                {report.stackTrace && (
                  <div>
                    <button
                      onClick={() => setExpandedId(isExpanded ? null : report.errorId)}
                      className="inline-flex items-center gap-1 text-xs font-medium text-blue-600 dark:text-blue-400 hover:underline"
                    >
                      {isExpanded ? (
                        <>
                          <ChevronUp className="w-3.5 h-3.5" /> Hide stack trace
                        </>
                      ) : (
                        <>
                          <ChevronDown className="w-3.5 h-3.5" /> View stack trace
                        </>
                      )}
                    </button>

                    {isExpanded && (
                      <pre className="mt-2 p-3 rounded-lg bg-slate-950 text-slate-100 text-[11px] font-mono overflow-x-auto max-h-72">
                        {report.stackTrace}
                      </pre>
                    )}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
};

export default ErrorReports;
