const assert = require("assert");
const admin = require("firebase-admin");
const { processSaveAnnualRouteDraftReview } = require("./mapReview");
const { processRunAllocationMatching, processConfirmAllocationMatch } = require("./matchingEngine");
const { processRunAllocationValidation } = require("./validationEngine");

if (!admin.apps.length) {
  admin.initializeApp({ projectId: "demo-fleetx-test" });
}

const db = admin.firestore();

async function clearCollection(name) {
  const snap = await db.collection(name).get();
  if (snap.empty) return;
  const b = db.batch();
  snap.docs.forEach((d) => b.delete(d.ref));
  await b.commit();
}

async function runTests() {
  console.log("Running M7 Map-Based Annual Route Review Emulator Suite...");

  for (const col of ["annual_allocations", "users", "buses", "stops", "routes"]) {
    await clearCollection(col);
  }

  await db.collection("users").doc("drv-1").set({
    uid: "drv-1",
    role: "DRIVER",
    active: true,
    name: "Ramesh",
    permanentDriverId: "DRV-001",
    phoneNumber: "9876543210",
  });
  await db.collection("buses").doc("BUS-01").set({
    busId: "BUS-01",
    busNumber: "1",
    registrationNumber: "KA34AB1001",
    active: true,
  });

  const stop1Init = { stopId: "MSTOP-1", name: "M.G. Point", latitude: 15.1432, longitude: 76.9385, active: true };
  const stop2Init = { stopId: "MSTOP-2", name: "Select Talkies", latitude: 15.134, longitude: 76.9345, active: true };
  const stop3Init = { stopId: "MSTOP-3", name: "BITM", latitude: 15.1687, longitude: 76.8505, active: true };
  await db.collection("stops").doc("MSTOP-1").set(stop1Init);
  await db.collection("stops").doc("MSTOP-2").set(stop2Init);
  await db.collection("stops").doc("MSTOP-3").set(stop3Init);

  const liveRouteInit = { routeId: "ROUTE-01", name: "Live Route 1", busId: "BUS-01", stops: [] };
  await db.collection("routes").doc("ROUTE-01").set(liveRouteInit);

  const rawExtracted = [
    {
      proposedRouteId: "PROUTE-1",
      routeName: "Route 1",
      rawBusRef: "BUS-01",
      rawDriverId: "DRV-001",
      rawStops: [
        { stopName: "M.G. Point", order: 1 },
        { stopName: "Select Talkies", order: 2 },
      ],
    },
  ];

  await db.collection("annual_allocations").doc("ALLOC-2031-2032-V1").set({
    allocationId: "ALLOC-2031-2032-V1",
    academicYear: "2031-2032",
    academicYearKey: "2031-2032",
    effectiveFrom: "2031-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc_2031.xlsx" },
    extractedRoutes: rawExtracted,
    matchingResults: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1",
        driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
        stopMatches: [
          { rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
          { rawStopName: "Select Talkies", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-2" },
        ],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });

  const adminCtx = { uid: "admin-uid", name: "Transport Admin" };

  // Run M6 validation first so we can verify M7 marks it stale
  const val1 = await processRunAllocationValidation(db, { allocationId: "ALLOC-2031-2032-V1" }, adminCtx);
  assert.strictEqual(val1.validationReport.status, "VALIDATED");
  assert.strictEqual(val1.validationReport.isStale, false);

  // 1. Reorder stops + add MSTOP-3 + set draft coordinate override
  const saveRes = await processSaveAnnualRouteDraftReview(
    db,
    {
      allocationId: "ALLOC-2031-2032-V1",
      proposedRouteId: "PROUTE-1",
      reason: "Reordered stops and adjusted M.G. Point pickup pin in draft",
      stops: [
        {
          rawStopName: "Select Talkies",
          order: 1,
          originalOrder: 2,
          action: "LINK_MASTER",
          selectedMasterStopId: "MSTOP-2",
        },
        {
          rawStopName: "M.G. Point",
          order: 2,
          originalOrder: 1,
          action: "LINK_MASTER",
          selectedMasterStopId: "MSTOP-1",
          draftCoordinateOverride: {
            latitude: 15.1439,
            longitude: 76.9391,
            reason: "Gate shifted 70m north for 2031",
            flagMasterCorrection: true,
          },
        },
        {
          rawStopName: "BITM",
          order: 3,
          originalOrder: 3,
          action: "LINK_MASTER",
          selectedMasterStopId: "MSTOP-3",
        },
      ],
    },
    adminCtx
  );

  assert.strictEqual(saveRes.success, true);
  assert.strictEqual(saveRes.validationStale, true);
  assert.strictEqual(saveRes.routeMatch.stopMatches.length, 3);
  assert.strictEqual(saveRes.routeMatch.stopMatches[0].originalOrder, 2);
  assert.strictEqual(saveRes.routeMatch.stopMatches[1].draftCoordinateOverride.latitude, 15.1439);
  assert.strictEqual(saveRes.routeMatch.stopMatches[1].draftCoordinateOverride.flagMasterCorrection, true);
  console.log("  ✅ 1. Stop reorder, add stop, draft coordinate override & stale validation verified");

  // 2. Verify audit trail & raw extraction preservation
  const stored = (await db.collection("annual_allocations").doc("ALLOC-2031-2032-V1").get()).data();
  assert.deepStrictEqual(stored.extractedRoutes, rawExtracted);
  assert.strictEqual(stored.mapReviewAuditTrail.length, 1);
  assert.strictEqual(stored.mapReviewAuditTrail[0].updatedBy, "admin-uid");
  assert.strictEqual(stored.validationReport.isStale, true);
  console.log("  ✅ 2. Audit trail & raw extractedRoutes preservation verified");

  // 3. Reject invalid master stop reference & invalid coordinates
  await assert.rejects(
    () =>
      processSaveAnnualRouteDraftReview(
        db,
        {
          allocationId: "ALLOC-2031-2032-V1",
          proposedRouteId: "PROUTE-1",
          stops: [{ rawStopName: "Fake", order: 1, action: "LINK_MASTER", selectedMasterStopId: "MSTOP-NOPE" }],
        },
        adminCtx
      ),
    /does not exist/
  );
  await assert.rejects(
    () =>
      processSaveAnnualRouteDraftReview(
        db,
        {
          allocationId: "ALLOC-2031-2032-V1",
          proposedRouteId: "PROUTE-1",
          stops: [
            {
              rawStopName: "M.G. Point",
              order: 1,
              action: "LINK_MASTER",
              selectedMasterStopId: "MSTOP-1",
              draftCoordinateOverride: { latitude: 0, longitude: 0, reason: "Bad coords" },
            },
          ],
        },
        adminCtx
      ),
    /Invalid draftCoordinateOverride/
  );
  console.log("  ✅ 3. Invalid master stop & invalid coordinate rejections verified");

  // 4. Permanent Stop Master & live routes remain completely unchanged
  assert.deepStrictEqual((await db.collection("stops").doc("MSTOP-1").get()).data(), stop1Init);
  assert.deepStrictEqual((await db.collection("routes").doc("ROUTE-01").get()).data(), liveRouteInit);
  console.log("  ✅ 4. Permanent Stop Master & live routes untouched");

  // 5. NEW_STOP_CANDIDATE manual link survives M7 reorder, Save Map Draft, matching re-run & validation
  await db.collection("annual_allocations").doc("ALLOC-2031-2032-CAND").set({
    allocationId: "ALLOC-2031-2032-CAND",
    academicYear: "2031-2032",
    academicYearKey: "2031-2032",
    effectiveFrom: "2031-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc_cand.xlsx" },
    extractedRoutes: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1",
        rawRouteName: "Route 1",
        rawDriverName: "Ramesh",
        rawDriverPhone: "9876543210",
        rawBusRef: "BUS-01",
        rawStops: [
          { stopName: "Brand New Candidate Alpha", order: 1 },
          { stopName: "Select Talkies", order: 2 },
        ],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });
  await processRunAllocationMatching(db, { allocationId: "ALLOC-2031-2032-CAND" }, adminCtx);
  await processConfirmAllocationMatch(
    db,
    {
      allocationId: "ALLOC-2031-2032-CAND",
      proposedRouteId: "PROUTE-1",
      targetType: "STOP",
      stopIndex: 0,
      stopAction: "LINK_MASTER",
      selectedId: "MSTOP-1",
    },
    adminCtx
  );
  // Simulate M7 reorder (swap stops) + Save Map Draft
  await processSaveAnnualRouteDraftReview(
    db,
    {
      allocationId: "ALLOC-2031-2032-CAND",
      proposedRouteId: "PROUTE-1",
      reason: "Reorder after linking NEW_STOP_CANDIDATE",
      stops: [
        { rawStopName: "Select Talkies", order: 1, originalOrder: 2, action: "LINK_MASTER", selectedMasterStopId: "MSTOP-2" },
        { rawStopName: "Brand New Candidate Alpha", order: 2, originalOrder: 1, action: "NEW_STOP_CANDIDATE", selectedMasterStopId: "MSTOP-1" },
      ],
    },
    adminCtx
  );
  const afterMapDoc = (await db.collection("annual_allocations").doc("ALLOC-2031-2032-CAND").get()).data();
  const reorderedStop = afterMapDoc.matchingResults[0].stopMatches[1];
  assert.strictEqual(reorderedStop.matchedMasterStopId, "MSTOP-1");
  assert.strictEqual(reorderedStop.adminDecision.selectedMasterStopId, "MSTOP-1");
  assert.strictEqual(reorderedStop.adminDecision.action, "LINK_MASTER");

  // Re-run matching after M7 reorder -> manual link must still survive!
  await processRunAllocationMatching(db, { allocationId: "ALLOC-2031-2032-CAND" }, adminCtx);
  const afterRematchDoc = (await db.collection("annual_allocations").doc("ALLOC-2031-2032-CAND").get()).data();
  const candidateAfterRematch = afterRematchDoc.matchingResults[0].stopMatches[0];
  assert.strictEqual(candidateAfterRematch.adminDecision.confirmed, true);
  assert.strictEqual(candidateAfterRematch.adminDecision.selectedMasterStopId, "MSTOP-1");

  const candVal = await processRunAllocationValidation(db, { allocationId: "ALLOC-2031-2032-CAND" }, adminCtx);
  assert.ok(
    ["VALIDATED", "VALIDATION_WITH_WARNINGS"].includes(candVal.validationReport.status),
    `Expected VALIDATED/VALIDATION_WITH_WARNINGS, got ${candVal.validationReport.status}: ${JSON.stringify(candVal.validationReport.findings)}`
  );
  console.log("  ✅ 5. NEW_STOP_CANDIDATE manual link preserved across M7 reorder, save & rematch");

  console.log("ALL M7 MAP REVIEW EMULATOR TESTS PASSED!");
}

runTests().catch((err) => {
  console.error("M7 Test failed:", err);
  process.exit(1);
});
