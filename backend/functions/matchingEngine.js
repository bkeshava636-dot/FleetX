/**
 * M5 — Driver, Bus & Stop Matching Engine
 *
 * Connects M4 extracted route data (`extractedRoutes`) to existing permanent
 * master records (`users` drivers, `buses`, `stops`) inside staged
 * `annual_allocations/{allocationId}` drafts.
 *
 * Core rules:
 * - Matching != approval != publishing.
 * - Never modifies live `routes`, `buses`, `users`, `stops`, or RTDB.
 * - Never overwrites raw M4 `extractedRoutes`.
 * - Never auto-assigns drivers by name alone.
 * - Never auto-creates buses or master stops.
 * - Preserves manually confirmed admin decisions across re-runs unless explicitly reset.
 */

const {
  matchStopCandidate,
  hasValidCoordinates,
  normalizeStopName,
} = require("./stopMaster");
const { EDITABLE_STATUSES, IMMUTABLE_STATUSES } = require("./annualAllocation");

function normalizePhoneLoose(phoneNumber) {
  if (phoneNumber == null) return null;
  const raw = String(phoneNumber).trim();
  if (!raw || /[a-zA-Z]/.test(raw)) return null;
  const digits = raw.replace(/\D/g, "");
  let norm = digits;
  if (digits.length === 12 && digits.startsWith("91")) {
    norm = digits.slice(2);
  } else if (digits.length === 11 && digits.startsWith("0")) {
    norm = digits.slice(1);
  }
  if (norm.length !== 10 || !/^[6-9]/.test(norm)) return null;
  return norm;
}

function normalizeBusToken(value) {
  return String(value || "")
    .trim()
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, "");
}

function extractBusDigits(value) {
  const m = String(value || "").trim().match(/^(?:BUS[-\s]*)?0*(\d+)$/i);
  return m ? m[1] : null;
}

function summarizeDriverCandidate(d) {
  return {
    uid: d.uid,
    name: d.name || "",
    permanentDriverId: d.permanentDriverId || null,
    customId: d.customId || null,
    phoneNumber: d.phoneNumber || null,
    active: d.active !== false,
  };
}

function summarizeBusCandidate(b) {
  return {
    busId: b.busId,
    busNumber: b.busNumber || "",
    registrationNumber: b.registrationNumber || "",
    active: b.active !== false,
  };
}

function summarizeStopCandidate(s) {
  return {
    stopId: s.stopId,
    name: s.name || "",
    latitude: Number(s.latitude) || 0,
    longitude: Number(s.longitude) || 0,
    active: s.active !== false,
    hasCoordinates: hasValidCoordinates(s),
  };
}

/**
 * Priority:
 * 1. Permanent Driver ID (`permanentDriverId` / `customId` / `uid`)
 * 2. Normalized 10-digit Indian mobile number
 * 3. Name-only -> candidate suggestion ONLY (AMBIGUOUS, never auto-MATCHED)
 */
