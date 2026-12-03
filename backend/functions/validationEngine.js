/**
 * M6 — Validation & Document-to-Configuration Comparison Engine
 *
 * Read-only with respect to live operational collections (`routes`, `buses`,
 * `users`, `stops`, RTDB). Writes ONLY `validationReport`, `validationHistory`,
 * and `status` on `annual_allocations/{allocationId}`.
 */

const { hasValidCoordinates, normalizeStopName } = require("./stopMaster");
const { normalizePhoneLoose } = require("./matchingEngine");
const { EDITABLE_STATUSES, IMMUTABLE_STATUSES } = require("./annualAllocation");

function hasValidLatLngBounds(stop) {
  if (!stop) return { missing: true, invalid: false };
  const hasLat = stop.latitude !== undefined && stop.latitude !== null && stop.latitude !== "";
  const hasLng = stop.longitude !== undefined && stop.longitude !== null && stop.longitude !== "";
  if (!hasLat || !hasLng) return { missing: true, invalid: false };
  const lat = Number(stop.latitude);
  const lng = Number(stop.longitude);
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return { missing: false, invalid: true };
  if (lat === 0 && lng === 0) return { missing: true, invalid: false };
  if (lat < -90 || lat > 90 || lng < -180 || lng > 180) return { missing: false, invalid: true };
  if (!hasValidCoordinates(stop)) return { missing: true, invalid: false };
  return { missing: false, invalid: false };
}

function timingsPotentiallyOverlap(rA, rB) {
  const mA = rA && rA.morningStartTime ? String(rA.morningStartTime).trim() : "";
  const mB = rB && rB.morningStartTime ? String(rB.morningStartTime).trim() : "";
  const eA = rA && rA.eveningStartTime ? String(rA.eveningStartTime).trim() : "";
  const eB = rB && rB.eveningStartTime ? String(rB.eveningStartTime).trim() : "";
  // If timing is missing or insufficient on either route, do NOT assume non-simultaneous duty
  if (!mA || !mB) return { overlap: true, timingSufficient: false };
  return {
    overlap: mA === mB || (eA && eB && eA === eB),
    timingSufficient: true,
  };
}

/**
 * Pure validation & document-to-configuration comparison across:
 * - extractedRoutes (M4)
 * - matchingResults (M5)
 * - master records (`users`, `buses`, `stops`)
 * - live `routes` (for operational conflict awareness only, read-only)
 */
