/**
 * M10 — Academic Year History, Version Comparison, Forward-Versioned Rollback & Reconciliation
 *
 * Core principles:
 * - Historical `allocation_snapshots` and `allocation_publications` are immutable.
 * - Rollback ALWAYS creates a new forward draft version (`V{n+1}`) that goes through
 *   M6 validation, M8 explicit approval, and M8 locked/fenced publication (higher fencingToken).
 * - Read-only reconciliation NEVER modifies operational Firestore or RTDB records.
 * - Controlled repair respects `publication_locks`, `fencingToken`, active temporary
 *   assignments (`hasTemporary`), and active `bus_swaps`.
 */

const { makeAllocationId } = require("./annualAllocation");
const { hasValidLatLngBounds } = require("./validationEngine");
const {
  acquirePublicationLock,
  verifyFencingToken,
  releasePublicationLock,
} = require("./publicationEngine");

/**
 * Pure deterministic comparison of two immutable `allocation_snapshots` documents.
 */
function compareAllocationSnapshots(snapshotA, snapshotB) {
  if (!snapshotA || !snapshotB) {
    throw new Error("Both snapshotA and snapshotB are required for comparison.");
  }
  const routesA = Array.isArray(snapshotA.routes) ? snapshotA.routes : [];
  const routesB = Array.isArray(snapshotB.routes) ? snapshotB.routes : [];

  const mapA = new Map(routesA.map((r) => [r.routeId || r.proposedRouteId, r]));
  const mapB = new Map(routesB.map((r) => [r.routeId || r.proposedRouteId, r]));
  const allKeys = new Set([...mapA.keys(), ...mapB.keys()]);

  const routeDiffs = [];
  const summary = {
    addedRoutes: 0,
    removedRoutes: 0,
    modifiedRoutes: 0,
    unchangedRoutes: 0,
    driverChanges: 0,
    busChanges: 0,
    stopChanges: 0,
  };

  for (const key of allKeys) {
    const a = mapA.get(key) || null;
    const b = mapB.get(key) || null;

    if (!a && b) {
      summary.addedRoutes++;
      routeDiffs.push({
        routeId: key,
        routeName: b.name || key,
        changeType: "ADDED",
        oldValue: null,
        newValue: { name: b.name, busId: b.busId, driverId: b.driverId, stopCount: (b.stops || []).length },
        details: [`Route '${b.name}' added with ${(b.stops || []).length} stops.`],
        stopDiffs: (b.stops || []).map((s) => ({
          stopId: s.masterStopId || s.stopId,
          name: s.name,
          changeType: "ADDED",
          oldOrder: null,
          newOrder: s.order,
        })),
      });
      continue;
    }

    if (a && !b) {
      summary.removedRoutes++;
      routeDiffs.push({
        routeId: key,
        routeName: a.name || key,
        changeType: "REMOVED",
        oldValue: { name: a.name, busId: a.busId, driverId: a.driverId, stopCount: (a.stops || []).length },
        newValue: null,
        details: [`Route '${a.name}' removed.`],
        stopDiffs: (a.stops || []).map((s) => ({
          stopId: s.masterStopId || s.stopId,
          name: s.name,
          changeType: "REMOVED",
          oldOrder: s.order,
          newOrder: null,
        })),
      });
      continue;
    }

    const details = [];
    if (a.name !== b.name) details.push(`Renamed: '${a.name}' -> '${b.name}'`);
    if ((a.driverId || null) !== (b.driverId || null)) {
      summary.driverChanges++;
      details.push(`Driver: '${a.driverId || "none"}' -> '${b.driverId || "none"}'`);
    }
    if ((a.busId || null) !== (b.busId || null)) {
      summary.busChanges++;
      details.push(`Bus: '${a.busId || "none"}' -> '${b.busId || "none"}'`);
    }

    const stopsA = Array.isArray(a.stops) ? a.stops : [];
    const stopsB = Array.isArray(b.stops) ? b.stops : [];
    const stopMapA = new Map(stopsA.map((s) => [s.masterStopId || s.stopId || s.name, s]));
    const stopMapB = new Map(stopsB.map((s) => [s.masterStopId || s.stopId || s.name, s]));
    const stopKeys = new Set([...stopMapA.keys(), ...stopMapB.keys()]);
    const stopDiffs = [];

    for (const sk of stopKeys) {
      const sa = stopMapA.get(sk) || null;
      const sb = stopMapB.get(sk) || null;
      if (!sa && sb) {
        summary.stopChanges++;
        stopDiffs.push({ stopId: sk, name: sb.name, changeType: "ADDED", oldOrder: null, newOrder: sb.order });
      } else if (sa && !sb) {
        summary.stopChanges++;
        stopDiffs.push({ stopId: sk, name: sa.name, changeType: "REMOVED", oldOrder: sa.order, newOrder: null });
      } else if (sa && sb) {
        const sChanges = [];
        if (sa.order !== sb.order) sChanges.push(`order ${sa.order} -> ${sb.order}`);
        if (Number(sa.latitude) !== Number(sb.latitude) || Number(sa.longitude) !== Number(sb.longitude)) {
          sChanges.push(`coords (${sa.latitude},${sa.longitude}) -> (${sb.latitude},${sb.longitude})`);
        }
        if (sa.name !== sb.name) sChanges.push(`name '${sa.name}' -> '${sb.name}'`);
        if (sChanges.length > 0) {
          summary.stopChanges++;
          stopDiffs.push({
            stopId: sk,
            name: sb.name,
            changeType: "MODIFIED",
            oldOrder: sa.order,
            newOrder: sb.order,
            details: sChanges,
          });
        }
      }
    }

    if (details.length > 0 || stopDiffs.length > 0) {
      summary.modifiedRoutes++;
      routeDiffs.push({
        routeId: key,
        routeName: b.name || a.name || key,
        changeType: "MODIFIED",
        oldValue: { name: a.name, busId: a.busId, driverId: a.driverId, stopCount: stopsA.length },
        newValue: { name: b.name, busId: b.busId, driverId: b.driverId, stopCount: stopsB.length },
        details,
        stopDiffs,
      });
    } else {
      summary.unchangedRoutes++;
      routeDiffs.push({
        routeId: key,
        routeName: b.name || key,
        changeType: "UNCHANGED",
        oldValue: { name: a.name, busId: a.busId, driverId: a.driverId, stopCount: stopsA.length },
        newValue: { name: b.name, busId: b.busId, driverId: b.driverId, stopCount: stopsB.length },
        details: [],
        stopDiffs: [],
      });
    }
  }

  return {
    snapshotA: {
      snapshotId: snapshotA.snapshotId,
      publicationId: snapshotA.publicationId,
      academicYear: snapshotA.academicYear,
      allocationId: snapshotA.allocationId,
      allocationVersion: snapshotA.allocationVersion,
    },
    snapshotB: {
      snapshotId: snapshotB.snapshotId,
      publicationId: snapshotB.publicationId,
      academicYear: snapshotB.academicYear,
      allocationId: snapshotB.allocationId,
      allocationVersion: snapshotB.allocationVersion,
    },
    summary,
    routeDiffs,
  };
}

