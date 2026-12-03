/**
 * M7 — Map-Based Annual Route Review & Draft Correction Backend
 *
 * Saves stop sequence changes, master-stop re-links, draft stop additions/removals,
 * and draft-only coordinate overrides exclusively inside `annual_allocations/{allocationId}`.
 *
 * Guarantees:
 * - Never modifies `stops/{masterStopId}` (Permanent Stop Master).
 * - Never modifies live `routes/{routeId}`, `buses`, `users`, or RTDB.
 * - Preserves original M4 `extractedRoutes`, `rawStopName`, and `originalOrder`.
 * - Marks existing M6 `validationReport` as stale whenever route stops/coordinates change.
 * - Appends structured audit trail entries to `mapReviewAuditTrail`.
 */

const { EDITABLE_STATUSES, IMMUTABLE_STATUSES } = require("./annualAllocation");
const { computeMatchingSummary } = require("./matchingEngine");
const { hasValidLatLngBounds } = require("./validationEngine");

async function processSaveAnnualRouteDraftReview(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const proposedRouteId = data && data.proposedRouteId ? String(data.proposedRouteId).trim() : "";
  const submittedStops = data && Array.isArray(data.stops) ? data.stops : null;
  const reviewReason = data && data.reason ? String(data.reason).trim() : "M7 Map Review update";

  if (!allocationId || !proposedRouteId || !submittedStops) {
    throw new Error("allocationId, proposedRouteId, and stops array are required.");
  }

  // Validate all referenced masterStopIds & any draft coordinate overrides BEFORE transaction
  const masterIdsToVerify = new Set();
  for (let i = 0; i < submittedStops.length; i++) {
    const s = submittedStops[i];
    if (!s || typeof s !== "object") {
      throw new Error(`Invalid stop entry at index ${i}.`);
    }
    const orderNum = Number(s.order);
    if (!Number.isInteger(orderNum) || orderNum <= 0) {
      throw new Error(`Stop at index ${i} must have a positive integer order.`);
    }
    const action = s.action === "NEW_STOP_CANDIDATE" ? "NEW_STOP_CANDIDATE" : "LINK_MASTER";
    const targetMasterId = s.selectedMasterStopId
      ? String(s.selectedMasterStopId).trim()
      : s.matchedMasterStopId
        ? String(s.matchedMasterStopId).trim()
        : "";
    if (action === "LINK_MASTER" && targetMasterId) {
      masterIdsToVerify.add(targetMasterId);
    }
    if (s.draftCoordinateOverride) {
      const ov = s.draftCoordinateOverride;
      const check = hasValidLatLngBounds({
        latitude: ov.latitude,
        longitude: ov.longitude,
        visibleOnMap: true,
      });
      if (check.missing || check.invalid) {
        throw new Error(
          `Invalid draftCoordinateOverride for stop '${s.rawStopName || i + 1}': coordinates must be valid non-zero lat/lng.`
        );
      }
      if (!ov.reason || String(ov.reason).trim().length < 5) {
        throw new Error("Draft coordinate override requires a reason of at least 5 characters.");
      }
    }
  }

  const masterDocs = new Map();
  for (const mId of masterIdsToVerify) {
    const snap = await db.collection("stops").doc(mId).get();
    if (!snap.exists) {
      throw new Error(`Referenced master stop '${mId}' does not exist in Permanent Stop Master.`);
    }
    masterDocs.set(mId, { stopId: snap.id, ...(snap.data() || {}) });
  }

  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";

  const result = await db.runTransaction(async (tx) => {
    const ref = db.collection("annual_allocations").doc(allocationId);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      const err = new Error(`Allocation '${allocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }
    const cur = snap.data() || {};
    if (IMMUTABLE_STATUSES.includes(cur.status) || !EDITABLE_STATUSES.includes(cur.status)) {
      const err = new Error(`Allocation '${allocationId}' is '${cur.status}' and cannot be modified.`);
      err.code = "failed-precondition";
      throw err;
    }

    const matchingResults = Array.isArray(cur.matchingResults) ? [...cur.matchingResults] : [];
    const routeIdx = matchingResults.findIndex((r) => r.proposedRouteId === proposedRouteId);
    if (routeIdx < 0) {
      const err = new Error(`Proposed route '${proposedRouteId}' not found in matchingResults.`);
      err.code = "not-found";
      throw err;
    }

    const prevRoute = matchingResults[routeIdx];
    const prevStops = Array.isArray(prevRoute.stopMatches) ? prevRoute.stopMatches : [];

    const nextStops = submittedStops.map((s, idx) => {
      const explicitMasterId =
        String(s.selectedMasterStopId || s.matchedMasterStopId || "").trim() || null;
      const action =
        s.action === "NEW_STOP_CANDIDATE" && !explicitMasterId
          ? "NEW_STOP_CANDIDATE"
          : "LINK_MASTER";
      const masterId = action === "LINK_MASTER" ? explicitMasterId : null;
      const ms = masterId ? masterDocs.get(masterId) : null;

      const updatedStop = {
        rawStopName: String(s.rawStopName || (ms ? ms.name : "")).trim(),
        order: Number(s.order),
        originalOrder: Number.isFinite(Number(s.originalOrder))
          ? Number(s.originalOrder)
          : Number(s.order),
        morningTime: s.morningTime || null,
        eveningTime: s.eveningTime || null,
        status:
          action === "NEW_STOP_CANDIDATE"
            ? "NEW_STOP_CANDIDATE"
            : masterId
              ? "MATCHED"
              : "UNMATCHED",
        matchedMasterStopId: masterId,
        candidates: ms
          ? [
              {
                stopId: ms.stopId,
                name: ms.name || "",
                latitude: Number(ms.latitude) || 0,
                longitude: Number(ms.longitude) || 0,
                active: ms.active !== false,
                hasCoordinates: !hasValidLatLngBounds(ms).missing && !hasValidLatLngBounds(ms).invalid,
              },
            ]
          : Array.isArray(s.candidates)
            ? s.candidates
            : [],
        method: s.method || (masterId ? "ADMIN_MAP_REVIEW" : "NEW_STOP_CANDIDATE"),
        confidence: masterId ? 1.0 : 0,
        reason: s.reason || "Updated during M7 Map Review.",
        requiresConfirmation: action === "NEW_STOP_CANDIDATE" || !masterId,
        adminDecision: {
          confirmed: true,
          action,
          selectedMasterStopId: masterId,
          confirmedBy: adminUid,
          confirmedByName: adminName,
          confirmedAt: now,
        },
      };

      if (s.draftCoordinateOverride) {
        const ov = s.draftCoordinateOverride;
        updatedStop.draftCoordinateOverride = {
          latitude: Number(Number(ov.latitude).toFixed(6)),
          longitude: Number(Number(ov.longitude).toFixed(6)),
          masterLatitude: ms ? Number(ms.latitude) || 0 : 0,
          masterLongitude: ms ? Number(ms.longitude) || 0 : 0,
          reason: String(ov.reason).trim(),
          flagMasterCorrection: Boolean(ov.flagMasterCorrection),
          updatedBy: adminUid,
          updatedByName: adminName,
          updatedAt: now,
        };
      }
      return updatedStop;
    });

    matchingResults[routeIdx] = {
      ...prevRoute,
      stopMatches: nextStops,
    };

    const matchingSummary = computeMatchingSummary(matchingResults);
    const prevAudit = Array.isArray(cur.mapReviewAuditTrail) ? cur.mapReviewAuditTrail : [];
    const auditEntry = {
      auditId: `M7-${now}`,
      allocationId,
      routeId: proposedRouteId,
      stopId: null,
      changeType: "ROUTE_MAP_REVIEW_SAVE",
      originalExtractedValue: `${prevStops.length} stops`,
      previousDraftValue: prevStops.map((st) => `${st.order}:${st.rawStopName}`).join(" -> "),
      updatedDraftValue: nextStops.map((st) => `${st.order}:${st.rawStopName}`).join(" -> "),
      reason: reviewReason,
      updatedBy: adminUid,
      updatedByName: adminName,
      updatedAt: now,
    };

    const patch = {
      status: "REVIEW_REQUIRED",
      matchingResults,
      matchingSummary,
      mapReviewAuditTrail: [...prevAudit, auditEntry].slice(-50),
      updatedAt: now,
      updatedBy: adminUid,
    };

    if (cur.validationReport) {
      patch.validationReport = {
        ...cur.validationReport,
        isStale: true,
        staleReason: "Route stops/sequence/coordinates modified in M7 Map Review; re-validation required.",
      };
    }

    tx.update(ref, patch);
    return {
      matchingSummary,
      routeMatch: matchingResults[routeIdx],
      auditEntry,
      validationStale: Boolean(patch.validationReport?.isStale),
    };
  });

  return { success: true, allocationId, ...result };
}

module.exports = {
  processSaveAnnualRouteDraftReview,
};