function evaluateAllocationValidation({
  allocation,
  drivers = [],
  buses = [],
  masterStops = [],
  liveRoutes = [],
  now = Date.now(),
  validatedBy = "admin",
}) {
  const allocationId = allocation.allocationId || "";
  const sourceDocVersion = allocation.sourceDocument?.documentVersion || 1;
  const extractedRoutes = Array.isArray(allocation.extractedRoutes)
    ? allocation.extractedRoutes
    : [];
  const matchingResults = Array.isArray(allocation.matchingResults)
    ? allocation.matchingResults
    : [];
  const proposedRoutes = Array.isArray(allocation.proposedRoutes)
    ? allocation.proposedRoutes
    : [];

  const driverById = new Map(drivers.map((d) => [d.uid, d]));
  const busById = new Map(buses.map((b) => [b.busId, b]));
  const stopById = new Map(masterStops.map((s) => [s.stopId, s]));
  const extractedById = new Map(extractedRoutes.map((er) => [er.proposedRouteId, er]));
  const matchById = new Map(matchingResults.map((mr) => [mr.proposedRouteId, mr]));

  const findings = [];
  let totalChecks = 0;
  let passedChecks = 0;
  let driverConflicts = 0;
  let busConflicts = 0;
  let stopIssues = 0;
  let missingCoordinates = 0;
  let unresolvedMatchingIssues = 0;

  const routeErrorSet = new Set();
  const routeWarningSet = new Set();

  const addFinding = ({
    category,
    severity,
    affectedRouteId = null,
    affectedRouteName = null,
    entityType = null,
    entityId = null,
    extractedValue = null,
    masterValue = null,
    explanation,
    suggestedResolution,
    adminActionRequired = severity !== "INFO",
  }) => {
    const issueId = `VAL-${findings.length + 1}`;
    findings.push({
      issueId,
      category,
      severity,
      affectedRouteId,
      affectedRouteName,
      entityType,
      entityId,
      extractedValue,
      masterValue,
      explanation,
      suggestedResolution,
      adminActionRequired,
      resolved: false,
      resolutionReason: null,
      resolvedBy: null,
      resolvedAt: null,
    });
    if (affectedRouteId) {
      if (severity === "ERROR") routeErrorSet.add(affectedRouteId);
      else if (severity === "WARNING") routeWarningSet.add(affectedRouteId);
    }
  };

  // Track duplicate route names/IDs & duplicate driver/bus assignments
  const seenRouteNames = new Map();
  const driverUsage = new Map();
  const busUsage = new Map();

  for (const er of extractedRoutes) {
    const rId = er.proposedRouteId || "";
    const rName = er.routeName ? String(er.routeName).trim() : "";
    const mr = matchById.get(rId);

    // 1. Route checks
    totalChecks++;
    if (!rId || !rName) {
      addFinding({
        category: "ROUTES",
        severity: "ERROR",
        affectedRouteId: rId || null,
        affectedRouteName: rName || "(Unnamed Route)",
        explanation: "Extracted route is missing a route identifier or route name.",
        suggestedResolution: "Provide a valid route name and identifier in the draft.",
      });
    } else {
      const normRoute = normalizeStopName(rName);
      if (seenRouteNames.has(normRoute)) {
        addFinding({
          category: "ROUTES",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          extractedValue: rName,
          masterValue: seenRouteNames.get(normRoute),
          explanation: `Duplicate route name '${rName}' detected (also on ${seenRouteNames.get(normRoute)}).`,
          suggestedResolution: "Merge or rename duplicate route entries.",
        });
      } else {
        seenRouteNames.set(normRoute, rId);
        passedChecks++;
      }
    }

    if (!mr) {
      totalChecks++;
      unresolvedMatchingIssues++;
      addFinding({
        category: "DOCUMENT_COMPARISON",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        explanation: "Extracted route has no corresponding M5 matching configuration.",
        suggestedResolution: "Run M5 Entity Matching before validation.",
      });
      continue;
    }

    // 2. Driver validation
    totalChecks++;
    const effectiveDriverId = mr.driverDecision?.confirmed
      ? mr.driverDecision.selectedDriverId
      : mr.driverMatch?.matchedDriverId || null;
    const dStatus = mr.driverDecision?.confirmed
      ? "MATCHED"
      : mr.driverMatch?.status || "UNMATCHED";

    if (dStatus === "MISSING_INFORMATION") {
      unresolvedMatchingIssues++;
      addFinding({
        category: "DRIVERS",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "DRIVER",
        explanation: "Route has no driver assigned in the extracted document.",
        suggestedResolution: "Select a permanent active driver in Matching Review.",
      });
    } else if (dStatus === "AMBIGUOUS" || dStatus === "UNMATCHED") {
      unresolvedMatchingIssues++;
      addFinding({
        category: "DRIVERS",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "DRIVER",
        extractedValue: er.rawDriverName || er.rawDriverPhone || er.rawDriverId || null,
        explanation: `Driver match is ${dStatus} (${mr.driverMatch?.reason || "requires admin confirmation"}).`,
        suggestedResolution: "Confirm or select the correct permanent driver.",
      });
    } else if (!effectiveDriverId || !driverById.has(effectiveDriverId)) {
      addFinding({
        category: "DRIVERS",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "DRIVER",
        entityId: effectiveDriverId,
        extractedValue: er.rawDriverId || er.rawDriverName || null,
        explanation: `Referenced driver '${effectiveDriverId || "null"}' does not exist in users master.`,
        suggestedResolution: "Assign an existing active permanent driver.",
      });
    } else {
      const drv = driverById.get(effectiveDriverId);
      if (drv.active === false || dStatus === "INACTIVE") {
        addFinding({
          category: "DRIVERS",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "DRIVER",
          entityId: drv.uid,
          extractedValue: er.rawDriverName || er.rawDriverPhone || null,
          masterValue: `${drv.name} (INACTIVE)`,
          explanation: `Assigned driver '${drv.name}' is INACTIVE.`,
          suggestedResolution: "Activate the driver account or assign an active driver.",
        });
      } else {
        passedChecks++;
        if (!driverUsage.has(drv.uid)) driverUsage.set(drv.uid, []);
        driverUsage.get(drv.uid).push({ rId, rName, er, drv });

        // Document-to-configuration comparison for Driver
        totalChecks++;
        const diffs = [];
        if (
          er.rawDriverId &&
          drv.permanentDriverId &&
          String(er.rawDriverId).trim().toLowerCase() !==
            String(drv.permanentDriverId).trim().toLowerCase()
        ) {
          diffs.push(`ID: doc='${er.rawDriverId}' vs master='${drv.permanentDriverId}'`);
        }
        if (
          er.rawDriverPhone &&
          drv.phoneNumber &&
          normalizePhoneLoose(er.rawDriverPhone) !== normalizePhoneLoose(drv.phoneNumber)
        ) {
          diffs.push(`Phone: doc='${er.rawDriverPhone}' vs master='${drv.phoneNumber}'`);
        }
        if (
          er.rawDriverName &&
          drv.name &&
          normalizeStopName(er.rawDriverName) !== normalizeStopName(drv.name)
        ) {
          diffs.push(`Name: doc='${er.rawDriverName}' vs master='${drv.name}'`);
        }
        if (diffs.length > 0) {
          addFinding({
            category: "DOCUMENT_COMPARISON",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "DRIVER",
            entityId: drv.uid,
            extractedValue: `${er.rawDriverName || ""} ${er.rawDriverPhone || ""} ${er.rawDriverId || ""}`.trim(),
            masterValue: `${drv.name} (${drv.phoneNumber || drv.permanentDriverId || drv.uid})`,
            explanation: `Extracted driver details differ from selected permanent driver (${diffs.join("; ")}).`,
            suggestedResolution: "Verify whether the selected driver is intentional and record reason if keeping.",
          });
        } else {
          passedChecks++;
        }
      }
    }

    // 3. Bus validation
    totalChecks++;
    const effectiveBusId = mr.busDecision?.confirmed
      ? mr.busDecision.selectedBusId
      : mr.busMatch?.matchedBusId || null;
    const bStatus = mr.busDecision?.confirmed
      ? "MATCHED"
      : mr.busMatch?.status || "UNMATCHED";

    if (bStatus === "MISSING_INFORMATION") {
      unresolvedMatchingIssues++;
      addFinding({
        category: "BUSES",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "BUS",
        explanation: "Route has no bus assigned in the extracted document.",
        suggestedResolution: "Select an existing active bus in Matching Review.",
      });
    } else if (bStatus === "AMBIGUOUS" || bStatus === "UNMATCHED") {
      unresolvedMatchingIssues++;
      addFinding({
        category: "BUSES",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "BUS",
        extractedValue: er.rawBusRef || null,
        explanation: `Bus match is ${bStatus} (${mr.busMatch?.reason || "unresolved"}).`,
        suggestedResolution: "Select an existing active bus in Matching Review.",
      });
    } else if (!effectiveBusId || !busById.has(effectiveBusId)) {
      addFinding({
        category: "BUSES",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        entityType: "BUS",
        entityId: effectiveBusId,
        extractedValue: er.rawBusRef || null,
        explanation: `Referenced bus '${effectiveBusId || "null"}' does not exist in buses master.`,
        suggestedResolution: "Select a valid bus from buses master.",
      });
    } else {
      const bus = busById.get(effectiveBusId);
      if (bus.active === false || bStatus === "INACTIVE") {
        addFinding({
          category: "BUSES",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "BUS",
          entityId: bus.busId,
          extractedValue: er.rawBusRef || null,
          masterValue: `${bus.busId} (INACTIVE)`,
          explanation: `Assigned bus '${bus.busId}' is INACTIVE.`,
          suggestedResolution: "Activate the bus or assign an active bus.",
        });
      } else {
        passedChecks++;
        if (!busUsage.has(bus.busId)) busUsage.set(bus.busId, []);
        busUsage.get(bus.busId).push({ rId, rName, er, bus });

        // Document comparison for Bus
        totalChecks++;
        const rawBusNorm = normalizeStopName(er.rawBusRef || "");
        const busIdNorm = normalizeStopName(bus.busId);
        const busNumNorm = normalizeStopName(bus.busNumber || "");
        const busRegNorm = normalizeStopName(bus.registrationNumber || "");
        if (
          rawBusNorm &&
          rawBusNorm !== busIdNorm &&
          rawBusNorm !== busNumNorm &&
          rawBusNorm !== busRegNorm &&
          !busIdNorm.endsWith(` ${rawBusNorm}`)
        ) {
          addFinding({
            category: "DOCUMENT_COMPARISON",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "BUS",
            entityId: bus.busId,
            extractedValue: er.rawBusRef,
            masterValue: `${bus.busId} (${bus.registrationNumber || bus.busNumber})`,
            explanation: `Extracted bus identifier '${er.rawBusRef}' differs from selected bus '${bus.busId}'.`,
            suggestedResolution: "Confirm the bus selection matches the official document.",
          });
        } else {
          passedChecks++;
        }
      }
    }

    // 4. Stop validation & document comparison
    const rawStops = Array.isArray(er.rawStops) ? er.rawStops : [];
    const stopMatches = Array.isArray(mr.stopMatches) ? mr.stopMatches : [];

    totalChecks++;
    if (stopMatches.length !== rawStops.length) {
      addFinding({
        category: "DOCUMENT_COMPARISON",
        severity: "ERROR",
        affectedRouteId: rId,
        affectedRouteName: rName,
        extractedValue: `${rawStops.length} stops`,
        masterValue: `${stopMatches.length} matched stops`,
        explanation: "Stop count in matching configuration differs from extracted document.",
        suggestedResolution: "Re-run M5 matching to synchronize stops.",
      });
    } else {
      passedChecks++;
    }

    const seenMasterStopsInRoute = new Set();
    const seenOrdersInRoute = new Set();

    stopMatches.forEach((sm, idx) => {
      const rawStop = rawStops[idx];
      const orderVal = Number(sm.order);
      totalChecks++;
      if (!Number.isInteger(orderVal) || orderVal <= 0) {
        stopIssues++;
        addFinding({
          category: "STOPS",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "STOP",
          extractedValue: sm.rawStopName,
          explanation: `Stop '${sm.rawStopName || `#${idx + 1}`}' has missing or invalid sequence order (${sm.order}).`,
          suggestedResolution: "Assign sequential positive integer stop orders (1..N).",
        });
      } else if (seenOrdersInRoute.has(orderVal)) {
        stopIssues++;
        addFinding({
          category: "STOPS",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "STOP",
          extractedValue: `order=${orderVal} (${sm.rawStopName})`,
          explanation: `Duplicate stop sequence number ${orderVal} in route '${rName}'.`,
          suggestedResolution: "Fix duplicate sequence numbers in the route.",
        });
      } else {
        seenOrdersInRoute.add(orderVal);
        if (rawStop && Number(rawStop.order) !== orderVal) {
          addFinding({
            category: "DOCUMENT_COMPARISON",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            extractedValue: `order=${rawStop.order}`,
            masterValue: `order=${orderVal}`,
            explanation: `Stop sequence order for '${sm.rawStopName}' differs from extracted order (${rawStop.order}).`,
            suggestedResolution: "Confirm stop sequence against official document.",
          });
        } else {
          passedChecks++;
        }
      }

      const effectiveStopId =
        sm.adminDecision?.confirmed && sm.adminDecision.action === "LINK_MASTER"
          ? sm.adminDecision.selectedMasterStopId
          : sm.matchedMasterStopId || null;
      const effectiveStopStatus = sm.adminDecision?.confirmed
        ? sm.adminDecision.action === "NEW_STOP_CANDIDATE"
          ? "NEW_STOP_CANDIDATE"
          : "MATCHED"
        : sm.status;

      totalChecks++;
      if (effectiveStopStatus === "NEW_STOP_CANDIDATE") {
        const isConfirmedNew = Boolean(
          sm.adminDecision?.confirmed && sm.adminDecision.action === "NEW_STOP_CANDIDATE"
        );
        stopIssues++;
        if (!isConfirmedNew) {
          unresolvedMatchingIssues++;
        }
        addFinding({
          category: "STOPS",
          severity: isConfirmedNew ? "WARNING" : "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "STOP",
          extractedValue: sm.rawStopName,
          explanation: isConfirmedNew
            ? `Stop '${sm.rawStopName}' is confirmed as a new stop candidate and will be created without coordinates (can be added later).`
            : `Stop '${sm.rawStopName}' is a new stop candidate not yet in Permanent Stop Master.`,
          suggestedResolution: isConfirmedNew
            ? "Acknowledge warning to publish now and add coordinates later, or link to an existing master stop."
            : "Confirm as New Stop Candidate or link to an existing master stop.",
        });
      } else if (
        effectiveStopStatus === "AMBIGUOUS" ||
        effectiveStopStatus === "UNMATCHED" ||
        effectiveStopStatus === "MISSING_INFORMATION"
      ) {
        stopIssues++;
        unresolvedMatchingIssues++;
        addFinding({
          category: "STOPS",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "STOP",
          extractedValue: sm.rawStopName,
          explanation: `Stop '${sm.rawStopName}' is ${effectiveStopStatus} and requires admin resolution.`,
          suggestedResolution: "Link to an existing master stop or mark as a new stop candidate.",
        });
      } else if (!effectiveStopId || !stopById.has(effectiveStopId)) {
        stopIssues++;
        addFinding({
          category: "STOPS",
          severity: "ERROR",
          affectedRouteId: rId,
          affectedRouteName: rName,
          entityType: "STOP",
          entityId: effectiveStopId,
          extractedValue: sm.rawStopName,
          explanation: `Referenced master stop '${effectiveStopId || "null"}' does not exist in stops master.`,
          suggestedResolution: "Select an existing master stop.",
        });
      } else {
        const ms = stopById.get(effectiveStopId);
        if (seenMasterStopsInRoute.has(ms.stopId)) {
          stopIssues++;
          addFinding({
            category: "STOPS",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            entityId: ms.stopId,
            extractedValue: sm.rawStopName,
            masterValue: ms.name,
            explanation: `Duplicate stop '${ms.name}' (${ms.stopId}) appears multiple times in route '${rName}'.`,
            suggestedResolution: "Verify whether the route intentionally visits this stop twice or remove duplicate.",
          });
        } else {
          seenMasterStopsInRoute.add(ms.stopId);
        }

        if (ms.active === false) {
          stopIssues++;
          addFinding({
            category: "STOPS",
            severity: "ERROR",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            entityId: ms.stopId,
            extractedValue: sm.rawStopName,
            masterValue: `${ms.name} (INACTIVE)`,
            explanation: `Master stop '${ms.name}' (${ms.stopId}) is INACTIVE.`,
            suggestedResolution: "Reactivate the stop or select an active master stop.",
          });
        }

        const coordCheck = hasValidLatLngBounds(ms);
        if (coordCheck.invalid) {
          stopIssues++;
          missingCoordinates++;
          addFinding({
            category: "COORDINATES",
            severity: "ERROR",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            entityId: ms.stopId,
            extractedValue: sm.rawStopName,
            masterValue: `(${ms.latitude}, ${ms.longitude})`,
            explanation: `Master stop '${ms.name}' has INVALID coordinates (${ms.latitude}, ${ms.longitude}).`,
            suggestedResolution: "Correct the coordinates in Permanent Stop Master (M2).",
          });
        } else if (coordCheck.missing) {
          stopIssues++;
          missingCoordinates++;
          addFinding({
            category: "COORDINATES",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            entityId: ms.stopId,
            extractedValue: sm.rawStopName,
            masterValue: `(${ms.latitude}, ${ms.longitude})`,
            explanation: `Master stop '${ms.name}' is MISSING valid coordinates (can still publish with warning acknowledgement).`,
            suggestedResolution: "Set coordinates on Permanent Stop Master (M2) or via M7 Map Review, or acknowledge warning to publish.",
          });
        } else {
          passedChecks++;
        }

        // Document comparison for Stop name
        if (
          sm.rawStopName &&
          normalizeStopName(sm.rawStopName) !== normalizeStopName(ms.name) &&
          !(Array.isArray(ms.aliases) && ms.aliases.some((a) => normalizeStopName(a) === normalizeStopName(sm.rawStopName)))
        ) {
          addFinding({
            category: "DOCUMENT_COMPARISON",
            severity: "WARNING",
            affectedRouteId: rId,
            affectedRouteName: rName,
            entityType: "STOP",
            entityId: ms.stopId,
            extractedValue: sm.rawStopName,
            masterValue: ms.name,
            explanation: `Extracted stop name '${sm.rawStopName}' differs from selected master stop '${ms.name}'.`,
            suggestedResolution: "Confirm mapping or add alias in Permanent Stop Master.",
          });
        }
      }
    });
  }

  // Check proposedRoutes without corresponding extracted source info
  for (const pr of proposedRoutes) {
    if (pr.proposedRouteId && !extractedById.has(pr.proposedRouteId)) {
      totalChecks++;
      addFinding({
        category: "DOCUMENT_COMPARISON",
        severity: "WARNING",
        affectedRouteId: pr.proposedRouteId,
        affectedRouteName: pr.routeName,
        masterValue: pr.routeName,
        explanation: `Proposed route '${pr.routeName}' has no corresponding extracted source route.`,
        suggestedResolution: "Verify manual addition against official document.",
      });
    }
  }

  // Duplicate driver assignments across routes
  for (const [driverId, usages] of driverUsage.entries()) {
    if (usages.length > 1) {
      driverConflicts++;
      const timingInfo = timingsPotentiallyOverlap(usages[0].er, usages[1].er);
      addFinding({
        category: "DUPLICATE_ASSIGNMENTS",
        severity: "ERROR",
        affectedRouteId: usages.map((u) => u.rId).join(", "),
        affectedRouteName: usages.map((u) => u.rName).join(" vs "),
        entityType: "DRIVER",
        entityId: driverId,
        masterValue: usages[0].drv.name,
        explanation: timingInfo.timingSufficient
          ? `Driver '${usages[0].drv.name}' is assigned to ${usages.length} routes (${usages.map((u) => u.rName).join(", ")}).`
          : `Driver '${usages[0].drv.name}' is assigned to ${usages.length} routes and timing info is insufficient to rule out overlap.`,
        suggestedResolution: "Assign distinct drivers or clarify shift timings before approval.",
      });
    }
  }

  // Duplicate bus assignments across routes
  for (const [busId, usages] of busUsage.entries()) {
    if (usages.length > 1) {
      busConflicts++;
      const timingInfo = timingsPotentiallyOverlap(usages[0].er, usages[1].er);
      addFinding({
        category: "DUPLICATE_ASSIGNMENTS",
        severity: "ERROR",
        affectedRouteId: usages.map((u) => u.rId).join(", "),
        affectedRouteName: usages.map((u) => u.rName).join(" vs "),
        entityType: "BUS",
        entityId: busId,
        masterValue: busId,
        explanation: timingInfo.timingSufficient
          ? `Bus '${busId}' is assigned to ${usages.length} routes (${usages.map((u) => u.rName).join(", ")}).`
          : `Bus '${busId}' is assigned to ${usages.length} routes and timing info is insufficient to rule out overlap.`,
        suggestedResolution: "Assign distinct buses or clarify shift timings before approval.",
      });
    }
  }

  const errorCount = findings.filter((f) => f.severity === "ERROR").length;
  const warningCount = findings.filter((f) => f.severity === "WARNING").length;
  const unresolvedIssueCount = findings.filter((f) => !f.resolved && f.severity !== "INFO").length;

  let status = "VALIDATED";
  if (extractedRoutes.length === 0) {
    status = "VALIDATION_FAILED";
  } else if (errorCount > 0) {
    status = "VALIDATION_FAILED";
  } else if (warningCount > 0) {
    status = "VALIDATION_WITH_WARNINGS";
  }

  const validRoutes = extractedRoutes.filter(
    (er) => !routeErrorSet.has(er.proposedRouteId)
  ).length;

  const validationRunId = `VALRUN-${now}`;

  return {
    validationRunId,
    allocationId,
    sourceDocumentVersion: sourceDocVersion,
    validatedAt: now,
    validatedBy,
    status,
    isStale: false,
    staleReason: null,
    totalChecks,
    passedChecks,
    warningCount,
    errorCount,
    unresolvedIssueCount,
    overview: {
      totalRoutes: extractedRoutes.length,
      validRoutes,
      routesWithErrors: routeErrorSet.size,
      routesWithWarnings: routeWarningSet.size,
      driverConflicts,
      busConflicts,
      stopIssues,
      missingCoordinates,
      unresolvedMatchingIssues,
    },
    findings,
  };
}