/**
 * Creates a new forward-versioned rollback DRAFT (`V{n+1}`) from an immutable historical snapshot.
 * Blocks if required drivers, buses, or stops no longer exist or are invalid.
 */
async function processCreateRollbackDraft(db, data, adminContext) {
  const sourceSnapshotId = data && data.sourceSnapshotId ? String(data.sourceSnapshotId).trim() : "";
  const reason = data && data.reason ? String(data.reason).trim() : "";
  if (!sourceSnapshotId) throw new Error("sourceSnapshotId is required.");
  if (reason.length < 5) {
    throw new Error("A rollback reason (at least 5 characters) is required.");
  }

  const snapDoc = await db.collection("allocation_snapshots").doc(sourceSnapshotId).get();
  if (!snapDoc.exists) {
    const err = new Error(`Historical snapshot '${sourceSnapshotId}' not found.`);
    err.code = "not-found";
    throw err;
  }
  const srcSnap = snapDoc.data() || {};
  const srcRoutes = Array.isArray(srcSnap.routes) ? srcSnap.routes : [];
  if (srcRoutes.length === 0 || !srcSnap.academicYear) {
    const err = new Error(`Historical snapshot '${sourceSnapshotId}' is corrupted or incomplete.`);
    err.code = "failed-precondition";
    throw err;
  }

  // Verify every referenced master record still exists & is valid (never auto-recreate)
  const [usersSnap, busesSnap, stopsSnap] = await Promise.all([
    db.collection("users").where("role", "==", "DRIVER").get(),
    db.collection("buses").get(),
    db.collection("stops").get(),
  ]);
  const driverMap = new Map(usersSnap.docs.map((d) => [d.id, d.data() || {}]));
  const busMap = new Map(busesSnap.docs.map((d) => [d.id, d.data() || {}]));
  const stopMap = new Map(stopsSnap.docs.map((d) => [d.id, d.data() || {}]));

  for (const r of srcRoutes) {
    if (!r.driverId || !driverMap.has(r.driverId)) {
      const err = new Error(`Rollback blocked: permanent driver '${r.driverId || "none"}' no longer exists.`);
      err.code = "failed-precondition";
      throw err;
    }
    if (driverMap.get(r.driverId).active === false) {
      const err = new Error(`Rollback blocked: driver '${r.driverId}' is INACTIVE.`);
      err.code = "failed-precondition";
      throw err;
    }
    if (!r.busId || !busMap.has(r.busId)) {
      const err = new Error(`Rollback blocked: bus '${r.busId || "none"}' no longer exists.`);
      err.code = "failed-precondition";
      throw err;
    }
    if (busMap.get(r.busId).active === false) {
      const err = new Error(`Rollback blocked: bus '${r.busId}' is INACTIVE.`);
      err.code = "failed-precondition";
      throw err;
    }
    for (const s of r.stops || []) {
      const mId = s.masterStopId;
      if (!mId || !stopMap.has(mId)) {
        const err = new Error(`Rollback blocked: permanent stop '${mId || "none"}' no longer exists.`);
        err.code = "failed-precondition";
        throw err;
      }
      if (stopMap.get(mId).active === false) {
        const err = new Error(`Rollback blocked: permanent stop '${mId}' is INACTIVE.`);
        err.code = "failed-precondition";
        throw err;
      }
      const coordCheck = hasValidLatLngBounds(stopMap.get(mId));
      if (coordCheck.missing || coordCheck.invalid) {
        const err = new Error(`Rollback blocked: stop '${mId}' has missing/invalid coordinates.`);
        err.code = "failed-precondition";
        throw err;
      }
    }
  }

  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";
  const academicYearKey = srcSnap.academicYear;

  const created = await db.runTransaction(async (tx) => {
    const yearSnap = await tx.get(
      db.collection("annual_allocations").where("academicYearKey", "==", academicYearKey)
    );
    let maxVersion = Number(srcSnap.allocationVersion) || 1;
    let baseEffectiveFrom = `${academicYearKey.slice(0, 4)}-08-01`;
    let baseEffectiveTo = null;
    for (const d of yearSnap.docs) {
      const data = d.data() || {};
      if ((Number(data.version) || 0) > maxVersion) maxVersion = Number(data.version);
      if (data.effectiveFrom) baseEffectiveFrom = data.effectiveFrom;
      if (data.effectiveTo !== undefined) baseEffectiveTo = data.effectiveTo;
    }

    const nextVersion = maxVersion + 1;
    const newAllocationId = makeAllocationId(academicYearKey, nextVersion);

    const extractedRoutes = srcRoutes.map((r, idx) => ({
      proposedRouteId: r.proposedRouteId || `PROUTE-${idx + 1}`,
      routeName: r.name,
      rawBusRef: r.busId,
      rawDriverId: driverMap.get(r.driverId)?.permanentDriverId || r.driverId,
      rawDriverName: driverMap.get(r.driverId)?.name || r.driverName || null,
      rawDriverPhone: driverMap.get(r.driverId)?.phoneNumber || null,
      rawStops: (r.stops || []).map((s, sIdx) => ({
        stopName: s.name,
        order: s.order || sIdx + 1,
      })),
      confidence: 1.0,
      warnings: [],
    }));

    const matchingResults = srcRoutes.map((r, idx) => ({
      proposedRouteId: r.proposedRouteId || `PROUTE-${idx + 1}`,
      routeId: r.routeId,
      routeName: r.name,
      driverMatch: {
        status: r.driverId ? "MATCHED" : "MISSING",
        rawDriverId: r.driverId || null,
        rawDriverName: r.driverName || r.driverId || null,
        matchedDriverId: r.driverId || null,
        method: "ROLLBACK_SNAPSHOT",
        confidence: r.driverId ? 1.0 : 0,
        reason: `Restored from snapshot ${sourceSnapshotId}`,
        requiresConfirmation: false,
      },
      busMatch: {
        status: r.busId ? "MATCHED" : "MISSING",
        rawBusRef: r.busNumber || r.busId || null,
        matchedBusId: r.busId || null,
        method: "ROLLBACK_SNAPSHOT",
        confidence: r.busId ? 1.0 : 0,
        reason: `Restored from snapshot ${sourceSnapshotId}`,
        requiresConfirmation: false,
      },
      stopMatches: (r.stops || []).map((s, sIdx) => ({
        rawStopName: s.name,
        order: s.order || sIdx + 1,
        originalOrder: s.order || sIdx + 1,
        status: "MATCHED",
        matchedMasterStopId: s.masterStopId,
        method: "ROLLBACK_SNAPSHOT",
        confidence: 1.0,
        reason: `Restored from snapshot ${sourceSnapshotId}`,
        requiresConfirmation: false,
      })),
    }));

    const payload = {
      allocationId: newAllocationId,
      academicYear: academicYearKey,
      academicYearKey,
      effectiveFrom: baseEffectiveFrom,
      effectiveTo: baseEffectiveTo,
      status: "REVIEW_REQUIRED",
      version: nextVersion,
      parentAllocationId: srcSnap.allocationId,
      rollbackFrom: {
        sourceSnapshotId,
        sourcePublicationId: srcSnap.publicationId,
        sourceAllocationId: srcSnap.allocationId,
        sourceAllocationVersion: srcSnap.allocationVersion,
        reason,
        requestedBy: adminUid,
        requestedByName: adminName,
        requestedAt: now,
      },
      sourceDocument: {
        documentVersion: 1,
        fileName: `rollback_from_${srcSnap.publicationId}.snapshot`,
        extractionMethod: "ROLLBACK_SNAPSHOT",
        overallConfidence: 1.0,
        extractedRouteCount: extractedRoutes.length,
        extractionWarnings: [],
        extractionErrors: [],
        parsedAt: now,
        parsedBy: adminUid,
      },
      extractedRoutes,
      matchingResults,
      proposedRoutes: [],
      notes: `Rollback draft from ${srcSnap.publicationId} (${sourceSnapshotId}): ${reason}`,
      createdAt: now,
      updatedAt: now,
      createdBy: adminUid,
      createdByName: adminName,
      updatedBy: adminUid,
    };

    tx.set(db.collection("annual_allocations").doc(newAllocationId), payload);
    return payload;
  });

  return { success: true, allocation: created };
}