function matchDriverRecord(extractedRoute, drivers) {
  const rawDriverId = extractedRoute.rawDriverId
    ? String(extractedRoute.rawDriverId).trim()
    : "";
  const rawDriverPhone = extractedRoute.rawDriverPhone
    ? String(extractedRoute.rawDriverPhone).trim()
    : "";
  const rawDriverName = extractedRoute.rawDriverName
    ? String(extractedRoute.rawDriverName).trim()
    : "";

  const extracted = {
    rawDriverId: rawDriverId || null,
    rawDriverPhone: rawDriverPhone || null,
    rawDriverName: rawDriverName || null,
  };

  if (!rawDriverId && !rawDriverPhone && !rawDriverName) {
    return {
      ...extracted,
      status: "MISSING_INFORMATION",
      matchedDriverId: null,
      candidates: [],
      method: "NONE",
      confidence: 0,
      reason: "No driver ID, phone number, or name present in extracted document.",
      requiresConfirmation: true,
    };
  }

  const list = Array.isArray(drivers) ? drivers : [];

  // Priority 1: Permanent Driver ID
  if (rawDriverId) {
    const idLower = rawDriverId.toLowerCase();
    const idMatches = list.filter(
      (d) =>
        String(d.permanentDriverId || "").trim().toLowerCase() === idLower ||
        String(d.customId || "").trim().toLowerCase() === idLower ||
        String(d.uid || "").trim().toLowerCase() === idLower
    );
    if (idMatches.length === 1) {
      const m = idMatches[0];
      if (m.active === false) {
        return {
          ...extracted,
          status: "INACTIVE",
          matchedDriverId: m.uid,
          candidates: [summarizeDriverCandidate(m)],
          method: "PERMANENT_DRIVER_ID",
          confidence: 0.95,
          reason: `Matched driver '${m.name}' by ID, but account is INACTIVE.`,
          requiresConfirmation: true,
        };
      }
      return {
        ...extracted,
        status: "MATCHED",
        matchedDriverId: m.uid,
        candidates: [summarizeDriverCandidate(m)],
        method: "PERMANENT_DRIVER_ID",
        confidence: 1.0,
        reason: "Exact permanent Driver ID match.",
        requiresConfirmation: false,
      };
    }
    if (idMatches.length > 1) {
      return {
        ...extracted,
        status: "AMBIGUOUS",
        matchedDriverId: null,
        candidates: idMatches.map(summarizeDriverCandidate),
        method: "PERMANENT_DRIVER_ID_MULTIPLE",
        confidence: 0.6,
        reason: "Multiple driver records matched the provided Driver ID.",
        requiresConfirmation: true,
      };
    }
  }

  // Priority 2: Registered Mobile Number
  if (rawDriverPhone) {
    const normPhone = normalizePhoneLoose(rawDriverPhone);
    if (normPhone) {
      const phoneMatches = list.filter(
        (d) => normalizePhoneLoose(d.phoneNumber) === normPhone
      );
      if (phoneMatches.length === 1) {
        const m = phoneMatches[0];
        if (m.active === false) {
          return {
            ...extracted,
            status: "INACTIVE",
            matchedDriverId: m.uid,
            candidates: [summarizeDriverCandidate(m)],
            method: "PHONE_NUMBER",
            confidence: 0.9,
            reason: `Matched driver '${m.name}' by mobile number, but account is INACTIVE.`,
            requiresConfirmation: true,
          };
        }
        return {
          ...extracted,
          status: "MATCHED",
          matchedDriverId: m.uid,
          candidates: [summarizeDriverCandidate(m)],
          method: "PHONE_NUMBER",
          confidence: 0.96,
          reason: "Exact normalized 10-digit mobile number match.",
          requiresConfirmation: false,
        };
      }
      if (phoneMatches.length > 1) {
        return {
          ...extracted,
          status: "AMBIGUOUS",
          matchedDriverId: null,
          candidates: phoneMatches.map(summarizeDriverCandidate),
          method: "DUPLICATE_PHONE",
          confidence: 0.55,
          reason: "Multiple driver accounts share this mobile number.",
          requiresConfirmation: true,
        };
      }
    }
  }

  // Priority 3: Name-only suggestion (NEVER auto-assign)
  if (rawDriverName) {
    const targetNorm = normalizeStopName(rawDriverName);
    const nameMatches = list.filter((d) => {
      const dNorm = normalizeStopName(d.name);
      return dNorm && (dNorm === targetNorm || dNorm.includes(targetNorm) || targetNorm.includes(dNorm));
    });
    if (nameMatches.length > 0) {
      return {
        ...extracted,
        status: "AMBIGUOUS",
        matchedDriverId: null,
        candidates: nameMatches.slice(0, 5).map(summarizeDriverCandidate),
        method: "NAME_CANDIDATE_ONLY",
        confidence: 0.55,
        reason: "Name-only match never auto-assigns; admin confirmation required.",
        requiresConfirmation: true,
      };
    }
  }

  return {
    ...extracted,
    status: "UNMATCHED",
    matchedDriverId: null,
    candidates: [],
    method: "NO_MATCH",
    confidence: 0,
    reason: "No matching permanent driver record found.",
    requiresConfirmation: true,
  };
}

/**
 * Priority:
 * 1. Exact busId
 * 2. Exact normalized busNumber (or unique numeric bus number)
 * 3. Exact normalized registrationNumber
 */
