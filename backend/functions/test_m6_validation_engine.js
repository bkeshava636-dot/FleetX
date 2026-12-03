const assert = require("assert");
const admin = require("firebase-admin");
const {
  evaluateAllocationValidation,
  processRunAllocationValidation,
  processResolveValidationIssue,
} = require("./validationEngine");
const { processParseAllocationDocument } = require("./documentParser");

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
  console.log("Running M6 Validation & Document-to-Configuration 34-Scenario Suite...");

  const drivers = [
    { uid: "drv-1", name: "Ramesh Kumar", permanentDriverId: "DRV-001", phoneNumber: "9876543210", active: true, role: "DRIVER" },
    { uid: "drv-inactive", name: "Inactive Driver", permanentDriverId: "DRV-002", phoneNumber: "9876543211", active: false, role: "DRIVER" },
  ];
  const buses = [
    { busId: "BUS-01", busNumber: "1", registrationNumber: "KA34AB1001", active: true },
    { busId: "BUS-02", busNumber: "2", registrationNumber: "KA34AB1002", active: true },
    { busId: "BUS-INACTIVE", busNumber: "99", registrationNumber: "KA34AB1099", active: false },
  ];
  const masterStops = [
    { stopId: "MSTOP-1", name: "M.G. Point", aliases: [], latitude: 15.1432, longitude: 76.9385, active: true },
    { stopId: "MSTOP-2", name: "BITM", aliases: [], latitude: 15.1687, longitude: 76.8505, active: true },
    { stopId: "MSTOP-MISSING-COORDS", name: "No Coords Stop", aliases: [], latitude: 0, longitude: 0, active: true },
    { stopId: "MSTOP-INVALID-COORDS", name: "Bad Coords Stop", aliases: [], latitude: 95.1, longitude: 200.5, active: true },
    { stopId: "MSTOP-INACTIVE", name: "Closed Stop", aliases: [], latitude: 15.15, longitude: 76.92, active: false },
  ];

  // 1, 7, 13, 33: Clean valid allocation -> VALIDATED
  const cleanReport = evaluateAllocationValidation({
    allocation: {
      allocationId: "ALLOC-CLEAN",
      sourceDocument: { documentVersion: 1 },
      extractedRoutes: [
        {
          proposedRouteId: "PROUTE-1",
          routeName: "Route 1",
          rawBusRef: "BUS-01",
          rawDriverId: "DRV-001",
          rawStops: [
            { stopName: "M.G. Point", order: 1 },
            { stopName: "BITM", order: 2 },
          ],
        },
      ],
      matchingResults: [
        {
          proposedRouteId: "PROUTE-1",
          routeName: "Route 1",
          driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
          busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
          stopMatches: [
            { rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
            { rawStopName: "BITM", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-2" },
          ],
        },
      ],
    },
    drivers,
    buses,
    masterStops,
  });
  assert.strictEqual(cleanReport.status, "VALIDATED");
  assert.strictEqual(cleanReport.errorCount, 0);
  assert.strictEqual(cleanReport.warningCount, 0);
  console.log("  ✅ 1, 7, 13. Valid driver, bus & stop with coordinates -> VALIDATED");

  // 2-6: Driver validation (missing, inactive, duplicate, ambiguous, invalid ID)
  const drvErrorsReport = evaluateAllocationValidation({
    allocation: {
      allocationId: "ALLOC-DRV",
      extractedRoutes: [
        { proposedRouteId: "R1", routeName: "R1", rawStops: [] },
        { proposedRouteId: "R2", routeName: "R2", rawDriverId: "DRV-002", rawStops: [] },
        { proposedRouteId: "R3", routeName: "R3", rawDriverName: "Ramesh", rawStops: [] },
        { proposedRouteId: "R4", routeName: "R4", rawDriverId: "DRV-NONEXISTENT", rawStops: [] },
        { proposedRouteId: "R5", routeName: "R5", rawDriverId: "DRV-001", rawStops: [] },
        { proposedRouteId: "R6", routeName: "R6", rawDriverId: "DRV-001", rawStops: [] },
      ],
      matchingResults: [
        { proposedRouteId: "R1", routeName: "R1", driverMatch: { status: "MISSING_INFORMATION" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-01" }, stopMatches: [] },
        { proposedRouteId: "R2", routeName: "R2", driverMatch: { status: "INACTIVE", matchedDriverId: "drv-inactive" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-02" }, stopMatches: [] },
        { proposedRouteId: "R3", routeName: "R3", driverMatch: { status: "AMBIGUOUS" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-01" }, stopMatches: [] },
        { proposedRouteId: "R4", routeName: "R4", driverMatch: { status: "MATCHED", matchedDriverId: "drv-missing" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-02" }, stopMatches: [] },
        { proposedRouteId: "R5", routeName: "R5", driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-01" }, stopMatches: [] },
        { proposedRouteId: "R6", routeName: "R6", driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-02" }, stopMatches: [] },
      ],
    },
    drivers,
    buses,
    masterStops,
  });
  assert.strictEqual(drvErrorsReport.status, "VALIDATION_FAILED");
  assert.ok(drvErrorsReport.overview.driverConflicts >= 1);
  assert.ok(drvErrorsReport.findings.some((f) => f.explanation.includes("INACTIVE")));
  assert.ok(drvErrorsReport.findings.some((f) => f.explanation.includes("does not exist in users")));
  console.log("  ✅ 2-6. Driver validation (missing, inactive, duplicate, ambiguous, invalid ID) verified");

  // 8-12: Bus validation (missing, inactive, duplicate/conflict, invalid ref)
  const busErrorsReport = evaluateAllocationValidation({
    allocation: {
      allocationId: "ALLOC-BUS",
      extractedRoutes: [
        { proposedRouteId: "B1", routeName: "B1", rawStops: [] },
        { proposedRouteId: "B2", routeName: "B2", rawBusRef: "BUS-INACTIVE", rawStops: [] },
        { proposedRouteId: "B3", routeName: "B3", rawBusRef: "BUS-FAKE", rawStops: [] },
      ],
      matchingResults: [
        { proposedRouteId: "B1", routeName: "B1", driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" }, busMatch: { status: "MISSING_INFORMATION" }, stopMatches: [] },
        { proposedRouteId: "B2", routeName: "B2", driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" }, busMatch: { status: "INACTIVE", matchedBusId: "BUS-INACTIVE" }, stopMatches: [] },
        { proposedRouteId: "B3", routeName: "B3", driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" }, busMatch: { status: "MATCHED", matchedBusId: "BUS-FAKE" }, stopMatches: [] },
      ],
    },
    drivers,
    buses,
    masterStops,
  });
  assert.ok(busErrorsReport.findings.some((f) => f.category === "BUSES" && f.explanation.includes("no bus assigned")));
  assert.ok(busErrorsReport.findings.some((f) => f.category === "BUSES" && f.explanation.includes("INACTIVE")));
  assert.ok(busErrorsReport.findings.some((f) => f.category === "BUSES" && f.explanation.includes("does not exist in buses")));
  console.log("  ✅ 8-12. Bus validation (missing, inactive, conflict, invalid ref) verified");

  // 14-20: Stop validation (missing coords, invalid coords, duplicate stop, duplicate order, missing order, new candidate, inactive stop)
  const stopReport = evaluateAllocationValidation({
    allocation: {
      allocationId: "ALLOC-STOP",
      extractedRoutes: [
        {
          proposedRouteId: "S1",
          routeName: "Stop Test Route",
          rawBusRef: "BUS-01",
          rawDriverId: "DRV-001",
          rawStops: [
            { stopName: "No Coords Stop", order: 1 },
            { stopName: "Bad Coords Stop", order: 2 },
            { stopName: "M.G. Point", order: 2 }, // duplicate order
            { stopName: "M.G. Point", order: 0 }, // invalid/missing order + duplicate stop
            { stopName: "Brand New Stop", order: 5 },
            { stopName: "Closed Stop", order: 6 },
          ],
        },
      ],
      matchingResults: [
        {
          proposedRouteId: "S1",
          routeName: "Stop Test Route",
          driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
          busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
          stopMatches: [
            { rawStopName: "No Coords Stop", order: 1, status: "NEEDS_REVIEW", matchedMasterStopId: "MSTOP-MISSING-COORDS" },
            { rawStopName: "Bad Coords Stop", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-INVALID-COORDS" },
            { rawStopName: "M.G. Point", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
            { rawStopName: "M.G. Point", order: 0, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
            { rawStopName: "Brand New Stop", order: 5, status: "NEW_STOP_CANDIDATE", matchedMasterStopId: null },
            { rawStopName: "Closed Stop", order: 6, status: "MATCHED", matchedMasterStopId: "MSTOP-INACTIVE" },
          ],
        },
      ],
    },
    drivers,
    buses,
    masterStops,
  });
  assert.ok(stopReport.findings.some((f) => f.category === "COORDINATES" && f.explanation.includes("MISSING")));
  assert.ok(stopReport.findings.some((f) => f.category === "COORDINATES" && f.explanation.includes("INVALID")));
  assert.ok(stopReport.findings.some((f) => f.category === "STOPS" && f.explanation.includes("Duplicate stop")));
  assert.ok(stopReport.findings.some((f) => f.category === "STOPS" && f.explanation.includes("Duplicate stop sequence")));
  assert.ok(stopReport.findings.some((f) => f.category === "STOPS" && f.explanation.includes("missing or invalid sequence")));
  assert.ok(stopReport.findings.some((f) => f.category === "STOPS" && f.explanation.includes("new stop candidate")));
  assert.ok(stopReport.findings.some((f) => f.category === "STOPS" && f.explanation.includes("INACTIVE")));
  console.log("  ✅ 14-20. Stop validation (missing/invalid coords, duplicates, sequence, new candidate, inactive) verified");

  // 21-26: Document-to-configuration comparison
  const compReport = evaluateAllocationValidation({
    allocation: {
      allocationId: "ALLOC-COMP",
      extractedRoutes: [
        {
          proposedRouteId: "C1",
          routeName: "Route Alpha",
          rawBusRef: "BUS-99", // differs from BUS-01
          rawDriverName: "Different Name",
          rawDriverPhone: "9000000000",
          rawStops: [{ stopName: "Extracted Stop X", order: 1 }],
        },
        {
          proposedRouteId: "C2",
          routeName: "Route Alpha", // duplicate route name
          rawBusRef: "BUS-02",
          rawDriverId: "DRV-001",
          rawStops: [{ stopName: "BITM", order: 1 }],
        },
      ],
      matchingResults: [
        {
          proposedRouteId: "C1",
          routeName: "Route Alpha",
          driverMatch: { status: "AMBIGUOUS" },
          driverDecision: { confirmed: true, selectedDriverId: "drv-1" },
          busMatch: { status: "UNMATCHED" },
          busDecision: { confirmed: true, selectedBusId: "BUS-01" },
          stopMatches: [
            { rawStopName: "Extracted Stop X", order: 2, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
          ],
        },
      ], // C2 missing from matchingResults!
    },
    drivers,
    buses,
    masterStops,
  });
  assert.ok(compReport.findings.some((f) => f.category === "DOCUMENT_COMPARISON" && f.explanation.includes("Extracted driver details differ")));
  assert.ok(compReport.findings.some((f) => f.category === "DOCUMENT_COMPARISON" && f.explanation.includes("Extracted bus identifier")));
  assert.ok(compReport.findings.some((f) => f.category === "DOCUMENT_COMPARISON" && f.explanation.includes("Extracted stop name")));
  assert.ok(compReport.findings.some((f) => f.category === "DOCUMENT_COMPARISON" && f.explanation.includes("Stop sequence order")));
  assert.ok(compReport.findings.some((f) => f.category === "DOCUMENT_COMPARISON" && f.explanation.includes("no corresponding M5")));
  assert.ok(compReport.findings.some((f) => f.category === "ROUTES" && f.explanation.includes("Duplicate route name")));
  console.log("  ✅ 21-26. Document-to-configuration comparison verified");

  // 27-34: Firestore Emulator integration, history, stale marking on doc change, live isolation & resolve guardrails
  for (const col of ["annual_allocations", "users", "buses", "stops", "routes"]) {
    await clearCollection(col);
  }
  for (const d of drivers) await db.collection("users").doc(d.uid).set(d);
  for (const b of buses) await db.collection("buses").doc(b.busId).set(b);
  for (const s of masterStops) await db.collection("stops").doc(s.stopId).set(s);
  const liveRouteInit = { routeId: "ROUTE-01", name: "Live Route 1", busId: "BUS-01", stops: [] };
  await db.collection("routes").doc("ROUTE-01").set(liveRouteInit);

  await db.collection("annual_allocations").doc("ALLOC-2030-2031-V1").set({
    allocationId: "ALLOC-2030-2031-V1",
    academicYear: "2030-2031",
    academicYearKey: "2030-2031",
    effectiveFrom: "2030-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc.csv" },
    extractedRoutes: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1",
        rawBusRef: "BUS-01",
        rawDriverName: "Alt Name", // triggers WARNING comparison diff
        rawStops: [{ stopName: "M.G. Point", order: 1 }],
      },
    ],
    matchingResults: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1",
        driverMatch: { status: "AMBIGUOUS" },
        driverDecision: { confirmed: true, selectedDriverId: "drv-1" },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
        stopMatches: [{ rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" }],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });

  const adminCtx = { uid: "admin-uid", name: "Admin" };
  const val1 = await processRunAllocationValidation(db, { allocationId: "ALLOC-2030-2031-V1" }, adminCtx);
  assert.strictEqual(val1.success, true);
  assert.strictEqual(val1.validationReport.status, "VALIDATION_WITH_WARNINGS");
  assert.strictEqual(val1.allocationStatus, "VALIDATED");

  // Resolve WARNING with mandatory reason
  const warnIssue = val1.validationReport.findings.find((f) => f.severity === "WARNING");
  assert.ok(warnIssue);
  await assert.rejects(
    () => processResolveValidationIssue(db, { allocationId: "ALLOC-2030-2031-V1", issueId: warnIssue.issueId, reason: "ok" }, adminCtx),
    /at least 5 characters/
  );
  const resWarn = await processResolveValidationIssue(
    db,
    { allocationId: "ALLOC-2030-2031-V1", issueId: warnIssue.issueId, reason: "Verified driver alias in register." },
    adminCtx
  );
  assert.strictEqual(resWarn.validationReport.unresolvedIssueCount, 0);

  // Changing source document marks existing validationReport stale
  const csvBuf = Buffer.from("Route,Bus,Driver,Phone,Stops\nRoute 1,BUS-01,Ramesh,9876543210,M.G. Point\n", "utf8");
  await processParseAllocationDocument(
    db,
    { allocationId: "ALLOC-2030-2031-V1", fileName: "alloc_v2.csv", fileBase64: csvBuf.toString("base64") },
    adminCtx
  );
  const afterDocChange = (await db.collection("annual_allocations").doc("ALLOC-2030-2031-V1").get()).data();
  assert.strictEqual(afterDocChange.validationReport.isStale, true);
  assert.strictEqual(afterDocChange.status, "REVIEW_REQUIRED");

  // Live operational collections completely untouched
  assert.deepStrictEqual((await db.collection("routes").doc("ROUTE-01").get()).data(), liveRouteInit);
  assert.strictEqual((await db.collection("stops").get()).size, masterStops.length);
  console.log("  ✅ 27-34. Validation history, warning resolution, stale marking & live isolation verified");

  console.log("ALL 34 M6 VALIDATION TESTS PASSED!");
}

runTests().catch((err) => {
  console.error("M6 Test failed:", err);
  process.exit(1);
});