async function processRunAllocationValidation(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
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
    const err = new Error(`Allocation '${allocationId}' is '${alloc.status}' and cannot be validated/modified.`);
    err.code = "failed-precondition";
    throw err;
  }

  const [usersSnap, busesSnap, stopsSnap, routesSnap] = await Promise.all([
    db.collection("users").where("role", "==", "DRIVER").get(),
    db.collection("buses").get(),
    db.collection("stops").get(),
    db.collection("routes").get(),
  ]);

  const drivers = usersSnap.docs.map((d) => ({ uid: d.id, ...(d.data() || {}) }));
  const buses = busesSnap.docs.map((d) => ({ busId: d.id, ...(d.data() || {}) }));
  const masterStops = stopsSnap.docs.map((d) => ({ stopId: d.id, ...(d.data() || {}) }));
  const liveRoutes = routesSnap.docs.map((d) => ({ routeId: d.id, ...(d.data() || {}) }));

  const now = Date.now();
  const validatedBy = (adminContext && adminContext.uid) || "admin";

  const report = evaluateAllocationValidation({
    allocation: alloc,
    drivers,
    buses,
    masterStops,
    liveRoutes,
    now,
    validatedBy,
  });

  const prevHistory = Array.isArray(alloc.validationHistory) ? alloc.validationHistory : [];
  const nextHistory = [
    ...prevHistory,
    {
      validationRunId: report.validationRunId,
      sourceDocumentVersion: report.sourceDocumentVersion,
      validatedAt: report.validatedAt,
      validatedBy: report.validatedBy,
      status: report.status,
      errorCount: report.errorCount,
      warningCount: report.warningCount,
      unresolvedIssueCount: report.unresolvedIssueCount,
    },
  ].slice(-20);

  const nextAllocStatus =
    report.status === "VALIDATED" || report.status === "VALIDATION_WITH_WARNINGS"
      ? "VALIDATED"
      : "REVIEW_REQUIRED";

  await allocRef.update({
    status: nextAllocStatus,
    validationReport: report,
    validationHistory: nextHistory,
    updatedAt: now,
    updatedBy: validatedBy,
  });

  return {
    success: true,
    allocationId,
    validationReport: report,
    allocationStatus: nextAllocStatus,
  };
}