function matchBusRecord(extractedRoute, buses) {
  const rawBusRef = extractedRoute.rawBusRef
    ? String(extractedRoute.rawBusRef).trim()
    : "";

  if (!rawBusRef) {
    return {
      rawBusRef: null,
      status: "MISSING_INFORMATION",
      matchedBusId: null,
      candidates: [],
      method: "NONE",
      confidence: 0,
      reason: "No bus number or registration present in extracted document.",
      requiresConfirmation: true,
      conflictFlag: false,
      conflictRoutes: [],
    };
  }

  const list = Array.isArray(buses) ? buses : [];
  const token = normalizeBusToken(rawBusRef);
  const digits = extractBusDigits(rawBusRef);

  const evaluateMatches = (matches, method, confidence) => {
    if (matches.length === 1) {
      const b = matches[0];
      if (b.active === false) {
        return {
          rawBusRef,
          status: "INACTIVE",
          matchedBusId: b.busId,
          candidates: [summarizeBusCandidate(b)],
          method,
          confidence: Number((confidence * 0.9).toFixed(2)),
          reason: `Matched bus '${b.busId}', but bus is INACTIVE.`,
          requiresConfirmation: true,
          conflictFlag: false,
          conflictRoutes: [],
        };
      }
      return {
        rawBusRef,
        status: "MATCHED",
        matchedBusId: b.busId,
        candidates: [summarizeBusCandidate(b)],
        method,
        confidence,
        reason: `Matched via ${method}.`,
        requiresConfirmation: false,
        conflictFlag: false,
        conflictRoutes: [],
      };
    }
    if (matches.length > 1) {
      return {
        rawBusRef,
        status: "AMBIGUOUS",
        matchedBusId: null,
        candidates: matches.map(summarizeBusCandidate),
        method: `${method}_MULTIPLE`,
        confidence: 0.6,
        reason: "Multiple buses matched this identifier.",
        requiresConfirmation: true,
        conflictFlag: false,
        conflictRoutes: [],
      };
    }
    return null;
  };

  // 1. Exact busId
  const byId = list.filter((b) => normalizeBusToken(b.busId) === token);
  const idRes = evaluateMatches(byId, "EXACT_BUS_ID", 1.0);
  if (idRes) return idRes;

  // 2. Normalized busNumber (or unique numeric equivalence e.g. BUS-01 <-> 1)
  const byNum = list.filter(
    (b) =>
      normalizeBusToken(b.busNumber) === token ||
      (digits && extractBusDigits(b.busNumber) === digits)
  );
  const numRes = evaluateMatches(byNum, "BUS_NUMBER", 0.96);
  if (numRes) return numRes;

  // 3. Registration number
  const byReg = list.filter(
    (b) => b.registrationNumber && normalizeBusToken(b.registrationNumber) === token
  );
  const regRes = evaluateMatches(byReg, "REGISTRATION_NUMBER", 0.94);
  if (regRes) return regRes;

  return {
    rawBusRef,
    status: "UNMATCHED",
    matchedBusId: null,
    candidates: [],
    method: "NO_MATCH",
    confidence: 0,
    reason: `No existing bus matched '${rawBusRef}'.`,
    requiresConfirmation: true,
    conflictFlag: false,
    conflictRoutes: [],
  };
}

/**
 * Reuses M2 `matchStopCandidate` against `stops/{masterStopId}`.
 */
function matchExtractedStop(rawStop, masterStops) {
  const rawStopName = rawStop && rawStop.stopName ? String(rawStop.stopName).trim() : "";
  const order = Number.isFinite(Number(rawStop && rawStop.order)) ? Number(rawStop.order) : 1;

  if (!rawStopName) {
    return {
      rawStopName: "",
      order,
      morningTime: (rawStop && rawStop.morningTime) || null,
      eveningTime: (rawStop && rawStop.eveningTime) || null,
      status: "MISSING_INFORMATION",
      matchedMasterStopId: null,
      candidates: [],
      method: "NONE",
      confidence: 0,
      reason: "Stop name is empty.",
      requiresConfirmation: true,
    };
  }

  const res = matchStopCandidate(
    { name: rawStopName, masterStopId: rawStop.masterStopId || undefined },
    masterStops
  );

  if (res.status === "AUTO_MATCH" && res.matchedStop) {
    const ms = res.matchedStop;
    const hasCoords = hasValidCoordinates(ms);
    return {
      rawStopName,
      order,
      morningTime: (rawStop && rawStop.morningTime) || null,
      eveningTime: (rawStop && rawStop.eveningTime) || null,
      status: hasCoords ? "MATCHED" : "NEEDS_REVIEW",
      matchedMasterStopId: ms.stopId,
      candidates: [summarizeStopCandidate(ms)],
      method: res.matchType,
      confidence: res.confidence,
      reason: hasCoords
        ? `Matched permanent stop '${ms.name}' via ${res.matchType}.`
        : `Matched permanent stop '${ms.name}', but coordinates are missing.`,
      requiresConfirmation: !hasCoords,
    };
  }

  if (res.status === "AMBIGUOUS" || res.status === "NEEDS_REVIEW") {
    return {
      rawStopName,
      order,
      morningTime: (rawStop && rawStop.morningTime) || null,
      eveningTime: (rawStop && rawStop.eveningTime) || null,
      status: "AMBIGUOUS",
      matchedMasterStopId: null,
      candidates: (res.candidates || []).map(summarizeStopCandidate),
      method: res.matchType,
      confidence: res.confidence,
      reason:
        res.matchType === "FUZZY_SIMILARITY"
          ? "Fuzzy stop-name candidate requires admin confirmation."
          : "Multiple permanent stops matched this name.",
      requiresConfirmation: true,
    };
  }

  return {
    rawStopName,
    order,
    morningTime: (rawStop && rawStop.morningTime) || null,
    eveningTime: (rawStop && rawStop.eveningTime) || null,
    status: "NEW_STOP_CANDIDATE",
    matchedMasterStopId: null,
    candidates: [],
    method: "NO_MATCH",
    confidence: 0,
    reason: "No matching stop in Permanent Stop Master; candidate for admin creation.",
    requiresConfirmation: true,
  };
}