/**
 * Read-only reconciliation comparing live Firestore & RTDB against the latest
 * successful `PUBLISHED` snapshot (or reporting `RECOVERY_REQUIRED` publications).
 */
async function processRunOperationalReconciliation(db, data, adminContext, options = {}) {
  const rtdb = options.rtdb || null;
  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";

  const pubsSnap = await db.collection("allocation_publications").get();
  const pubs = pubsSnap.docs.map((d) => ({ publicationId: d.id, ...(d.data() || {}) }));
  pubs.sort((a, b) => (b.publishedAt || b.startedAt || 0) - (a.publishedAt || a.startedAt || 0));

  const recoveryItems = pubs.filter((p) => p.publicationStatus === "RECOVERY_REQUIRED");
  const latestPub = pubs.find((p) => p.publicationStatus === "PUBLISHED") || null;

  if (!latestPub) {
    return {
      success: true,
      report: {
        reportId: `RECON-${now}`,
        reconciledAt: now,
        reconciledBy: adminUid,
        publicationId: null,
        snapshotId: null,
        consistencyStatus: recoveryItems.length > 0 ? "RECOVERY_REQUIRED" : "UNKNOWN",
        totalChecks: 0,
        passedChecks: 0,
        errorCount: recoveryItems.length,
        warningCount: 0,
        recoveryRequiredCount: recoveryItems.length,
        findings: recoveryItems.map((p) => ({
          entityType: "PUBLICATION",
          entityId: p.publicationId,
          status: "RECOVERY_REQUIRED",
          severity: "ERROR",
          expectedValue: "PUBLISHED",
          actualValue: p.publicationStatus,
          explanation: `Publication '${p.publicationId}' failed at stage '${p.failedStage}': ${p.lastError || "incomplete"}`,
          suggestedResolution: "Resume publication via M8 retry recovery.",
          detectedAt: now,
        })),
      },
    };
  }

  const snapDoc = await db.collection("allocation_snapshots").doc(latestPub.snapshotId).get();
  if (!snapDoc.exists) {
    throw new Error(`Snapshot '${latestPub.snapshotId}' for latest publication '${latestPub.publicationId}' is missing.`);
  }
  const snapshot = snapDoc.data() || {};
  const expectedRoutes = Array.isArray(snapshot.routes) ? snapshot.routes : [];

  const [routesSnap, busesSnap, usersSnap, stopsSnap] = await Promise.all([
    db.collection("routes").get(),
    db.collection("buses").get(),
    db.collection("users").where("role", "==", "DRIVER").get(),
    db.collection("stops").get(),
  ]);
  const liveRoutes = new Map(routesSnap.docs.map((d) => [d.id, d.data() || {}]));
  const liveBuses = new Map(busesSnap.docs.map((d) => [d.id, d.data() || {}]));
  const liveDrivers = new Map(usersSnap.docs.map((d) => [d.id, d.data() || {}]));
  const liveStops = new Map(stopsSnap.docs.map((d) => [d.id, d.data() || {}]));

  const findings = [];
  let totalChecks = 0;
  let passedChecks = 0;

  for (const p of recoveryItems) {
    findings.push({
      entityType: "PUBLICATION",
      entityId: p.publicationId,
      status: "RECOVERY_REQUIRED",
      severity: "ERROR",
      expectedValue: "PUBLISHED",
      actualValue: p.publicationStatus,
      explanation: `Incomplete publication '${p.publicationId}' at stage '${p.failedStage}'.`,
      suggestedResolution: "Resume or resolve incomplete publication.",
      detectedAt: now,
    });
  }

  for (const exp of expectedRoutes) {
    // 1. Firestore Route check
    totalChecks++;
    const lr = liveRoutes.get(exp.routeId);
    if (!lr) {
      findings.push({
        entityType: "ROUTE",
        entityId: exp.routeId,
        status: "MISSING_RECORD",
        severity: "ERROR",
        expectedValue: exp.name,
        actualValue: null,
        explanation: `Published route '${exp.routeId}' is missing from Firestore routes.`,
        suggestedResolution: "Restore route from published snapshot via controlled repair.",
        detectedAt: now,
      });
    } else if (lr.busId !== exp.busId || (lr.stops || []).length !== (exp.stops || []).length) {
      findings.push({
        entityType: "ROUTE",
        entityId: exp.routeId,
        status: "INCONSISTENT",
        severity: "ERROR",
        expectedValue: `bus=${exp.busId}, stops=${(exp.stops || []).length}`,
        actualValue: `bus=${lr.busId}, stops=${(lr.stops || []).length}`,
        explanation: `Firestore route '${exp.routeId}' differs from published snapshot.`,
        suggestedResolution: "Repair Firestore route from snapshot.",
        detectedAt: now,
      });
    } else {
      passedChecks++;
    }

    // 2. Firestore Bus check
    if (exp.busId) {
      totalChecks++;
      const lb = liveBuses.get(exp.busId);
      if (!lb || lb.driverId !== exp.driverId || lb.routeId !== exp.routeId) {
        findings.push({
          entityType: "BUS",
          entityId: exp.busId,
          status: !lb ? "MISSING_RECORD" : "INCONSISTENT",
          severity: "ERROR",
          expectedValue: `driver=${exp.driverId}, route=${exp.routeId}`,
          actualValue: lb ? `driver=${lb.driverId}, route=${lb.routeId}` : null,
          explanation: `Firestore bus '${exp.busId}' assignment differs from published snapshot.`,
          suggestedResolution: "Repair bus assignment from snapshot.",
          detectedAt: now,
        });
      } else {
        passedChecks++;
      }
    }

    // 3. Firestore Driver check
    if (exp.driverId) {
      totalChecks++;
      const ld = liveDrivers.get(exp.driverId);
      if (!ld || ld.assignedBusId !== exp.busId) {
        findings.push({
          entityType: "DRIVER",
          entityId: exp.driverId,
          status: !ld ? "MISSING_RECORD" : "INCONSISTENT",
          severity: "ERROR",
          expectedValue: `assignedBusId=${exp.busId}`,
          actualValue: ld ? `assignedBusId=${ld.assignedBusId}` : null,
          explanation: `Driver '${exp.driverId}' assignedBusId differs from published snapshot.`,
          suggestedResolution: "Repair driver assignedBusId from snapshot.",
          detectedAt: now,
        });
      } else {
        passedChecks++;
      }
    }

    // 4. Canonical Stop Master & route stop reference checks
    const liveRouteStops = Array.isArray(lr?.stops) ? lr.stops : [];
    for (const expStop of exp.stops || []) {
      totalChecks++;
      const mId = expStop.masterStopId ? String(expStop.masterStopId).trim() : "";
      if (!mId) {
        findings.push({
          entityType: "STOP_MASTER",
          entityId: expStop.stopId || expStop.name,
          routeId: exp.routeId,
          routeName: exp.name,
          stopId: expStop.stopId || null,
          stopName: expStop.name || null,
          masterStopId: null,
          manualMasterFixRequired: true,
          status: "MISSING_RECORD",
          severity: "ERROR",
          expectedValue: "Valid masterStopId",
          actualValue: null,
          explanation: `Snapshot stop '${expStop.name}' on route '${exp.routeId}' has no masterStopId.`,
          suggestedResolution: "Assign a canonical Stop Master record in Routes & Stops.",
          detectedAt: now,
        });
        continue;
      }

      const ms = liveStops.get(mId);
      if (!ms) {
        findings.push({
          entityType: "STOP_MASTER",
          entityId: mId,
          routeId: exp.routeId,
          routeName: exp.name,
          stopId: expStop.stopId || null,
          stopName: expStop.name || null,
          masterStopId: mId,
          manualMasterFixRequired: true,
          status: "MISSING_RECORD",
          severity: "ERROR",
          expectedValue: `${expStop.name} (${mId})`,
          actualValue: null,
          explanation: `Canonical Stop Master record '${mId}' referenced by route '${exp.routeId}' is missing.`,
          suggestedResolution: "Restore or recreate the stop manually in Permanent Stop Master (M2).",
          detectedAt: now,
        });
        continue;
      }

      if (ms.active === false) {
        findings.push({
          entityType: "STOP_MASTER",
          entityId: mId,
          routeId: exp.routeId,
          routeName: exp.name,
          stopId: expStop.stopId || null,
          stopName: ms.name || expStop.name || null,
          masterStopId: mId,
          manualMasterFixRequired: true,
          status: "INCONSISTENT",
          severity: "ERROR",
          expectedValue: "active=true",
          actualValue: "active=false",
          explanation: `Canonical Stop Master '${mId}' (${ms.name}) referenced by route '${exp.routeId}' is INACTIVE.`,
          suggestedResolution: "Reactivate the stop or update the route in Stop Master / Annual Allocation.",
          detectedAt: now,
        });
        continue;
      }

      const coordCheck = hasValidLatLngBounds(ms);
      if (coordCheck.missing || coordCheck.invalid) {
        findings.push({
          entityType: "STOP_MASTER",
          entityId: mId,
          routeId: exp.routeId,
          routeName: exp.name,
          stopId: expStop.stopId || null,
          stopName: ms.name || expStop.name || null,
          masterStopId: mId,
          manualMasterFixRequired: true,
          status: "INCONSISTENT",
          severity: "ERROR",
          expectedValue: "Valid non-zero lat/lng",
          actualValue: `(${ms.latitude}, ${ms.longitude})`,
          explanation: `Canonical Stop Master '${mId}' has ${coordCheck.invalid ? "INVALID" : "MISSING"} coordinates.`,
          suggestedResolution: "Set valid coordinates in Permanent Stop Master (M2).",
          detectedAt: now,
        });
        continue;
      }

      // Check live route's stop reference matches snapshot masterStopId
      if (lr) {
        const matchingLiveStop = liveRouteStops.find(
          (ls) => ls.stopId === expStop.stopId || ls.order === expStop.order
        );
        if (!matchingLiveStop || matchingLiveStop.masterStopId !== mId) {
          findings.push({
            entityType: "ROUTE_STOP_REF",
            entityId: expStop.stopId || `${exp.routeId}#${expStop.order}`,
            routeId: exp.routeId,
            routeName: exp.name,
            stopId: expStop.stopId || null,
            stopName: expStop.name || null,
            masterStopId: mId,
            manualMasterFixRequired: false,
            status: "INCONSISTENT",
            severity: "ERROR",
            expectedValue: `masterStopId=${mId}`,
            actualValue: matchingLiveStop ? `masterStopId=${matchingLiveStop.masterStopId || "none"}` : "missing",
            explanation: `Live route '${exp.routeId}' stop '${expStop.name}' references incorrect or missing masterStopId.`,
            suggestedResolution: "Apply controlled operational repair to restore route stop reference from snapshot.",
            detectedAt: now,
          });
          continue;
        }
      }

      passedChecks++;
    }

    // 5. RTDB bus_operators check
    if (rtdb && exp.busId) {
      totalChecks++;
      const opVal = (await rtdb.ref(`bus_operators/${exp.busId}`).once("value")).val();
      if (!opVal || opVal.permanentDriverUid !== exp.driverId) {
        findings.push({
          entityType: "RTDB_BUS_OPERATOR",
          entityId: exp.busId,
          status: !opVal ? "MISSING_RECORD" : "INCONSISTENT",
          severity: "ERROR",
          expectedValue: `permanentDriverUid=${exp.driverId}`,
          actualValue: opVal ? `permanentDriverUid=${opVal.permanentDriverUid}` : null,
          explanation: `RTDB bus_operators/${exp.busId} permanentDriverUid differs from snapshot.`,
          suggestedResolution: "Repair RTDB bus_operators permanentDriverUid (preserving temporary assignment).",
          detectedAt: now,
        });
      } else {
        passedChecks++;
      }
    }
  }

  // 5. RTDB operational_state/annual_publication marker check
  if (rtdb) {
    totalChecks++;
    const marker = (await rtdb.ref("operational_state/annual_publication").once("value")).val();
    if (!marker || marker.publicationId !== latestPub.publicationId) {
      findings.push({
        entityType: "RTDB_PUBLICATION_MARKER",
        entityId: "operational_state/annual_publication",
        status: !marker ? "MISSING_RECORD" : "VERSION_MISMATCH",
        severity: "ERROR",
        expectedValue: latestPub.publicationId,
        actualValue: marker ? marker.publicationId : null,
        explanation: "RTDB /operational_state/annual_publication marker does not match latest PUBLISHED record.",
        suggestedResolution: "Repair RTDB publication marker from latest publication.",
        detectedAt: now,
      });
    } else {
      passedChecks++;
    }
  }

  const errorCount = findings.filter((f) => f.severity === "ERROR").length;
  const warningCount = findings.filter((f) => f.severity === "WARNING").length;
  const consistencyStatus =
    recoveryItems.length > 0
      ? "RECOVERY_REQUIRED"
      : errorCount > 0
        ? "INCONSISTENT"
        : "CONSISTENT";

  const report = {
    reportId: `RECON-${now}`,
    reconciledAt: now,
    reconciledBy: adminUid,
    publicationId: latestPub.publicationId,
    snapshotId: latestPub.snapshotId,
    allocationId: latestPub.allocationId,
    allocationVersion: latestPub.allocationVersion,
    consistencyStatus,
    totalChecks,
    passedChecks,
    errorCount,
    warningCount,
    recoveryRequiredCount: recoveryItems.length,
    findings,
  };

  await db.collection("reconciliation_reports").doc(report.reportId).set(report);
  return { success: true, report };
}