/**
 * Allows an active Admin to mark a WARNING (or reviewed issue) as resolved with
 * a mandatory explanation. Serious ERROR findings cannot be dismissed without
 * fixing the underlying data/matching first.
 */
async function processResolveValidationIssue(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const issueId = data && data.issueId ? String(data.issueId).trim() : "";
  const reason = data && data.reason ? String(data.reason).trim() : "";
  if (!allocationId || !issueId) {
    throw new Error("allocationId and issueId are required.");
  }
  if (reason.length < 5) {
    throw new Error("A clear explanation (at least 5 characters) is required to resolve a validation issue.");
  }

  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";

  const updatedReport = await db.runTransaction(async (tx) => {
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

    const report = cur.validationReport;
    if (!report || !Array.isArray(report.findings)) {
      const err = new Error("No validationReport exists on this allocation.");
      err.code = "failed-precondition";
      throw err;
    }

    const idx = report.findings.findIndex((f) => f.issueId === issueId);
    if (idx < 0) {
      const err = new Error(`Validation issue '${issueId}' not found.`);
      err.code = "not-found";
      throw err;
    }

    const target = report.findings[idx];
    if (target.severity === "ERROR") {
      const err = new Error(
        "ERROR-severity validation issues cannot be dismissed. Fix the underlying match or master record and re-run validation."
      );
      err.code = "failed-precondition";
      throw err;
    }

    const nextFindings = [...report.findings];
    nextFindings[idx] = {
      ...target,
      resolved: true,
      resolutionReason: reason,
      resolvedBy: adminUid,
      resolvedAt: now,
    };

    const nextUnresolved = nextFindings.filter((f) => !f.resolved && f.severity !== "INFO").length;
    const nextReport = {
      ...report,
      findings: nextFindings,
      unresolvedIssueCount: nextUnresolved,
    };

    tx.update(ref, {
      validationReport: nextReport,
      updatedAt: now,
      updatedBy: adminUid,
    });
    return nextReport;
  });

  return { success: true, allocationId, validationReport: updatedReport };
}

module.exports = {
  hasValidLatLngBounds,
  timingsPotentiallyOverlap,
  evaluateAllocationValidation,
  processRunAllocationValidation,
  processResolveValidationIssue,
};