function computeMatchingSummary(matchingResults) {
  const summary = {
    totalRoutes: matchingResults.length,
    totalDrivers: matchingResults.length,
    matchedDrivers: 0,
    ambiguousDrivers: 0,
    unmatchedDrivers: 0,
    inactiveDrivers: 0,
    missingDriverInfo: 0,
    totalBuses: matchingResults.length,
    matchedBuses: 0,
    ambiguousBuses: 0,
    unmatchedBuses: 0,
    inactiveBuses: 0,
    conflictingBuses: 0,
    totalStops: 0,
    matchedStops: 0,
    ambiguousStops: 0,
    newStopCandidates: 0,
    needsReviewStops: 0,
    itemsAwaitingReview: 0,
  };

  for (const r of matchingResults) {
    const dStatus = r.driverDecision?.confirmed ? "MATCHED" : r.driverMatch.status;
    if (dStatus === "MATCHED") summary.matchedDrivers++;
    else if (dStatus === "AMBIGUOUS") { summary.ambiguousDrivers++; summary.itemsAwaitingReview++; }
    else if (dStatus === "INACTIVE") { summary.inactiveDrivers++; summary.itemsAwaitingReview++; }
    else if (dStatus === "MISSING_INFORMATION") { summary.missingDriverInfo++; summary.itemsAwaitingReview++; }
    else { summary.unmatchedDrivers++; summary.itemsAwaitingReview++; }

    const bStatus = r.busDecision?.confirmed ? "MATCHED" : r.busMatch.status;
    if (bStatus === "MATCHED") summary.matchedBuses++;
    else if (bStatus === "AMBIGUOUS") { summary.ambiguousBuses++; summary.itemsAwaitingReview++; }
    else if (bStatus === "INACTIVE") { summary.inactiveBuses++; summary.itemsAwaitingReview++; }
    else { summary.unmatchedBuses++; summary.itemsAwaitingReview++; }
    if (r.busMatch.conflictFlag) summary.conflictingBuses++;

    for (const s of r.stopMatches || []) {
      summary.totalStops++;
      const sStatus = s.adminDecision?.confirmed ? "MATCHED" : s.status;
      if (sStatus === "MATCHED") summary.matchedStops++;
      else if (sStatus === "NEW_STOP_CANDIDATE") { summary.newStopCandidates++; summary.itemsAwaitingReview++; }
      else if (sStatus === "NEEDS_REVIEW") { summary.needsReviewStops++; summary.itemsAwaitingReview++; }
      else { summary.ambiguousStops++; summary.itemsAwaitingReview++; }
    }
  }
  return summary;
}

/**
 * Runs M5 matching on `extractedRoutes` inside `annual_allocations/{allocationId}`
 * and stores traceable `matchingResults` while preserving raw `extractedRoutes`
 * and existing manually confirmed admin decisions (unless `resetConfirmed: true`).
 */