/**
 * Controlled operational repair from the latest valid PUBLISHED snapshot.
 * Acquires publication lock + fencing token and preserves active temporary assignments.
 */
async function processRepairOperationalMismatch(db, data, adminContext, options = {}) {
  const publicationId = data && data.publicationId ? String(data.publicationId).trim() : "";
  const reason = data && data.reason ? String(data.reason).trim() : "Admin reconciliation repair";
  const rtdb = options.rtdb || null;
  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";

  if (!publicationId) throw new Error("publicationId is required.");

  const pubSnap = await db.collection("allocation_publications").doc(publicationId).get();
  if (!pubSnap.exists) {
    const err = new Error(`Publication '${publicationId}' not found.`);
    err.code = "not-found";
    throw err;
  }
  const pub = pubSnap.data() || {};
  if (pub.publicationStatus !== "PUBLISHED") {
    const err = new Error(`Only PUBLISHED snapshots can be used for repair (status=${pub.publicationStatus}).`);
    err.code = "failed-precondition";
    throw err;
  }

  const snapDoc = await db.collection("allocation_snapshots").doc(pub.snapshotId).get();
  if (!snapDoc.exists) throw new Error("Published snapshot missing.");
  const snapshot = snapDoc.data() || {};

  const lock = await acquirePublicationLock(db, {
    allocationId: pub.allocationId,
    allocationVersion: pub.allocationVersion,
    uid: adminUid,
    name: adminName,
    now,
  });

  try {
    await verifyFencingToken(db, lock.fencingToken, Date.now());
    const batch = db.batch();
    for (const r of snapshot.routes || []) {
      batch.set(
        db.collection("routes").doc(r.routeId),
        {
          routeId: r.routeId,
          name: r.name,
          busId: r.busId,
          active: true,
          stops: r.stops || [],
          publishedAllocationId: pub.allocationId,
        },
        { merge: true }
      );
      if (r.busId) {
        batch.set(
          db.collection("buses").doc(r.busId),
          {
            busId: r.busId,
            routeId: r.routeId,
            driverId: r.driverId,
            driverName: r.driverName || "",
            assignmentEpoch: now,
          },
          { merge: true }
        );
      }
      if (r.driverId) {
        batch.set(
          db.collection("users").doc(r.driverId),
          {
            assignedBusId: r.busId,
            assignedRouteId: r.routeId,
          },
          { merge: true }
        );
      }
    }
    const repairId = `REPAIR-${now}`;
    batch.set(db.collection("reconciliation_repairs").doc(repairId), {
      repairId,
      publicationId,
      snapshotId: pub.snapshotId,
      fencingToken: lock.fencingToken,
      reason,
      repairedBy: adminUid,
      repairedByName: adminName,
      repairedAt: now,
    });
    await batch.commit();

    if (rtdb) {
      await verifyFencingToken(db, lock.fencingToken, Date.now());
      for (const r of snapshot.routes || []) {
        if (r.busId) {
          // Update ONLY permanentDriverUid & operatorEpoch, preserving hasTemporary/temporaryDriverUid/startAt/endAt
          await rtdb.ref(`bus_operators/${r.busId}`).update({
            busId: r.busId,
            permanentDriverUid: r.driverId || null,
            operatorEpoch: now,
          });
        }
        if (r.driverId) {
          await rtdb.ref(`users/${r.driverId}`).update({
            role: "DRIVER",
            active: true,
            assignedBusId: r.busId || null,
          });
        }
      }
      await rtdb.ref("operational_state/annual_publication").set({
        academicYear: pub.academicYear,
        allocationId: pub.allocationId,
        allocationVersion: pub.allocationVersion,
        publicationId,
        fencingToken: lock.fencingToken,
        publishedAt: pub.publishedAt || now,
      });
    }

    await releasePublicationLock(db, lock.fencingToken, "RELEASED");
    return { success: true, repairId, fencingToken: lock.fencingToken };
  } catch (err) {
    await releasePublicationLock(db, lock.fencingToken, "RELEASED").catch(() => {});
    throw err;
  }
}

module.exports = {
  compareAllocationSnapshots,
  processCreateRollbackDraft,
  processRunOperationalReconciliation,
  processRepairOperationalMismatch,
};
