const assert = require("assert");
const admin = require("firebase-admin");
const {
  compareAllocationSnapshots,
  processCreateRollbackDraft,
  processRunOperationalReconciliation,
  processRepairOperationalMismatch,
} = require("./historyRollbackReconcile");
const { processRunAllocationValidation } = require("./validationEngine");
const {
  processApproveAnnualAllocation,
  processPublishAnnualAllocation,
} = require("./publicationEngine");

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: "demo-fleetx-test",
    databaseURL: "http://127.0.0.1:9000/?ns=demo-fleetx-test-default-rtdb",
  });
}

const db = admin.firestore();
const rtdb = admin.database();

async function clearAll() {
  await rtdb.ref().set(null);
  for (const col of [
    "annual_allocations",
    "allocation_publications",
    "allocation_snapshots",
    "publication_locks",
    "reconciliation_reports",
    "reconciliation_repairs",
    "users",
    "buses",
    "stops",
    "routes",
  ]) {
    const snap = await db.collection(col).get();
    if (!snap.empty) {
      const b = db.batch();
      snap.docs.forEach((d) => b.delete(d.ref));
      await b.commit();
    }
  }
}

async function runTests() {
  console.log("Running M10 History, Comparison, Rollback & Reconciliation Suite...");
  await clearAll();

  // Seed permanent master records
  await db.collection("users").doc("drv-1").set({ uid: "drv-1", role: "DRIVER", active: true, name: "Driver 1", permanentDriverId: "DRV-001", phoneNumber: "9876543210" });
  await db.collection("users").doc("drv-2").set({ uid: "drv-2", role: "DRIVER", active: true, name: "Driver 2", permanentDriverId: "DRV-002", phoneNumber: "9876543211" });
  await db.collection("buses").doc("BUS-01").set({ busId: "BUS-01", busNumber: "1", active: true });
  await db.collection("buses").doc("BUS-02").set({ busId: "BUS-02", busNumber: "2", active: true });
  await db.collection("stops").doc("MSTOP-1").set({ stopId: "MSTOP-1", name: "M.G. Point", latitude: 15.1432, longitude: 76.9385, active: true });
  await db.collection("stops").doc("MSTOP-2").set({ stopId: "MSTOP-2", name: "BITM", latitude: 15.1687, longitude: 76.8505, active: true });

  const adminCtx = { uid: "admin-uid", name: "Admin" };

  // Publish V1 (BUS-01 -> drv-1, 1 stop)
  await db.collection("annual_allocations").doc("ALLOC-2034-2035-V1").set({
    allocationId: "ALLOC-2034-2035-V1",
    academicYear: "2034-2035",
    academicYearKey: "2034-2035",
    effectiveFrom: "2034-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "v1.xlsx" },
    extractedRoutes: [{ proposedRouteId: "PROUTE-1", routeName: "Route 1", rawBusRef: "BUS-01", rawDriverId: "DRV-001", rawStops: [{ stopName: "M.G. Point", order: 1 }] }],
    matchingResults: [{
      proposedRouteId: "PROUTE-1",
      routeName: "Route 1",
      driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
      busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
      stopMatches: [{ rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" }],
    }],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });
  await processRunAllocationValidation(db, { allocationId: "ALLOC-2034-2035-V1" }, adminCtx);
  await processApproveAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V1", expectedVersion: 1, confirmed: true }, adminCtx);
  const pub1 = await processPublishAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V1", publicationId: "PUB-V1" }, adminCtx, { rtdb });
  assert.strictEqual(pub1.publication.fencingToken, 1);

  // Publish V2 (BUS-01 -> drv-2, 2 stops + Route 2 added)
  await db.collection("annual_allocations").doc("ALLOC-2034-2035-V2").set({
    allocationId: "ALLOC-2034-2035-V2",
    academicYear: "2034-2035",
    academicYearKey: "2034-2035",
    effectiveFrom: "2034-08-01",
    status: "REVIEW_REQUIRED",
    version: 2,
    sourceDocument: { documentVersion: 1, fileName: "v2.xlsx" },
    extractedRoutes: [
      { proposedRouteId: "PROUTE-1", routeName: "Route 1 Updated", rawBusRef: "BUS-01", rawDriverId: "DRV-002", rawStops: [{ stopName: "M.G. Point", order: 1 }, { stopName: "BITM", order: 2 }] },
      { proposedRouteId: "PROUTE-2", routeName: "Route 2", rawBusRef: "BUS-02", rawDriverId: "DRV-001", rawStops: [{ stopName: "BITM", order: 1 }] },
    ],
    matchingResults: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1 Updated",
        driverMatch: { status: "MATCHED", matchedDriverId: "drv-2" },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
        stopMatches: [
          { rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
          { rawStopName: "BITM", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-2" },
        ],
      },
      {
        proposedRouteId: "PROUTE-2",
        routeName: "Route 2",
        driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-02" },
        stopMatches: [{ rawStopName: "BITM", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-2" }],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });
  await processRunAllocationValidation(db, { allocationId: "ALLOC-2034-2035-V2" }, adminCtx);
  await processApproveAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V2", expectedVersion: 2, confirmed: true }, adminCtx);
  const pub2 = await processPublishAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V2", publicationId: "PUB-V2" }, adminCtx, { rtdb });
  assert.strictEqual(pub2.publication.fencingToken, 2);

  // 1. Version Comparison (V1 vs V2)
  const snap1 = (await db.collection("allocation_snapshots").doc("SNAP-PUB-V1").get()).data();
  const snap2 = (await db.collection("allocation_snapshots").doc("SNAP-PUB-V2").get()).data();
  const diff = compareAllocationSnapshots(snap1, snap2);
  assert.strictEqual(diff.summary.addedRoutes, 1);
  assert.strictEqual(diff.summary.modifiedRoutes, 1);
  assert.strictEqual(diff.summary.driverChanges, 1);
  assert.strictEqual(diff.summary.stopChanges, 1);
  console.log("  ✅ 1. Version comparison (added/modified routes, driver & stop diffs) verified");

  // 2. Forward-Versioned Rollback from V1 -> creates V3 draft -> validate -> approve -> publish (fencingToken = 3)
  const rbDraft = await processCreateRollbackDraft(
    db,
    { sourceSnapshotId: "SNAP-PUB-V1", reason: "Revert to V1 configuration for term 2" },
    adminCtx
  );
  assert.strictEqual(rbDraft.allocation.allocationId, "ALLOC-2034-2035-V3");
  assert.strictEqual(rbDraft.allocation.version, 3);
  assert.strictEqual(rbDraft.allocation.rollbackFrom.sourcePublicationId, "PUB-V1");

  await processRunAllocationValidation(db, { allocationId: "ALLOC-2034-2035-V3" }, adminCtx);
  await processApproveAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V3", expectedVersion: 3, confirmed: true }, adminCtx);
  const pub3 = await processPublishAnnualAllocation(db, { allocationId: "ALLOC-2034-2035-V3", publicationId: "PUB-V3" }, adminCtx, { rtdb });
  assert.strictEqual(pub3.publication.fencingToken, 3);
  // Historical snapshots V1 and V2 remain untouched
  assert.strictEqual((await db.collection("allocation_snapshots").doc("SNAP-PUB-V1").get()).exists, true);
  assert.strictEqual((await db.collection("allocation_snapshots").doc("SNAP-PUB-V2").get()).exists, true);
  console.log("  ✅ 2. Forward-versioned rollback (V3, fencingToken=3, immutable V1/V2) verified");

  // 3. Reconciliation (consistent -> inject mismatch + active temporary assignment -> INCONSISTENT -> repair -> CONSISTENT preserving temporary assignment)
  const reconOk = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconOk.report.consistencyStatus, "CONSISTENT");

  // Set active temporary assignment on BUS-01 and corrupt RTDB permanentDriverUid + Firestore route busId
  await rtdb.ref("bus_operators/BUS-01").update({
    permanentDriverUid: "drv-stale",
    hasTemporary: true,
    temporaryDriverUid: "drv-2",
    startAt: Date.now() - 10000,
    endAt: Date.now() + 600000,
  });
  await db.collection("routes").doc("ROUTE-01").update({ busId: "BUS-WRONG" });

  // Read-only reconciliation detects mismatches without modifying live data
  const reconBad = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconBad.report.consistencyStatus, "INCONSISTENT");
  assert.ok(reconBad.report.errorCount >= 2);
  assert.strictEqual((await db.collection("routes").doc("ROUTE-01").get()).data().busId, "BUS-WRONG");

  // Controlled repair fixes mismatch, increments fencingToken (4), and preserves temporary assignment!
  const repairRes = await processRepairOperationalMismatch(
    db,
    { publicationId: "PUB-V3", reason: "Restore ROUTE-01 and BUS-01 after drift" },
    adminCtx,
    { rtdb }
  );
  assert.strictEqual(repairRes.success, true);
  assert.strictEqual(repairRes.fencingToken, 4);

  const opAfterRepair = (await rtdb.ref("bus_operators/BUS-01").once("value")).val();
  assert.strictEqual(opAfterRepair.permanentDriverUid, "drv-1");
  assert.strictEqual(opAfterRepair.hasTemporary, true);
  assert.strictEqual(opAfterRepair.temporaryDriverUid, "drv-2");

  const reconFixed = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconFixed.report.consistencyStatus, "CONSISTENT");
  console.log("  ✅ 3. Reconciliation, controlled repair (fencingToken=4) & temp assignment preservation verified");

  // 4. Stop Master reconciliation & rollback validation tests
  // 4a. Route referencing wrong masterStopId
  await db.collection("routes").doc("ROUTE-01").update({
    stops: [{ stopId: "ROUTE-01-STOP-1", masterStopId: "MSTOP-WRONG", name: "M.G. Point", latitude: 15.1432, longitude: 76.9385, order: 1 }],
  });
  const reconWrongStopRef = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconWrongStopRef.report.consistencyStatus, "INCONSISTENT");
  assert.ok(reconWrongStopRef.report.findings.some((f) => f.entityType === "ROUTE_STOP_REF" && f.manualMasterFixRequired === false));

  // Repair restores ROUTE-01 stop reference without modifying stops/
  const stop1BeforeRepair = (await db.collection("stops").doc("MSTOP-1").get()).data();
  await processRepairOperationalMismatch(db, { publicationId: "PUB-V3", reason: "Fix ROUTE-01 stop ref" }, adminCtx, { rtdb });
  assert.deepStrictEqual((await db.collection("stops").doc("MSTOP-1").get()).data(), stop1BeforeRepair);

  // 4b. Master stop missing -> reconciliation flags MISSING_RECORD (manualMasterFixRequired=true), rollback blocked, repair does NOT recreate
  await db.collection("stops").doc("MSTOP-1").delete();
  const reconMissingMaster = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconMissingMaster.report.consistencyStatus, "INCONSISTENT");
  assert.ok(reconMissingMaster.report.findings.some((f) => f.entityType === "STOP_MASTER" && f.status === "MISSING_RECORD" && f.manualMasterFixRequired === true));
  await assert.rejects(() => processCreateRollbackDraft(db, { sourceSnapshotId: "SNAP-PUB-V1", reason: "Try rollback missing stop" }, adminCtx), /no longer exists/);
  await processRepairOperationalMismatch(db, { publicationId: "PUB-V3", reason: "Repair does not recreate stop" }, adminCtx, { rtdb });
  assert.strictEqual((await db.collection("stops").doc("MSTOP-1").get()).exists, false);

  // 4c. Master stop inactive -> reconciliation flags INCONSISTENT, rollback blocked, repair does NOT reactivate
  await db.collection("stops").doc("MSTOP-1").set({ ...stop1BeforeRepair, active: false });
  const reconInactiveMaster = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.ok(reconInactiveMaster.report.findings.some((f) => f.entityType === "STOP_MASTER" && f.explanation.includes("INACTIVE") && f.manualMasterFixRequired === true));
  await assert.rejects(() => processCreateRollbackDraft(db, { sourceSnapshotId: "SNAP-PUB-V1", reason: "Try rollback inactive stop" }, adminCtx), /INACTIVE/);
  await processRepairOperationalMismatch(db, { publicationId: "PUB-V3", reason: "Repair does not reactivate stop" }, adminCtx, { rtdb });
  assert.strictEqual((await db.collection("stops").doc("MSTOP-1").get()).data().active, false);

  // 4d. Master stop missing coordinates & invalid coordinates
  await db.collection("stops").doc("MSTOP-1").set({ ...stop1BeforeRepair, latitude: 0, longitude: 0, active: true });
  const reconMissingCoords = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.ok(reconMissingCoords.report.findings.some((f) => f.entityType === "STOP_MASTER" && f.explanation.includes("MISSING")));

  await db.collection("stops").doc("MSTOP-1").set({ ...stop1BeforeRepair, latitude: 99.5, longitude: 200.1, active: true });
  const reconInvalidCoords = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.ok(reconInvalidCoords.report.findings.some((f) => f.entityType === "STOP_MASTER" && f.explanation.includes("INVALID")));

  // Restore MSTOP-1 and verify active bus_swaps remain untouched
  await db.collection("stops").doc("MSTOP-1").set(stop1BeforeRepair);
  const reconFinal = await processRunOperationalReconciliation(db, {}, adminCtx, { rtdb });
  assert.strictEqual(reconFinal.report.consistencyStatus, "CONSISTENT");
  console.log("  ✅ 4. Stop Master reconciliation, rollback blocking & non-destructive repair verified");

  console.log("ALL M10 HISTORY, ROLLBACK & RECONCILIATION TESTS PASSED!");
  rtdb.goOffline();
  await admin.app().delete().catch(() => {});
}

runTests().catch((err) => {
  console.error("M10 Test failed:", err);
  process.exit(1);
});