async function processRunAllocationMatching(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const resetConfirmed = Boolean(data && data.resetConfirmed);
  if (!allocationId) throw new Error("allocationId is required.");

  const allocRef = db.collection("annual_allocations").doc(allocationId);
  const allocSnap = await allocRef.get();
  if (!allocSnap.exists) {
    const err = new Error(`Allocation '${allocationId}' not found.`);
    err.code = "not-found";
    throw err;
  }

  const alloc = allocSnap.data() || {};
  if (IMMUTABLE_STATUSES.includes(alloc.status) || !EDITABLE_STATUSES.includes(alloc.status)) {
    const err = new Error(`Allocation '${allocationId}' has status '${alloc.status}' and cannot be modified.`);
    err.code = "failed-precondition";
    throw err;
  }

  const extractedRoutes = Array.isArray(alloc.extractedRoutes) ? alloc.extractedRoutes : [];
  if (extractedRoutes.length === 0) {
    const err = new Error("No extractedRoutes found on this allocation. Run M4 extraction first.");
    err.code = "failed-precondition";
    throw err;
  }

  const [usersSnap, busesSnap, stopsSnap] = await Promise.all([
    db.collection("users").where("role", "==", "DRIVER").get(),
    db.collection("buses").get(),
    db.collection("stops").get(),
  ]);

  const drivers = usersSnap.docs.map((d) => ({ uid: d.id, ...(d.data() || {}) }));
  const buses = busesSnap.docs.map((d) => ({ busId: d.id, ...(d.data() || {}) }));
  const masterStops = stopsSnap.docs.map((d) => ({ stopId: d.id, ...(d.data() || {}) }));

  const prevByRouteId = new Map();
  if (!resetConfirmed && Array.isArray(alloc.matchingResults)) {
    for (const prev of alloc.matchingResults) {
      if (prev && prev.proposedRouteId) prevByRouteId.set(prev.proposedRouteId, prev);
    }
  }

  const matchingResults = extractedRoutes.map((er) => {
    const prev = prevByRouteId.get(er.proposedRouteId) || {};
    const driverMatch = matchDriverRecord(er, drivers);
    const busMatch = matchBusRecord(er, buses);

    const prevStops = Array.isArray(prev.stopMatches) ? prev.stopMatches : [];
    const stopMatches = (Array.isArray(er.rawStops) ? er.rawStops : []).map((rs, idx) => {
      const fresh = matchExtractedStop(rs, masterStops);
      const rsOrder = Number(rs.order) || idx + 1;
      const rsNameNorm = String(rs.stopName || "").trim().toLowerCase();
      const prevStop =
        prevStops.find(
          (p) =>
            (Number.isFinite(Number(p.originalOrder)) && Number(p.originalOrder) === rsOrder) ||
            (rsNameNorm && String(p.rawStopName || "").trim().toLowerCase() === rsNameNorm)
        ) || prevStops[idx];
      if (!resetConfirmed && prevStop && prevStop.adminDecision && prevStop.adminDecision.confirmed) {
        fresh.adminDecision = prevStop.adminDecision;
      }
      return fresh;
    });

    const entry = {
      proposedRouteId: er.proposedRouteId,
      routeName: er.routeName,
      driverMatch,
      busMatch,
      stopMatches,
    };

    if (!resetConfirmed && prev.driverDecision && prev.driverDecision.confirmed) {
      entry.driverDecision = prev.driverDecision;
    }
    if (!resetConfirmed && prev.busDecision && prev.busDecision.confirmed) {
      entry.busDecision = prev.busDecision;
    }
    return entry;
  });

  // Detect conflicting bus assignments across proposed routes
  const busUsage = new Map();
  for (const r of matchingResults) {
    const effectiveBusId = r.busDecision?.confirmed
      ? r.busDecision.selectedBusId
      : r.busMatch.matchedBusId;
    if (effectiveBusId) {
      if (!busUsage.has(effectiveBusId)) busUsage.set(effectiveBusId, []);
      busUsage.get(effectiveBusId).push(r.proposedRouteId);
    }
  }
  for (const r of matchingResults) {
    const effectiveBusId = r.busDecision?.confirmed
      ? r.busDecision.selectedBusId
      : r.busMatch.matchedBusId;
    if (effectiveBusId && (busUsage.get(effectiveBusId) || []).length > 1) {
      r.busMatch.conflictFlag = true;
      r.busMatch.conflictRoutes = busUsage.get(effectiveBusId).filter((id) => id !== r.proposedRouteId);
    }
  }

  const matchingSummary = computeMatchingSummary(matchingResults);
  const now = Date.now();
  const matchedBy = (adminContext && adminContext.uid) || "admin";

  const matchingMetadata = {
    matchedAt: now,
    matchedBy,
    sourceDocumentVersion: alloc.sourceDocument?.documentVersion || 1,
    sourceFileName: alloc.sourceDocument?.fileName || null,
  };

  await allocRef.update({
    matchingResults,
    matchingSummary,
    matchingMetadata,
    updatedAt: now,
    updatedBy: matchedBy,
  });

  return {
    success: true,
    allocationId,
    matchingSummary,
    matchingMetadata,
    matchingResults,
  };
}

