const assert = require("assert");
const admin = require("firebase-admin");
const {
  matchDriverRecord,
  matchBusRecord,
  matchExtractedStop,
  processRunAllocationMatching,
  processConfirmAllocationMatch,
} = require("./matchingEngine");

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
  console.log("Running M5 Driver, Bus & Stop Matching 26-Scenario Suite...");

  const drivers = [
    { uid: "drv-1", name: "Ramesh Kumar", permanentDriverId: "DRV-2026-001", customId: "D001", phoneNumber: "9876543210", active: true, role: "DRIVER" },
    { uid: "drv-2", name: "Suresh Babu", permanentDriverId: "DRV-2026-002", customId: "D002", phoneNumber: "9123456789", active: false, role: "DRIVER" },
    { uid: "drv-dup-1", name: "Kiran A", permanentDriverId: "DRV-2026-003", customId: "D003", phoneNumber: "9988776655", active: true, role: "DRIVER" },
    { uid: "drv-dup-2", name: "Kiran B", permanentDriverId: "DRV-2026-004", customId: "D004", phoneNumber: "9988776655", active: true, role: "DRIVER" },
    { uid: "drv-name", name: "Mahesh Gowda", permanentDriverId: "DRV-2026-005", customId: "D005", phoneNumber: "9000011111", active: true, role: "DRIVER" },
  ];

  // 1-7: Driver matching
  assert.strictEqual(matchDriverRecord({ rawDriverId: "DRV-2026-001" }, drivers).status, "MATCHED");
  assert.strictEqual(matchDriverRecord({ rawDriverPhone: "9876543210" }, drivers).status, "MATCHED");
  assert.strictEqual(matchDriverRecord({ rawDriverPhone: "+91 98765-43210" }, drivers).status, "MATCHED");
  assert.strictEqual(matchDriverRecord({ rawDriverPhone: "09876543210" }, drivers).status, "MATCHED");
  assert.strictEqual(matchDriverRecord({ rawDriverPhone: "9988776655" }, drivers).status, "AMBIGUOUS");
  const nameOnly = matchDriverRecord({ rawDriverName: "Mahesh Gowda" }, drivers);
  assert.strictEqual(nameOnly.status, "AMBIGUOUS");
  assert.strictEqual(nameOnly.matchedDriverId, null);
  assert.strictEqual(nameOnly.requiresConfirmation, true);
  assert.strictEqual(matchDriverRecord({ rawDriverId: "DRV-2026-002" }, drivers).status, "INACTIVE");
  assert.strictEqual(matchDriverRecord({}, drivers).status, "MISSING_INFORMATION");
  console.log("  ✅ 1-7. Driver matching (ID, phone formats, duplicate phone, name-only, inactive, missing) verified");

  // 8-13: Bus matching
  const buses = [
    { busId: "BUS-01", busNumber: "1", registrationNumber: "KA34AB1001", active: true },
    { busId: "BUS-02", busNumber: "2", registrationNumber: "KA34AB1002", active: false },
  ];
  assert.strictEqual(matchBusRecord({ rawBusRef: "BUS-01" }, buses).status, "MATCHED");
  assert.strictEqual(matchBusRecord({ rawBusRef: "1" }, buses).status, "MATCHED");
  assert.strictEqual(matchBusRecord({ rawBusRef: "KA-34-AB-1001" }, buses).status, "MATCHED");
  assert.strictEqual(matchBusRecord({ rawBusRef: "BUS-999" }, buses).status, "UNMATCHED");
  assert.strictEqual(matchBusRecord({ rawBusRef: "BUS-02" }, buses).status, "INACTIVE");
  console.log("  ✅ 8-12. Bus matching (ID, number, registration, unknown, inactive) verified");

  // 14-21: Stop matching
  const masterStops = [
    { stopId: "MSTOP-MG-POINT", name: "M.G. Point", normalizedName: "m g point", aliases: ["MG Circle"], latitude: 15.1432, longitude: 76.9385, active: true },
    { stopId: "MSTOP-NO-COORDS", name: "Unmapped Stop", normalizedName: "unmapped stop", aliases: [], latitude: 0, longitude: 0, active: true },
    { stopId: "MSTOP-KUVEMPU-4", name: "Kuvempu Nagar 4th Cross", normalizedName: "kuvempu nagar 4th cross", aliases: [], latitude: 15.15, longitude: 76.93, active: true },
    { stopId: "MSTOP-SPLIT-1", name: "Main Gate", normalizedName: "main gate", aliases: [], latitude: 15.12, longitude: 76.91, active: true },
    { stopId: "MSTOP-SPLIT-2", name: "Main Gate", normalizedName: "main gate", aliases: [], latitude: 15.18, longitude: 76.98, active: true },
  ];
  assert.strictEqual(matchExtractedStop({ stopName: "M.G. Point", masterStopId: "MSTOP-MG-POINT", order: 1 }, masterStops).status, "MATCHED");
  assert.strictEqual(matchExtractedStop({ stopName: "m g point", order: 2 }, masterStops).status, "MATCHED");
  assert.strictEqual(matchExtractedStop({ stopName: "MG Circle", order: 3 }, masterStops).status, "MATCHED");
  assert.strictEqual(matchExtractedStop({ stopName: "Kuvempu Nagar 5th Cross", order: 4 }, masterStops).status, "AMBIGUOUS");
  assert.strictEqual(matchExtractedStop({ stopName: "Main Gate", order: 5 }, masterStops).status, "AMBIGUOUS");
  assert.strictEqual(matchExtractedStop({ stopName: "Brand New Colony", order: 6 }, masterStops).status, "NEW_STOP_CANDIDATE");
  assert.strictEqual(matchExtractedStop({ stopName: "Unmapped Stop", order: 7 }, masterStops).status, "NEEDS_REVIEW");
  console.log("  ✅ 14-21. Stop matching (ID, norm name, alias, fuzzy, multi-location, new candidate, missing coords) verified");

  // 13 & 22-26: Firestore integration, bus conflict, confirmation preservation, isolation & validation
  for (const col of ["annual_allocations", "users", "buses", "stops", "routes"]) {
    await clearCollection(col);
  }
  for (const d of drivers) await db.collection("users").doc(d.uid).set(d);
  for (const b of buses) await db.collection("buses").doc(b.busId).set(b);
  for (const s of masterStops) await db.collection("stops").doc(s.stopId).set(s);
  const liveRouteInit = { routeId: "ROUTE-01", name: "Live Route 1", busId: "BUS-01", stops: [] };
  await db.collection("routes").doc("ROUTE-01").set(liveRouteInit);

  const rawExtracted = [
    {
      proposedRouteId: "PROUTE-1",
      routeName: "Route 1",
      rawBusRef: "BUS-01",
      rawDriverId: "DRV-2026-001",
      rawStops: [
        { stopName: "M.G. Point", order: 1 },
        { stopName: "Brand New Colony", order: 2 },
      ],
    },
    {
      proposedRouteId: "PROUTE-2",
      routeName: "Route 2 (Conflict Bus + Name-only Driver)",
      rawBusRef: "1", // also matches BUS-01 -> conflictFlag!
      rawDriverName: "Mahesh Gowda",
      rawStops: [{ stopName: "MG Circle", order: 1 }],
    },
  ];

  await db.collection("annual_allocations").doc("ALLOC-2029-2030-V1").set({
    allocationId: "ALLOC-2029-2030-V1",
    academicYear: "2029-2030",
    academicYearKey: "2029-2030",
    effectiveFrom: "2029-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc.xlsx" },
    extractedRoutes: rawExtracted,
    proposedRoutes: [],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });

  const adminCtx = { uid: "admin-uid", name: "Transport Admin" };
  const matchRes = await processRunAllocationMatching(
    db,
    { allocationId: "ALLOC-2029-2030-V1" },
    adminCtx
  );
  assert.strictEqual(matchRes.success, true);
  assert.strictEqual(matchRes.matchingResults[0].busMatch.conflictFlag, true);
  assert.strictEqual(matchRes.matchingResults[1].busMatch.conflictFlag, true);
  assert.strictEqual(matchRes.matchingSummary.conflictingBuses, 2);
  assert.strictEqual(matchRes.matchingSummary.newStopCandidates, 1);

  // Admin confirms name-only driver for PROUTE-2
  const confRes = await processConfirmAllocationMatch(
    db,
    {
      allocationId: "ALLOC-2029-2030-V1",
      proposedRouteId: "PROUTE-2",
      targetType: "DRIVER",
      selectedId: "drv-name",
    },
    adminCtx
  );
  assert.strictEqual(confRes.success, true);
  assert.strictEqual(confRes.routeMatch.driverDecision.confirmed, true);
  assert.strictEqual(confRes.routeMatch.driverDecision.selectedDriverId, "drv-name");

  // Re-run matching preserves confirmed admin decision & preserves raw extractedRoutes
  const rerunRes = await processRunAllocationMatching(
    db,
    { allocationId: "ALLOC-2029-2030-V1" },
    adminCtx
  );
  assert.strictEqual(rerunRes.matchingResults[1].driverDecision.confirmed, true);
  assert.strictEqual(rerunRes.matchingResults[1].driverDecision.selectedDriverId, "drv-name");

  const stored = (await db.collection("annual_allocations").doc("ALLOC-2029-2030-V1").get()).data();
  assert.deepStrictEqual(stored.extractedRoutes, rawExtracted);

  // Reject confirming inactive/non-existent master records
  await assert.rejects(
    () =>
      processConfirmAllocationMatch(
        db,
        { allocationId: "ALLOC-2029-2030-V1", proposedRouteId: "PROUTE-2", targetType: "DRIVER", selectedId: "drv-2" },
        adminCtx
      ),
    /INACTIVE/
  );
  await assert.rejects(
    () =>
      processConfirmAllocationMatch(
        db,
        { allocationId: "ALLOC-2029-2030-V1", proposedRouteId: "PROUTE-2", targetType: "STOP", stopIndex: 0, selectedId: "MSTOP-FAKE" },
        adminCtx
      ),
    /does not exist/
  );

  // Verify live collections & stops master were NOT modified
  assert.deepStrictEqual((await db.collection("routes").doc("ROUTE-01").get()).data(), liveRouteInit);
  const stopsCount = (await db.collection("stops").get()).size;
  assert.strictEqual(stopsCount, masterStops.length);
  console.log("  ✅ 13 & 22-26. Bus conflict, confirmation preservation, raw data, validation & live isolation verified");

  console.log("ALL 26 M5 MATCHING ENGINE TESTS PASSED!");
}

runTests().catch((err) => {
  console.error("M5 Test failed:", err);
  process.exit(1);
});
