/**
 * M8 — Admin Approval, Locking, Fencing & Recoverable Publication Engine
 *
 * Implements:
 * - Phase B: Publication Readiness Check (`evaluatePublicationReadiness`)
 * - Phase C: Explicit Admin Approval (`processApproveAnnualAllocation`)
 * - Phase D: Transactional Publication Lock & Monotonic Fencing (`acquirePublicationLock`, `verifyFencingToken`, `releasePublicationLock`)
 * - Phase E/F/G: Idempotent, Recoverable Firestore + RTDB Publication & Immutable Snapshots (`processPublishAnnualAllocation`)
 */

const { evaluateAllocationValidation, hasValidLatLngBounds } = require("./validationEngine");

const LOCK_DOC_ID = "ANNUAL_ALLOCATION_LOCK";
const DEFAULT_LOCK_TTL_MS = 60 * 1000;

async function evaluatePublicationReadiness(db, allocationId) {
  const cleanId = String(allocationId || "").trim();
  if (!cleanId) throw new Error("allocationId is required.");

  const allocSnap = await db.collection("annual_allocations").doc(cleanId).get();
  if (!allocSnap.exists) {
    const err = new Error(`Allocation '${cleanId}' not found.`);
    err.code = "not-found";
    throw err;
  }
  const alloc = allocSnap.data() || {};

  const blockers = [];
  const warnings = [];

  if (!alloc.academicYear) blockers.push("Academic year is missing.");
  if (!alloc.effectiveFrom) blockers.push("Effective start date is missing.");
  if (alloc.effectiveTo && alloc.effectiveTo < alloc.effectiveFrom) {
    blockers.push("Effective end date is earlier than start date.");
  }
  if (!alloc.sourceDocument) blockers.push("Source document metadata is missing.");
  if (["PUBLISHED", "SUPERSEDED", "ARCHIVED"].includes(alloc.status)) {
    blockers.push(`Allocation has status '${alloc.status}' and cannot be published again.`);
  }

  const extractedRoutes = Array.isArray(alloc.extractedRoutes) ? alloc.extractedRoutes : [];
  const matchingResults = Array.isArray(alloc.matchingResults) ? alloc.matchingResults : [];
  if (extractedRoutes.length === 0) {
    blockers.push("At least one extracted/proposed route is required.");
  }
  if (matchingResults.length === 0) {
    blockers.push("M5 entity matching has not been run.");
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

  // Check M6 validation report presence & staleness
  const report = alloc.validationReport;
  if (!report) {
    blockers.push("M6 validation has not been executed.");
  } else {
    if (report.isStale) {
      blockers.push("M6 validation report is stale; re-run validation before approval.");
    }
    const curDocVer = alloc.sourceDocument?.documentVersion || 1;
    if (report.sourceDocumentVersion !== curDocVer) {
      blockers.push("Validation report does not match the current source document version.");
    }
    if ((report.errorCount || 0) > 0) {
      blockers.push(`${report.errorCount} unresolved validation ERROR(s) remain.`);
    }
  }

  // Run fresh live master-check (read-only) to catch any deactivated driver/bus/stop since last validation
  const freshCheck = evaluateAllocationValidation({
    allocation: alloc,
    drivers,
    buses,
    masterStops,
    liveRoutes,
  });
  if (freshCheck.errorCount > 0) {
    for (const f of freshCheck.findings.filter((x) => x.severity === "ERROR")) {
      if (!blockers.includes(f.explanation)) blockers.push(f.explanation);
    }
  }

  // Warnings from stored report (check whether unreviewed)
  const storedFindings = Array.isArray(report?.findings) ? report.findings : [];
  const unreviewedWarnings = storedFindings.filter(
    (f) => f.severity === "WARNING" && !f.resolved
  );
  for (const w of unreviewedWarnings) {
    warnings.push(w.explanation);
  }

  let status = "READY_FOR_APPROVAL";
  if (blockers.length > 0) {
    status = ["PUBLISHED", "SUPERSEDED", "ARCHIVED"].includes(alloc.status)
      ? "BLOCKED"
      : "NOT_READY";
  } else if (warnings.length > 0) {
    status = "READY_WITH_WARNINGS";
  }

  return {
    allocationId: cleanId,
    academicYear: alloc.academicYear,
    allocationVersion: alloc.version,
    status,
    blockers,
    warnings,
    summary: {
      routeCount: matchingResults.length,
      driverCount: new Set(
        matchingResults
          .map((r) => r.driverDecision?.selectedDriverId || r.driverMatch?.matchedDriverId)
          .filter(Boolean)
      ).size,
      busCount: new Set(
        matchingResults
          .map((r) => r.busDecision?.selectedBusId || r.busMatch?.matchedBusId)
          .filter(Boolean)
      ).size,
      stopCount: matchingResults.reduce((acc, r) => acc + (r.stopMatches?.length || 0), 0),
      validationRunId: report?.validationRunId || null,
      sourceDocumentVersion: alloc.sourceDocument?.documentVersion || 1,
    },
  };
}

async function processApproveAnnualAllocation(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const expectedVersion = Number(data && data.expectedVersion);
  const confirmed = Boolean(data && data.confirmed);
  const warningsAcknowledged = Boolean(data && data.warningsAcknowledged);

  if (!allocationId) throw new Error("allocationId is required.");
  if (!confirmed) {
    throw new Error("Explicit administrator confirmation is required to approve an allocation.");
  }

  const readiness = await evaluatePublicationReadiness(db, allocationId);
  if (readiness.status === "NOT_READY" || readiness.status === "BLOCKED") {
    const err = new Error(`Allocation is ${readiness.status}: ${readiness.blockers[0] || "not ready"}`);
    err.code = "failed-precondition";
    throw err;
  }
  if (readiness.status === "READY_WITH_WARNINGS" && !warningsAcknowledged) {
    const err = new Error("Outstanding validation warnings must be explicitly acknowledged before approval.");
    err.code = "failed-precondition";
    throw err;
  }

  const now = Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";

  const approvalRecord = await db.runTransaction(async (tx) => {
    const ref = db.collection("annual_allocations").doc(allocationId);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      const err = new Error(`Allocation '${allocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }
    const cur = snap.data() || {};
    if (Number.isFinite(expectedVersion) && expectedVersion > 0 && cur.version !== expectedVersion) {
      const err = new Error(
        `Version mismatch: expected v${expectedVersion}, current is v${cur.version}.`
      );
      err.code = "failed-precondition";
      throw err;
    }
    if (cur.validationReport?.isStale) {
      const err = new Error("Validation report became stale; re-run validation before approval.");
      err.code = "failed-precondition";
      throw err;
    }
    if (cur.status === "APPROVED" && cur.approvalRecord?.validationRunId === cur.validationReport?.validationRunId) {
      const err = new Error("Allocation is already approved for this validation run.");
      err.code = "already-exists";
      throw err;
    }
    if (["PUBLISHED", "SUPERSEDED", "ARCHIVED"].includes(cur.status)) {
      const err = new Error(`Allocation has status '${cur.status}' and cannot be approved.`);
      err.code = "failed-precondition";
      throw err;
    }

    const record = {
      allocationId,
      approvedByUid: adminUid,
      approvedByName: adminName,
      approvedAt: now,
      allocationVersion: cur.version,
      validationRunId: cur.validationReport?.validationRunId || null,
      sourceDocumentVersion: cur.sourceDocument?.documentVersion || 1,
      summary: readiness.summary,
      warningsAcknowledged,
      warningCount: readiness.warnings.length,
      status: "APPROVED",
    };

    tx.update(ref, {
      status: "APPROVED",
      approvalRecord: record,
      updatedAt: now,
      updatedBy: adminUid,
    });
    return record;
  });

  return { success: true, allocationId, approvalRecord };
}

async function acquirePublicationLock(db, { allocationId, allocationVersion, uid, name, ttlMs = DEFAULT_LOCK_TTL_MS, now = Date.now() }) {
  return db.runTransaction(async (tx) => {
    const lockRef = db.collection("publication_locks").doc(LOCK_DOC_ID);
    const snap = await tx.get(lockRef);
    const cur = snap.exists ? snap.data() || {} : {};

    if (cur.lockStatus === "ACTIVE" && Number(cur.expiresAt) > now) {
      const err = new Error(
        `Publication lock is currently held by ${cur.lockOwnerName || cur.lockOwnerUid} (fencingToken=${cur.fencingToken}).`
      );
      err.code = "aborted";
      throw err;
    }

    const nextToken = (Number(cur.fencingToken) || 0) + 1;
    const lockData = {
      lockId: LOCK_DOC_ID,
      allocationId,
      allocationVersion,
      lockOwnerUid: uid,
      lockOwnerName: name,
      createdAt: now,
      expiresAt: now + ttlMs,
      lockStatus: "ACTIVE",
      fencingToken: nextToken,
    };

    tx.set(lockRef, lockData);
    return lockData;
  });
}

async function verifyFencingToken(db, expectedToken, now = Date.now()) {
  const snap = await db.collection("publication_locks").doc(LOCK_DOC_ID).get();
  if (!snap.exists) {
    const err = new Error("Publication lock missing.");
    err.code = "failed-precondition";
    throw err;
  }
  const cur = snap.data() || {};
  if (cur.lockStatus !== "ACTIVE" || Number(cur.fencingToken) !== Number(expectedToken)) {
    const err = new Error(
      `Stale or superseded fencing token (expected=${expectedToken}, current=${cur.fencingToken}, status=${cur.lockStatus}).`
    );
    err.code = "failed-precondition";
    throw err;
  }
  if (Number(cur.expiresAt) <= now) {
    const err = new Error("Publication lock expired during execution.");
    err.code = "deadline-exceeded";
    throw err;
  }
  return cur;
}

async function releasePublicationLock(db, expectedToken, finalStatus = "RELEASED") {
  await db.runTransaction(async (tx) => {
    const lockRef = db.collection("publication_locks").doc(LOCK_DOC_ID);
    const snap = await tx.get(lockRef);
    if (!snap.exists) return;
    const cur = snap.data() || {};
    if (Number(cur.fencingToken) === Number(expectedToken)) {
      tx.update(lockRef, { lockStatus: finalStatus, releasedAt: Date.now() });
    }
  });
}

/**
 * Recoverable, idempotent M8 publication workflow across Firestore & RTDB.
 * Accepts optional `rtdb`, `now`, and `injectFailureStage` (for emulator fault-injection tests).
 */
async function processPublishAnnualAllocation(db, data, adminContext, options = {}) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const publicationId = data && data.publicationId ? String(data.publicationId).trim() : `PUB-${allocationId}-${Date.now()}`;
  const rtdb = options.rtdb || null;
  const now = options.now || Date.now();
  const adminUid = (adminContext && adminContext.uid) || "admin";
  const adminName = (adminContext && adminContext.name) || "Administrator";

  if (!allocationId) throw new Error("allocationId is required.");

  const pubRef = db.collection("allocation_publications").doc(publicationId);
  const existingPubSnap = await pubRef.get();
  if (existingPubSnap.exists && (existingPubSnap.data() || {}).publicationStatus === "PUBLISHED") {
    return {
      success: true,
      idempotentReplay: true,
      publication: existingPubSnap.data(),
    };
  }

  const allocRef = db.collection("annual_allocations").doc(allocationId);
  const allocSnap = await allocRef.get();
  if (!allocSnap.exists) {
    const err = new Error(`Allocation '${allocationId}' not found.`);
    err.code = "not-found";
    throw err;
  }
  const alloc = allocSnap.data() || {};
  if (alloc.status !== "APPROVED" || !alloc.approvalRecord || alloc.approvalRecord.status !== "APPROVED") {
    const err = new Error("Allocation must be explicitly APPROVED before publication.");
    err.code = "failed-precondition";
    throw err;
  }

  // Acquire transactional lock with monotonic fencing token
  const lock = await acquirePublicationLock(db, {
    allocationId,
    allocationVersion: alloc.version,
    uid: adminUid,
    name: adminName,
    ttlMs: options.lockTtlMs || DEFAULT_LOCK_TTL_MS,
    now,
  });

  const existingPub = existingPubSnap.exists ? existingPubSnap.data() || {} : {};
  let firestorePublished = Boolean(existingPub.firestorePublished);
  let rtdbPublished = Boolean(existingPub.rtdbPublished);

  try {
    await verifyFencingToken(db, lock.fencingToken, Date.now());

    // Load master records to build snapshot + operational updates
    const [usersSnap, busesSnap, stopsSnap] = await Promise.all([
      db.collection("users").where("role", "==", "DRIVER").get(),
      db.collection("buses").get(),
      db.collection("stops").get(),
    ]);
    const driverMap = new Map(usersSnap.docs.map((d) => [d.id, d.data() || {}]));
    const busMap = new Map(busesSnap.docs.map((d) => [d.id, d.data() || {}]));
    const stopMap = new Map(stopsSnap.docs.map((d) => [d.id, d.data() || {}]));

    const matchingResults = Array.isArray(alloc.matchingResults) ? alloc.matchingResults : [];
    const snapshotRoutes = matchingResults.map((rm, rIdx) => {
      const driverId = rm.driverDecision?.selectedDriverId || rm.driverMatch?.matchedDriverId || null;
      const busId = rm.busDecision?.selectedBusId || rm.busMatch?.matchedBusId || null;
      const drv = driverId ? driverMap.get(driverId) || {} : {};
      const bus = busId ? busMap.get(busId) || {} : {};
      const routeId = rm.routeId || `ROUTE-${String(rIdx + 1).padStart(2, "0")}`;
      const stops = (rm.stopMatches || []).map((sm, sIdx) => {
        const masterId = sm.adminDecision?.selectedMasterStopId || sm.matchedMasterStopId || null;
        const ms = masterId ? stopMap.get(masterId) || {} : {};
        const ov = sm.draftCoordinateOverride;
        const lat = ov && !hasValidLatLngBounds({ latitude: ov.latitude, longitude: ov.longitude }).invalid
          ? Number(ov.latitude)
          : Number(ms.latitude) || 0;
        const lng = ov && !hasValidLatLngBounds({ latitude: ov.latitude, longitude: ov.longitude }).invalid
          ? Number(ov.longitude)
          : Number(ms.longitude) || 0;
        return {
          stopId: `${routeId}-STOP-${sIdx + 1}`,
          masterStopId: masterId,
          name: ms.name || sm.rawStopName,
          latitude: lat,
          longitude: lng,
          order: sm.order || sIdx + 1,
          active: true,
          visibleOnMap: lat !== 0 || lng !== 0,
        };
      });
      return {
        routeId,
        proposedRouteId: rm.proposedRouteId,
        name: rm.routeName,
        busId,
        driverId,
        driverName: drv.name || "",
        busNumber: bus.busNumber || busId || "",
        stops,
      };
    });

    // Record publication intent
    const snapshotId = `SNAP-${publicationId}`;
    await pubRef.set(
      {
        publicationId,
        academicYear: alloc.academicYear,
        allocationId,
        allocationVersion: alloc.version,
        fencingToken: lock.fencingToken,
        publicationStatus: firestorePublished ? "FIRESTORE_PUBLISHED" : "APPROVAL_VERIFIED",
        firestorePublished,
        rtdbPublished,
        snapshotId,
        approvedBy: alloc.approvalRecord.approvedByUid,
        approvedByName: alloc.approvalRecord.approvedByName,
        approvedAt: alloc.approvalRecord.approvedAt,
        startedAt: existingPub.startedAt || now,
        updatedAt: Date.now(),
      },
      { merge: true }
    );

    // Stage 1: Firestore Operational Update + Immutable Snapshot (if not already done)
    if (!firestorePublished) {
      await verifyFencingToken(db, lock.fencingToken, Date.now());
      await pubRef.update({ publicationStatus: "FIRESTORE_PUBLISHING", updatedAt: Date.now() });

      const snapRef = db.collection("allocation_snapshots").doc(snapshotId);
      const batch = db.batch();
      batch.set(snapRef, {
        snapshotId,
        publicationId,
        academicYear: alloc.academicYear,
        allocationId,
        allocationVersion: alloc.version,
        approvalRecord: alloc.approvalRecord,
        sourceDocument: alloc.sourceDocument || null,
        validationSummary: alloc.validationReport?.overview || null,
        routes: snapshotRoutes,
        createdAt: now,
      });

      for (const r of snapshotRoutes) {
        const routeRef = db.collection("routes").doc(r.routeId);
        batch.set(
          routeRef,
          {
            routeId: r.routeId,
            name: r.name,
            busId: r.busId,
            active: true,
            stops: r.stops,
            publishedAllocationId: allocationId,
            publishedAt: now,
          },
          { merge: true }
        );
        if (r.busId) {
          const curBus = busMap.get(r.busId) || {};
          batch.set(
            db.collection("buses").doc(r.busId),
            {
              busId: r.busId,
              routeId: r.routeId,
              driverId: r.driverId,
              driverName: r.driverName,
              assignmentVersion: (Number(curBus.assignmentVersion) || 0) + 1,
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

      await batch.commit();
      firestorePublished = true;
      await pubRef.update({
        publicationStatus: "FIRESTORE_PUBLISHED",
        firestorePublished: true,
        updatedAt: Date.now(),
      });
    }

    // Stage 2: RTDB Operational State Update (if not already done)
    if (!rtdbPublished) {
      await verifyFencingToken(db, lock.fencingToken, Date.now());
      await pubRef.update({ publicationStatus: "RTDB_PUBLISHING", updatedAt: Date.now() });

      if (options.injectFailureStage === "RTDB_PUBLISHING") {
        throw new Error("Simulated RTDB failure during publication.");
      }

      if (rtdb) {
        for (const r of snapshotRoutes) {
          if (r.busId) {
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
              name: r.driverName || "",
              assignedBusId: r.busId || null,
            });
          }
        }
        await rtdb.ref("operational_state/annual_publication").set({
          academicYear: alloc.academicYear,
          allocationId,
          allocationVersion: alloc.version,
          publicationId,
          fencingToken: lock.fencingToken,
          publishedAt: now,
        });
      }

      rtdbPublished = true;
      await pubRef.update({
        publicationStatus: "RTDB_PUBLISHED",
        rtdbPublished: true,
        updatedAt: Date.now(),
      });
    }

    // Stage 3: Final Verification
    await verifyFencingToken(db, lock.fencingToken, Date.now());
    await pubRef.update({ publicationStatus: "VERIFYING", updatedAt: Date.now() });

    if (options.injectFailureStage === "VERIFYING") {
      throw new Error("Simulated verification failure after RTDB write.");
    }

    if (rtdb) {
      const rtdbCheck = await rtdb.ref("operational_state/annual_publication").once("value");
      const val = rtdbCheck.val() || {};
      if (val.publicationId !== publicationId) {
        throw new Error("RTDB operational_state verification mismatch.");
      }
    }

    const publishedAt = Date.now();
    await pubRef.update({
      publicationStatus: "PUBLISHED",
      publishedAt,
      publicationResult: "SUCCESS",
      reconciliationStatus: "COMPLETED",
      updatedAt: publishedAt,
    });
    await allocRef.update({
      status: "PUBLISHED",
      publishedAt,
      updatedAt: publishedAt,
      updatedBy: adminUid,
    });

    const STABILIZATION_DAYS = 14;
    await db
      .collection("operating_schedule")
      .doc("stabilization_window")
      .set({
        enabled: true,
        allocationId: cleanId,
        academicYear: alloc.academicYear || "",
        startedAt: publishedAt,
        endsAt: publishedAt + STABILIZATION_DAYS * 24 * 60 * 60 * 1000,
        durationDays: STABILIZATION_DAYS,
        updatedAt: publishedAt,
        updatedBy: adminUid,
      });

    await releasePublicationLock(db, lock.fencingToken, "RELEASED");

    const finalPub = (await pubRef.get()).data();
    return { success: true, publication: finalPub };
  } catch (err) {
    await pubRef
      .set(
        {
          publicationStatus: firestorePublished ? "RECOVERY_REQUIRED" : "FAILED",
          firestorePublished,
          rtdbPublished,
          failedStage: !firestorePublished
            ? "FIRESTORE_PUBLISHING"
            : !rtdbPublished
              ? "RTDB_PUBLISHING"
              : "VERIFYING",
          lastError: err && err.message ? err.message : "Publication failed.",
          reconciliationStatus: "FAILED",
          updatedAt: Date.now(),
        },
        { merge: true }
      )
      .catch(() => {});
    await releasePublicationLock(db, lock.fencingToken, "RELEASED").catch(() => {});
    throw err;
  }
}

module.exports = {
  LOCK_DOC_ID,
  evaluatePublicationReadiness,
  processApproveAnnualAllocation,
  acquirePublicationLock,
  verifyFencingToken,
  releasePublicationLock,
  processPublishAnnualAllocation,
};