/**
 * Records an explicit Admin confirmation/correction for a driver, bus, or stop match
 * after verifying the target ID against Firestore permanent master records.
 */
async function processConfirmAllocationMatch(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const proposedRouteId = data && data.proposedRouteId ? String(data.proposedRouteId).trim() : "";
  const targetType = data && data.targetType ? String(data.targetType).trim().toUpperCase() : "";
  if (!allocationId || !proposedRouteId || !["DRIVER", "BUS", "STOP"].includes(targetType)) {
    throw new Error("allocationId, proposedRouteId, and targetType (DRIVER|BUS|STOP) are required.");
  }

  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";

  // Verify referenced master record BEFORE transaction
  if (targetType === "DRIVER") {
    const driverId = data.selectedId ? String(data.selectedId).trim() : "";
    if (!driverId) throw new Error("selectedId (driver uid) is required.");
    const snap = await db.collection("users").doc(driverId).get();
    if (!snap.exists || (snap.data() || {}).role !== "DRIVER") {
      throw new Error(`Driver '${driverId}' does not exist in users master.`);
    }
    if ((snap.data() || {}).active === false) {
      throw new Error(`Driver '${driverId}' is INACTIVE and cannot be confirmed.`);
    }
  } else if (targetType === "BUS") {
    const busId = data.selectedId ? String(data.selectedId).trim() : "";
    if (!busId) throw new Error("selectedId (busId) is required.");
    const snap = await db.collection("buses").doc(busId).get();
    if (!snap.exists) {
      throw new Error(`Bus '${busId}' does not exist in buses master.`);
    }
    if ((snap.data() || {}).active === false) {
      throw new Error(`Bus '${busId}' is INACTIVE and cannot be confirmed.`);
    }
  } else if (targetType === "STOP") {
    const action = data.stopAction === "NEW_STOP_CANDIDATE" ? "NEW_STOP_CANDIDATE" : "LINK_MASTER";
    if (action === "LINK_MASTER") {
      const masterStopId = data.selectedId ? String(data.selectedId).trim() : "";
      if (!masterStopId) throw new Error("selectedId (masterStopId) is required.");
      const snap = await db.collection("stops").doc(masterStopId).get();
      if (!snap.exists) {
        throw new Error(`Master stop '${masterStopId}' does not exist in stops master.`);
      }
    }
  }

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

    const routeMatch = { ...matchingResults[routeIdx] };
    const decisionStamp = {
      confirmed: true,
      confirmedBy: adminUid,
      confirmedByName: adminName,
      confirmedAt: now,
    };

    if (targetType === "DRIVER") {
      routeMatch.driverDecision = { ...decisionStamp, selectedDriverId: String(data.selectedId).trim() };
    } else if (targetType === "BUS") {
      routeMatch.busDecision = { ...decisionStamp, selectedBusId: String(data.selectedId).trim() };
    } else if (targetType === "STOP") {
      const stopIndex = Number(data.stopIndex);
      const stopMatches = Array.isArray(routeMatch.stopMatches) ? [...routeMatch.stopMatches] : [];
      if (!Number.isInteger(stopIndex) || stopIndex < 0 || stopIndex >= stopMatches.length) {
        throw new Error("Valid stopIndex is required.");
      }
      stopMatches[stopIndex] = {
        ...stopMatches[stopIndex],
        adminDecision: {
          ...decisionStamp,
          action: data.stopAction === "NEW_STOP_CANDIDATE" ? "NEW_STOP_CANDIDATE" : "LINK_MASTER",
          selectedMasterStopId:
            data.stopAction === "NEW_STOP_CANDIDATE" ? null : String(data.selectedId).trim(),
        },
      };
      routeMatch.stopMatches = stopMatches;
    }

    matchingResults[routeIdx] = routeMatch;
    const matchingSummary = computeMatchingSummary(matchingResults);

    tx.update(ref, {
      matchingResults,
      matchingSummary,
      updatedAt: now,
      updatedBy: adminUid,
    });

    return { matchingSummary, routeMatch };
  });

  return { success: true, allocationId, ...result };
}

module.exports = {
  normalizePhoneLoose,
  normalizeBusToken,
  matchDriverRecord,
  matchBusRecord,
  matchExtractedStop,
  computeMatchingSummary,
  processRunAllocationMatching,
  processConfirmAllocationMatch,
};
