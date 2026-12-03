import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  GoogleMap,
  MarkerF,
  PolylineF,
  useJsApiLoader,
} from '@react-google-maps/api';
import {
  Map as MapIcon,
  ArrowUp,
  ArrowDown,
  Trash2,
  Plus,
  Save,
  AlertTriangle,
  CheckCircle2,
  MapPin,
  RotateCcw,
} from 'lucide-react';
import {
  AnnualAllocation,
  MasterStop,
} from '../../../types/admin';
import { GoogleMapPicker } from '../../maps/GoogleMapPicker';
import { resolveMapReviewStopLink } from '../../../lib/allocationUiHelpers';

interface DraftOverride {
  latitude: number;
  longitude: number;
  masterLatitude?: number;
  masterLongitude?: number;
  reason: string;
  flagMasterCorrection?: boolean;
}

interface EditableMapStop {
  rawStopName: string;
  order: number;
  originalOrder: number;
  morningTime?: string | null;
  eveningTime?: string | null;
  status: string;
  action: 'LINK_MASTER' | 'NEW_STOP_CANDIDATE';
  selectedMasterStopId: string | null;
  confidence: number;
  reason: string;
  draftCoordinateOverride?: DraftOverride | null;
}

interface AnnualRouteMapReviewProps {
  allocation: AnnualAllocation;
  masterStops: MasterStop[];
  isEditable: boolean;
  isBusy: boolean;
  onSaveRouteReview: (payload: {
    proposedRouteId: string;
    stops: EditableMapStop[];
    reason: string;
  }) => Promise<void>;
  onRunValidation: () => Promise<void>;
}

const DEFAULT_CENTER = { lat: 15.1683, lng: 76.8317 };
const LIBRARIES: ('places' | 'geometry')[] = ['geometry'];

function isValidCoordPair(lat: number, lng: number): boolean {
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return false;
  if (lat === 0 && lng === 0) return false;
  return lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
}

class MapErrorBoundary extends React.Component<
  { children: React.ReactNode },
  { hasError: boolean }
> {
  constructor(props: { children: React.ReactNode }) {
    super(props);
    this.state = { hasError: false };
  }

  static getDerivedStateFromError(): { hasError: boolean } {
    return { hasError: true };
  }

  render() {
    if (this.state.hasError) {
      return (
        <div className="h-full flex flex-col items-center justify-center p-4 text-center text-xs text-fleet-muted">
          <MapPin className="w-6 h-6 mb-2 text-fleet-cyan" />
          <p>Google Maps failed to initialize. Stop list and ordering controls remain available.</p>
        </div>
      );
    }
    return this.props.children;
  }
}

export const AnnualRouteMapReview: React.FC<AnnualRouteMapReviewProps> = ({
  allocation,
  masterStops,
  isEditable,
  isBusy,
  onSaveRouteReview,
  onRunValidation,
}) => {
  const apiKey = import.meta.env.VITE_GOOGLE_MAPS_API_KEY || '';
  const { isLoaded, loadError } = useJsApiLoader({
    id: 'fleetx-google-maps-script',
    googleMapsApiKey: apiKey,
    libraries: LIBRARIES,
  });
  const [mapsAuthFailed, setMapsAuthFailed] = useState(false);

  useEffect(() => {
    const win = window as unknown as { gm_authFailure?: () => void };
    const prev = win.gm_authFailure;
    win.gm_authFailure = () => {
      setMapsAuthFailed(true);
      if (typeof prev === 'function') prev();
    };
    return () => {
      win.gm_authFailure = prev;
    };
  }, []);

  const matchingResults = allocation.matchingResults || [];
  const masterById = useMemo(
    () => new Map(masterStops.map((s) => [s.stopId, s])),
    [masterStops]
  );

  const [selectedRouteId, setSelectedRouteId] = useState<string>(
    matchingResults[0]?.proposedRouteId || ''
  );
  const [draftStops, setDraftStops] = useState<EditableMapStop[]>([]);
  const [selectedIdx, setSelectedIdx] = useState<number>(0);
  const [hasUnsavedChanges, setHasUnsavedChanges] = useState(false);
  const [addStopId, setAddStopId] = useState<string>('');
  const [overridePickerOpen, setOverridePickerOpen] = useState(false);
  const [overrideLatLng, setOverrideLatLng] = useState<{ lat: number; lng: number } | null>(null);
  const [overrideReason, setOverrideReason] = useState('');
  const [flagMasterCorrection, setFlagMasterCorrection] = useState(false);
  const [map, setMap] = useState<google.maps.Map | null>(null);
  const [localError, setLocalError] = useState<string | null>(null);

  const activeRouteMatch = useMemo(
    () =>
      matchingResults.find((r) => r.proposedRouteId === selectedRouteId) ||
      matchingResults[0] ||
      null,
    [matchingResults, selectedRouteId]
  );

  // Sync draftStops when route or allocation changes
  useEffect(() => {
    if (!activeRouteMatch) {
      setDraftStops([]);
      return;
    }
    const next: EditableMapStop[] = (activeRouteMatch.stopMatches || []).map((sm, idx) => {
      const { selectedMasterStopId: masterId, action } = resolveMapReviewStopLink(sm);
      return {
        rawStopName: sm.rawStopName,
        order: sm.order || idx + 1,
        originalOrder: sm.originalOrder || sm.order || idx + 1,
        morningTime: sm.morningTime || null,
        eveningTime: sm.eveningTime || null,
        status: sm.adminDecision?.confirmed ? `CONFIRMED (${action})` : sm.status,
        action,
        selectedMasterStopId: masterId,
        confidence: sm.confidence || 0,
        reason: sm.reason || '',
        draftCoordinateOverride: sm.draftCoordinateOverride || null,
      };
    });
    setDraftStops(next);
    setSelectedIdx(0);
    setHasUnsavedChanges(false);
    setOverridePickerOpen(false);
    setLocalError(null);
  }, [activeRouteMatch?.proposedRouteId, allocation.updatedAt]);

  const handleRouteSwitch = (nextRouteId: string) => {
    if (nextRouteId === selectedRouteId) return;
    if (
      hasUnsavedChanges &&
      !window.confirm('You have unsaved map review changes on this route. Discard them and switch?')
    ) {
      return;
    }
    setSelectedRouteId(nextRouteId);
  };

  const resolvedStopsWithCoords = useMemo(() => {
    return draftStops.map((s, idx) => {
      const ms = s.selectedMasterStopId ? masterById.get(s.selectedMasterStopId) || null : null;
      const masterLat = ms ? Number(ms.latitude) || 0 : 0;
      const masterLng = ms ? Number(ms.longitude) || 0 : 0;
      const hasOverride = Boolean(
        s.draftCoordinateOverride &&
          isValidCoordPair(s.draftCoordinateOverride.latitude, s.draftCoordinateOverride.longitude)
      );
      const effLat = hasOverride ? s.draftCoordinateOverride!.latitude : masterLat;
      const effLng = hasOverride ? s.draftCoordinateOverride!.longitude : masterLng;
      const valid = isValidCoordPair(effLat, effLng);
      return {
        ...s,
        idx,
        masterStop: ms,
        masterLat,
        masterLng,
        effLat,
        effLng,
        hasOverride,
        hasValidCoords: valid,
      };
    });
  }, [draftStops, masterById]);

  const validMapStops = useMemo(
    () => resolvedStopsWithCoords.filter((s) => s.hasValidCoords),
    [resolvedStopsWithCoords]
  );

  const polylinePath = useMemo(
    () => validMapStops.map((s) => ({ lat: s.effLat, lng: s.effLng })),
    [validMapStops]
  );

  // Fit map bounds whenever valid stops change
  useEffect(() => {
    if (!map) return;
    if (validMapStops.length === 1) {
      map.setCenter({ lat: validMapStops[0].effLat, lng: validMapStops[0].effLng });
      map.setZoom(15);
    } else if (validMapStops.length > 1 && typeof google !== 'undefined') {
      const bounds = new google.maps.LatLngBounds();
      validMapStops.forEach((s) => bounds.extend({ lat: s.effLat, lng: s.effLng }));
      map.fitBounds(bounds, 50);
    }
  }, [map, validMapStops]);

  const onMapLoad = useCallback((m: google.maps.Map) => setMap(m), []);
  const onMapUnmount = useCallback(() => setMap(null), []);

  const selectedStop = resolvedStopsWithCoords[selectedIdx] || null;

  // Detect duplicate master stops or duplicate sequence orders
  const duplicateAlerts = useMemo(() => {
    const orderCounts = new Map<number, number>();
    const masterCounts = new Map<string, number>();
    for (const s of draftStops) {
      orderCounts.set(s.order, (orderCounts.get(s.order) || 0) + 1);
      if (s.selectedMasterStopId) {
        masterCounts.set(s.selectedMasterStopId, (masterCounts.get(s.selectedMasterStopId) || 0) + 1);
      }
    }
    return { orderCounts, masterCounts };
  }, [draftStops]);

  const routeFindings = useMemo(() => {
    const findings = allocation.validationReport?.findings || [];
    if (!activeRouteMatch) return [];
    return findings.filter(
      (f) => f.affectedRouteId === activeRouteMatch.proposedRouteId
    );
  }, [allocation.validationReport, activeRouteMatch]);

  const moveStop = (idx: number, delta: -1 | 1) => {
    const target = idx + delta;
    if (target < 0 || target >= draftStops.length) return;
    const copy = [...draftStops];
    const [item] = copy.splice(idx, 1);
    copy.splice(target, 0, item);
    const reindexed = copy.map((s, i) => ({ ...s, order: i + 1 }));
    setDraftStops(reindexed);
    setSelectedIdx(target);
    setHasUnsavedChanges(true);
  };

  const removeStop = (idx: number) => {
    const copy = draftStops.filter((_, i) => i !== idx).map((s, i) => ({ ...s, order: i + 1 }));
    setDraftStops(copy);
    setSelectedIdx(Math.max(0, Math.min(idx, copy.length - 1)));
    setHasUnsavedChanges(true);
  };

  const handleAddMasterStop = () => {
    if (!addStopId) return;
    const ms = masterById.get(addStopId);
    if (!ms) return;
    const nextStop: EditableMapStop = {
      rawStopName: ms.name,
      order: draftStops.length + 1,
      originalOrder: draftStops.length + 1,
      status: 'CONFIRMED (LINK_MASTER)',
      action: 'LINK_MASTER',
      selectedMasterStopId: ms.stopId,
      confidence: 1.0,
      reason: 'Added from Permanent Stop Master during M7 Map Review.',
    };
    setDraftStops((prev) => [...prev, nextStop]);
    setSelectedIdx(draftStops.length);
    setAddStopId('');
    setHasUnsavedChanges(true);
  };

  const handleRelinkMaster = (idx: number, masterStopId: string) => {
    setDraftStops((prev) =>
      prev.map((s, i) =>
        i === idx
          ? {
              ...s,
              action: masterStopId ? 'LINK_MASTER' : 'NEW_STOP_CANDIDATE',
              selectedMasterStopId: masterStopId || null,
              status: masterStopId ? 'CONFIRMED (LINK_MASTER)' : 'NEW_STOP_CANDIDATE',
            }
          : s
      )
    );
    setHasUnsavedChanges(true);
  };

  const handleApplyCoordinateOverride = () => {
    if (!selectedStop || !overrideLatLng || !isValidCoordPair(overrideLatLng.lat, overrideLatLng.lng)) {
      setLocalError('Select valid non-zero coordinates on the picker.');
      return;
    }
    if (overrideReason.trim().length < 5) {
      setLocalError('Coordinate override requires a reason of at least 5 characters.');
      return;
    }
    setLocalError(null);
    setDraftStops((prev) =>
      prev.map((s, i) =>
        i === selectedIdx
          ? {
              ...s,
              draftCoordinateOverride: {
                latitude: Number(overrideLatLng.lat.toFixed(6)),
                longitude: Number(overrideLatLng.lng.toFixed(6)),
                masterLatitude: selectedStop.masterLat,
                masterLongitude: selectedStop.masterLng,
                reason: overrideReason.trim(),
                flagMasterCorrection,
              },
            }
          : s
      )
    );
    setOverridePickerOpen(false);
    setHasUnsavedChanges(true);
  };

  const handleSave = async () => {
    if (!activeRouteMatch) return;
    setLocalError(null);
    await onSaveRouteReview({
      proposedRouteId: activeRouteMatch.proposedRouteId,
      stops: draftStops,
      reason: 'M7 Map Review stop sequence / master link / coordinate update',
    });
    setHasUnsavedChanges(false);
  };

  if (matchingResults.length === 0) {
    return (
      <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 text-xs text-fleet-muted">
        Run M4 extraction and M5 matching first to review proposed annual routes on the map.
      </div>
    );
  }

  return (
    <div className="bg-fleet-deep border border-white/10 rounded-2xl p-5 space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h4 className="text-xs font-bold uppercase tracking-wider text-fleet-muted flex items-center gap-1.5">
            <MapIcon className="w-3.5 h-3.5 text-fleet-cyan" />
            <span>Map-Based Route Review (Draft Only)</span>
          </h4>
          <p className="text-[11px] text-fleet-muted/80 mt-0.5">
            Inspect stop sequence and coordinates geographically. All edits stay inside this annual draft and never modify live routes or Permanent Stop Master.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          {allocation.validationReport?.isStale && (
            <button
              type="button"
              disabled={isBusy}
              onClick={onRunValidation}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-amber-500/20 border border-amber-500/40 text-xs font-bold text-amber-200 hover:bg-amber-500/30"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              <span>Re-run M6 Validation (Stale)</span>
            </button>
          )}
          {isEditable && (
            <button
              type="button"
              disabled={isBusy || !hasUnsavedChanges}
              onClick={handleSave}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-fleet-cyan text-fleet-navy text-xs font-bold hover:opacity-90 disabled:opacity-40"
            >
              <Save className="w-3.5 h-3.5" />
              <span>{isBusy ? 'Saving...' : 'Save Map Draft'}</span>
            </button>
          )}
        </div>
      </div>

      {hasUnsavedChanges && (
        <div className="px-3 py-2 rounded-xl bg-amber-500/15 border border-amber-500/30 text-xs text-amber-200 flex items-center gap-2">
          <AlertTriangle className="w-4 h-4 shrink-0" />
          <span>Unsaved route map changes. Click <strong>Save Map Draft</strong> before switching routes.</span>
        </div>
      )}

      {localError && (
        <div className="px-3 py-2 rounded-xl bg-rose-500/15 border border-rose-500/30 text-xs text-rose-200">
          {localError}
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-start">
        {/* Left Panel: Route & Ordered Stop List */}
        <div className="lg:col-span-5 space-y-3">
          <div>
            <label className="block text-[10px] font-mono uppercase text-fleet-muted mb-1">
              Proposed Route
            </label>
            <select
              value={activeRouteMatch?.proposedRouteId || ''}
              onChange={(e) => handleRouteSwitch(e.target.value)}
              className="w-full px-3 py-2 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
            >
              {matchingResults.map((rm) => (
                <option key={rm.proposedRouteId} value={rm.proposedRouteId}>
                  {rm.routeName} ({rm.stopMatches.length} stops)
                </option>
              ))}
            </select>
          </div>

          {activeRouteMatch && (
            <div className="p-3 rounded-xl bg-fleet-navy/70 border border-white/10 text-[11px] space-y-1">
              <div className="flex justify-between">
                <span className="text-fleet-muted">Bus:</span>
                <span className="font-semibold text-fleet-offwhite">
                  {activeRouteMatch.busDecision?.selectedBusId ||
                    activeRouteMatch.busMatch.matchedBusId ||
                    activeRouteMatch.busMatch.rawBusRef ||
                    'Unassigned'}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-fleet-muted">Driver:</span>
                <span className="font-semibold text-fleet-offwhite">
                  {activeRouteMatch.driverDecision?.selectedDriverId ||
                    activeRouteMatch.driverMatch.matchedDriverId ||
                    activeRouteMatch.driverMatch.rawDriverName ||
                    'Unassigned'}
                </span>
              </div>
              <div className="flex justify-between">
                <span className="text-fleet-muted">Valid Coords:</span>
                <span className="font-mono text-fleet-cyan">
                  {validMapStops.length}/{resolvedStopsWithCoords.length} stops
                </span>
              </div>
            </div>
          )}

          {/* Ordered Stop List */}
          <div className="border border-white/10 rounded-xl divide-y divide-white/10 max-h-80 overflow-y-auto">
            {resolvedStopsWithCoords.map((s) => {
              const isSelected = s.idx === selectedIdx;
              const isDupOrder = (duplicateAlerts.orderCounts.get(s.order) || 0) > 1;
              const isDupStop = s.selectedMasterStopId
                ? (duplicateAlerts.masterCounts.get(s.selectedMasterStopId) || 0) > 1
                : false;

              return (
                <div
                  key={`${s.idx}-${s.rawStopName}`}
                  onClick={() => setSelectedIdx(s.idx)}
                  className={`p-2.5 text-xs cursor-pointer flex items-center justify-between gap-2 ${
                    isSelected ? 'bg-fleet-cyan/15' : 'hover:bg-white/[0.03]'
                  }`}
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-1.5">
                      <span className="px-1.5 py-0.5 rounded bg-fleet-navy font-mono text-[10px] text-fleet-cyan">
                        #{s.order}
                      </span>
                      <span className="font-semibold text-fleet-offwhite truncate">
                        {s.rawStopName}
                      </span>
                    </div>
                    <div className="text-[10px] font-mono text-fleet-muted mt-0.5 flex flex-wrap gap-1.5">
                      <span>{s.status}</span>
                      {!s.hasValidCoords && <span className="text-rose-300">· NO COORDS</span>}
                      {s.hasOverride && <span className="text-amber-300">· DRAFT OVERRIDE</span>}
                      {isDupOrder && <span className="text-rose-300">· DUP ORDER</span>}
                      {isDupStop && <span className="text-amber-300">· DUP STOP</span>}
                    </div>
                  </div>

                  {isEditable && (
                    <div className="flex items-center gap-1 shrink-0" onClick={(e) => e.stopPropagation()}>
                      <button
                        type="button"
                        disabled={s.idx === 0}
                        onClick={() => moveStop(s.idx, -1)}
                        className="p-1 rounded hover:bg-white/10 disabled:opacity-30"
                        title="Move up"
                      >
                        <ArrowUp className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        disabled={s.idx === resolvedStopsWithCoords.length - 1}
                        onClick={() => moveStop(s.idx, 1)}
                        className="p-1 rounded hover:bg-white/10 disabled:opacity-30"
                        title="Move down"
                      >
                        <ArrowDown className="w-3.5 h-3.5" />
                      </button>
                      <button
                        type="button"
                        onClick={() => removeStop(s.idx)}
                        className="p-1 rounded text-rose-300 hover:bg-rose-500/20"
                        title="Remove from draft route"
                      >
                        <Trash2 className="w-3.5 h-3.5" />
                      </button>
                    </div>
                  )}
                </div>
              );
            })}
          </div>

          {/* Add Existing Permanent Stop */}
          {isEditable && (
            <div className="flex items-center gap-2">
              <select
                value={addStopId}
                onChange={(e) => setAddStopId(e.target.value)}
                className="flex-1 px-2.5 py-1.5 rounded-xl bg-fleet-navy border border-white/15 text-xs text-fleet-offwhite"
              >
                <option value="">Add existing master stop...</option>
                {masterStops
                  .filter((ms) => ms.active)
                  .map((ms) => (
                    <option key={ms.stopId} value={ms.stopId}>
                      {ms.name}
                    </option>
                  ))}
              </select>
              <button
                type="button"
                disabled={!addStopId}
                onClick={handleAddMasterStop}
                className="inline-flex items-center gap-1 px-3 py-1.5 rounded-xl bg-white/10 hover:bg-white/15 text-xs font-semibold disabled:opacity-40"
              >
                <Plus className="w-3.5 h-3.5" />
                <span>Add</span>
              </button>
            </div>
          )}

          {routeFindings.length > 0 && (
            <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/25 text-[11px] space-y-1">
              <p className="font-bold text-rose-200">
                Validation Findings for this Route ({routeFindings.length})
              </p>
              {routeFindings.slice(0, 4).map((f) => (
                <p key={f.issueId} className="text-rose-100/80">
                  [{f.severity}] {f.explanation}
                </p>
              ))}
            </div>
          )}
        </div>

        {/* Right Panel: Interactive Map & Selected Stop Inspector */}
        <div className="lg:col-span-7 space-y-3">
          <div className="h-[340px] rounded-2xl overflow-hidden border border-white/15 bg-fleet-navy relative">
            {loadError || !apiKey || mapsAuthFailed ? (
              <div className="h-full flex flex-col items-center justify-center p-4 text-center text-xs text-fleet-muted">
                <MapPin className="w-6 h-6 mb-2 text-fleet-cyan" />
                <p>
                  {!apiKey
                    ? 'Google Maps API key not configured in VITE_GOOGLE_MAPS_API_KEY.'
                    : mapsAuthFailed
                      ? 'Google Maps API authorization failed for this origin. Stop list and ordering controls remain available.'
                      : 'Unable to load Google Maps script.'}
                </p>
              </div>
            ) : !isLoaded ? (
              <div className="h-full flex items-center justify-center text-xs text-fleet-muted">
                Loading Map...
              </div>
            ) : (
              <MapErrorBoundary>
                <GoogleMap
                  mapContainerStyle={{ width: '100%', height: '100%' }}
                  center={
                    validMapStops[0]
                      ? { lat: validMapStops[0].effLat, lng: validMapStops[0].effLng }
                      : DEFAULT_CENTER
                  }
                  zoom={13}
                  onLoad={onMapLoad}
                  onUnmount={onMapUnmount}
                >
                  {polylinePath.length > 1 && (
                    <PolylineF
                      path={polylinePath}
                      options={{
                        strokeColor: '#38bdf8',
                        strokeOpacity: 0.85,
                        strokeWeight: 3,
                      }}
                    />
                  )}
                  {validMapStops.map((s) => (
                    <MarkerF
                      key={`${s.idx}-${s.order}`}
                      position={{ lat: s.effLat, lng: s.effLng }}
                      label={{
                        text: String(s.order),
                        color: '#ffffff',
                        fontWeight: 'bold',
                      }}
                      title={`#${s.order} ${s.rawStopName} (${s.status})`}
                      onClick={() => setSelectedIdx(s.idx)}
                    />
                  ))}
                </GoogleMap>
              </MapErrorBoundary>
            )}
          </div>
          <p className="text-[10px] font-mono text-fleet-muted">
            Path shown is an approximate straight-line stop connection (not verified road navigation). Stops with missing/invalid coordinates are excluded from the map.
          </p>

          {/* Selected Stop Inspector & Draft Coordinate Override */}
          {selectedStop && (
            <div className="p-4 rounded-xl bg-fleet-navy/70 border border-white/10 text-xs space-y-2.5">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <span className="font-bold text-fleet-offwhite">
                    #{selectedStop.order} {selectedStop.rawStopName}
                  </span>
                  <span className="ml-2 font-mono text-[10px] text-fleet-muted">
                    (Extracted order #{selectedStop.originalOrder})
                  </span>
                </div>
                {isEditable && (
                  <button
                    type="button"
                    onClick={() => {
                      setOverrideLatLng(
                        selectedStop.hasValidCoords
                          ? { lat: selectedStop.effLat, lng: selectedStop.effLng }
                          : DEFAULT_CENTER
                      );
                      setOverrideReason(selectedStop.draftCoordinateOverride?.reason || '');
                      setFlagMasterCorrection(
                        Boolean(selectedStop.draftCoordinateOverride?.flagMasterCorrection)
                      );
                      setOverridePickerOpen((v) => !v);
                    }}
                    className="px-2.5 py-1 rounded-lg bg-white/10 hover:bg-white/15 text-[11px] font-semibold"
                  >
                    {overridePickerOpen ? 'Cancel Override' : 'Draft Coordinate Override'}
                  </button>
                )}
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 text-[11px]">
                <div>
                  <span className="text-fleet-muted">Permanent Stop: </span>
                  <span className="text-fleet-offwhite">
                    {selectedStop.masterStop ? `${selectedStop.masterStop.name} (${selectedStop.masterStop.stopId})` : 'Unlinked'}
                  </span>
                </div>
                <div>
                  <span className="text-fleet-muted">Effective Coords: </span>
                  <span className="font-mono text-fleet-cyan">
                    {selectedStop.hasValidCoords
                      ? `${selectedStop.effLat.toFixed(5)}, ${selectedStop.effLng.toFixed(5)}`
                      : 'Missing / Invalid'}
                  </span>
                </div>
              </div>

              {isEditable && (
                <div>
                  <label className="block text-[10px] font-mono uppercase text-fleet-muted mb-1">
                    Re-link to Permanent Stop Master
                  </label>
                  <select
                    value={selectedStop.selectedMasterStopId || ''}
                    onChange={(e) => handleRelinkMaster(selectedStop.idx, e.target.value)}
                    className="w-full px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs text-fleet-offwhite"
                  >
                    <option value="">Mark as New Stop Candidate (unlinked)</option>
                    {masterStops
                      .filter((ms) => ms.active)
                      .map((ms) => (
                        <option key={ms.stopId} value={ms.stopId}>
                          {ms.name} ({ms.stopId})
                        </option>
                      ))}
                  </select>
                </div>
              )}

              {overridePickerOpen && isEditable && (
                <div className="pt-2 border-t border-white/10 space-y-2.5">
                  <GoogleMapPicker
                    proposedPosition={overrideLatLng}
                    existingPosition={
                      isValidCoordPair(selectedStop.masterLat, selectedStop.masterLng)
                        ? { lat: selectedStop.masterLat, lng: selectedStop.masterLng }
                        : null
                    }
                    existingStopName={selectedStop.masterStop?.name || selectedStop.rawStopName}
                    onPositionChange={(pos) => setOverrideLatLng(pos)}
                    height="220px"
                  />
                  <div className="flex flex-wrap items-center gap-2">
                    <input
                      type="text"
                      value={overrideReason}
                      onChange={(e) => setOverrideReason(e.target.value)}
                      placeholder="Reason for draft coordinate override (min 5 chars)..."
                      className="flex-1 px-2.5 py-1.5 rounded-lg bg-fleet-deep border border-white/15 text-xs text-fleet-offwhite"
                    />
                    <label className="inline-flex items-center gap-1.5 text-[11px] text-fleet-muted">
                      <input
                        type="checkbox"
                        checked={flagMasterCorrection}
                        onChange={(e) => setFlagMasterCorrection(e.target.checked)}
                      />
                      <span>Flag Master for M2 correction</span>
                    </label>
                    <button
                      type="button"
                      onClick={handleApplyCoordinateOverride}
                      className="px-3 py-1.5 rounded-lg bg-emerald-500/20 border border-emerald-500/40 text-xs font-bold text-emerald-200 hover:bg-emerald-500/30"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5 inline mr-1" />
                      Apply Draft Override
                    </button>
                  </div>
                </div>
              )}
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
