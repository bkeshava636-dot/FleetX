const assert = require("assert");
const admin = require("firebase-admin");
const {
  processCreateAnnualAllocationDraft,
  processUpdateAnnualAllocationDraft,
  processDuplicateAnnualAllocationVersion,
  processArchiveAnnualAllocation,
} = require("./annualAllocation");

if (!admin.apps.length) {
  admin.initializeApp({ projectId: "demo-fleetx-test" });
}

const db = admin.firestore();
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const REST_BASE = `http://${FIRESTORE_HOST}/v1/projects/demo-fleetx-test/databases/(default)/documents`;

function makeJwtToken(uid, role = "DRIVER") {
  const header = Buffer.from(JSON.stringify({ alg: "none", typ: "JWT" })).toString("base64url");
  const payload = Buffer.from(
    JSON.stringify({
      iss: "https://securetoken.google.com/demo-fleetx-test",
      aud: "demo-fleetx-test",
      user_id: uid,
      sub: uid,
      role,
    })
  ).toString("base64url");
  return `${header}.${payload}.`;
}

async function restRequest(method, docPath, body = null, token = null) {
  const headers = { "Content-Type": "application/json" };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${REST_BASE}/${docPath}`, {
    method,
    headers,
    body: body ? JSON.stringify(body) : undefined,
  });
  return res.status;
}

async function clearCollection(name) {
  const snap = await db.collection(name).get();
  if (snap.empty) return;
  const batch = db.batch();
  snap.docs.forEach((d) => batch.delete(d.ref));
  await batch.commit();
}

async function runTests() {
  console.log("Running M3 Annual Allocation 13-Scenario Emulator Suite...");

  for (const col of [
    "annual_allocations",
    "allocation_publications",
    "users",
    "buses",
    "stops",
    "routes",
  ]) {
    await clearCollection(col);
  }

  // Seed permanent master records + live route
  await db.collection("users").doc("admin-uid").set({
    uid: "admin-uid",
    role: "ADMIN",
    active: true,
    name: "Transport Admin",
  });
  await db.collection("users").doc("driver-uid-1").set({
    uid: "driver-uid-1",
    role: "DRIVER",
    active: true,
    name: "Ramesh Kumar",
    permanentDriverId: "DRV-2026-001",
    assignedBusId: "BUS-01",
  });
  await db.collection("users").doc("student-uid-1").set({
    uid: "student-uid-1",
    role: "STUDENT",
    active: true,
    name: "Student User",
  });
  await db.collection("buses").doc("BUS-01").set({
    busId: "BUS-01",
    busNumber: "1",
    registrationNumber: "KA34AB1001",
    active: true,
    assignedDriverId: "driver-uid-1",
  });
  await db.collection("stops").doc("MSTOP-MG-POINT").set({
    stopId: "MSTOP-MG-POINT",
    name: "M.G. Point",
    normalizedName: "m g point",
    latitude: 15.1432,
    longitude: 76.9385,
    active: true,
  });
  const initialRouteData = {
    routeId: "ROUTE-01",
    name: "Route 1 - M.G. Point",
    busId: "BUS-01",
    active: true,
    stops: [
      {
        stopId: "STOP-01-1",
        masterStopId: "MSTOP-MG-POINT",
        name: "M.G. Point",
        latitude: 15.1432,
        longitude: 76.9385,
        order: 1,
        active: true,
        visibleOnMap: true,
      },
    ],
  };
  await db.collection("routes").doc("ROUTE-01").set(initialRouteData);

  const adminCtx = { uid: "admin-uid", name: "Transport Admin" };

  // 1 & 3. Create academic year + allocation draft
  const createRes = await processCreateAnnualAllocationDraft(
    db,
    {
      academicYear: "2026-2027",
      effectiveFrom: "2026-08-01",
      effectiveTo: "2027-05-31",
      notes: "Initial draft for 2026-2027",
    },
    adminCtx
  );
  assert.strictEqual(createRes.success, true);
  assert.strictEqual(createRes.allocation.allocationId, "ALLOC-2026-2027-V1");
  assert.strictEqual(createRes.allocation.status, "DRAFT");
  assert.strictEqual(createRes.allocation.version, 1);
  console.log("  ✅ 1 & 3. Academic year & initial DRAFT v1 created");

  // 2. Prevent duplicate academic year
  await assert.rejects(
    () =>
      processCreateAnnualAllocationDraft(
        db,
        {
          academicYear: "2026-27",
          effectiveFrom: "2026-08-01",
        },
        adminCtx
      ),
    /already exists/
  );
  console.log("  ✅ 2. Duplicate academic year creation prevented");

  // 4, 6, 7, 8. Update draft metadata + validate master driver/bus/stop references
  const updRes = await processUpdateAnnualAllocationDraft(
    db,
    {
      allocationId: "ALLOC-2026-2027-V1",
      effectiveFrom: "2026-08-10",
      effectiveTo: "",
      notes: "Updated metadata + route draft",
      proposedRoutes: [
        {
          proposedRouteId: "PROUTE-01",
          routeId: "ROUTE-01",
          routeName: "Route 1 Morning",
          busId: "BUS-01",
          driverId: "driver-uid-1",
          morningStartTime: "07:30",
          eveningStartTime: "16:45",
          specialInstructions: "Gate 2 entry",
          stops: [
            {
              masterStopId: "MSTOP-MG-POINT",
              order: 1,
              morningTime: "07:35",
              eveningTime: "17:10",
            },
          ],
        },
      ],
    },
    adminCtx
  );
  assert.strictEqual(updRes.allocation.effectiveFrom, "2026-08-10");
  assert.strictEqual(updRes.allocation.effectiveTo, null);
  assert.strictEqual(updRes.allocation.proposedRoutes.length, 1);
  assert.strictEqual(updRes.allocation.proposedRoutes[0].driverId, "driver-uid-1");
  assert.strictEqual(updRes.allocation.proposedRoutes[0].busId, "BUS-01");
  assert.strictEqual(
    updRes.allocation.proposedRoutes[0].stops[0].masterStopId,
    "MSTOP-MG-POINT"
  );

  // Reject invalid driver / bus / stop references
  await assert.rejects(
    () =>
      processUpdateAnnualAllocationDraft(
        db,
        {
          allocationId: "ALLOC-2026-2027-V1",
          proposedRoutes: [{ routeName: "Bad", driverId: "missing-driver", stops: [] }],
        },
        adminCtx
      ),
    /Referenced driver/
  );
  await assert.rejects(
    () =>
      processUpdateAnnualAllocationDraft(
        db,
        {
          allocationId: "ALLOC-2026-2027-V1",
          proposedRoutes: [{ routeName: "Bad", busId: "BUS-999", stops: [] }],
        },
        adminCtx
      ),
    /Referenced bus/
  );
  await assert.rejects(
    () =>
      processUpdateAnnualAllocationDraft(
        db,
        {
          allocationId: "ALLOC-2026-2027-V1",
          proposedRoutes: [
            { routeName: "Bad", stops: [{ masterStopId: "MSTOP-MISSING", order: 1 }] },
          ],
        },
        adminCtx
      ),
    /Referenced master stop/
  );
  console.log("  ✅ 4, 6, 7, 8. Draft metadata updated & master driver/bus/stop refs enforced");

  // 5 & 12. Version handling & preserving previously published allocation records
  await db.collection("annual_allocations").doc("ALLOC-2026-2027-V1").update({
    status: "PUBLISHED",
  });
  await assert.rejects(
    () =>
      processUpdateAnnualAllocationDraft(
        db,
        {
          allocationId: "ALLOC-2026-2027-V1",
          notes: "Should fail",
        },
        adminCtx
      ),
    /cannot be modified/
  );
  await assert.rejects(
    () =>
      processArchiveAnnualAllocation(
        db,
        { allocationId: "ALLOC-2026-2027-V1" },
        adminCtx
      ),
    /Cannot archive 'PUBLISHED'/
  );

  const dupRes = await processDuplicateAnnualAllocationVersion(
    db,
    { sourceAllocationId: "ALLOC-2026-2027-V1", notes: "Revision v2" },
    adminCtx
  );
  assert.strictEqual(dupRes.allocation.allocationId, "ALLOC-2026-2027-V2");
  assert.strictEqual(dupRes.allocation.version, 2);
  assert.strictEqual(dupRes.allocation.status, "DRAFT");
  assert.strictEqual(dupRes.allocation.parentAllocationId, "ALLOC-2026-2027-V1");

  const v1Snap = await db.collection("annual_allocations").doc("ALLOC-2026-2027-V1").get();
  assert.strictEqual(v1Snap.data().status, "PUBLISHED");
  console.log("  ✅ 5 & 12. Explicit version duplication & PUBLISHED immutability verified");

  // 11. Draft changes do not modify live operational collections
  const liveRouteAfter = (await db.collection("routes").doc("ROUTE-01").get()).data();
  const liveBusAfter = (await db.collection("buses").doc("BUS-01").get()).data();
  const liveDriverAfter = (await db.collection("users").doc("driver-uid-1").get()).data();
  const liveStopAfter = (await db.collection("stops").doc("MSTOP-MG-POINT").get()).data();
  assert.deepStrictEqual(liveRouteAfter, initialRouteData);
  assert.strictEqual(liveBusAfter.assignedDriverId, "driver-uid-1");
  assert.strictEqual(liveDriverAfter.assignedBusId, "BUS-01");
  assert.strictEqual(liveStopAfter.latitude, 15.1432);
  console.log("  ✅ 11. Live operational collections completely untouched by draft operations");

  // 9, 10, 13. Firestore security rules: admin read 200; driver/student/anon 403; direct writes 403
  await db.collection("allocation_publications").doc("PUB-2026-2027-V1").set({
    publicationId: "PUB-2026-2027-V1",
    academicYear: "2026-2027",
    allocationId: "ALLOC-2026-2027-V1",
    allocationVersion: 1,
    publicationStatus: "PUBLISHED",
    approvedBy: "admin-uid",
    approvedAt: Date.now(),
    publishedAt: Date.now(),
    publicationResult: "SUCCESS",
    reconciliationStatus: "COMPLETED",
    previousPublicationId: null,
  });

  const adminToken = makeJwtToken("admin-uid", "ADMIN");
  const driverToken = makeJwtToken("driver-uid-1", "DRIVER");
  const studentToken = makeJwtToken("student-uid-1", "STUDENT");

  assert.strictEqual(
    await restRequest("GET", "annual_allocations/ALLOC-2026-2027-V2", null, adminToken),
    200
  );
  assert.strictEqual(
    await restRequest("GET", "annual_allocations/ALLOC-2026-2027-V2", null, driverToken),
    403
  );
  assert.strictEqual(
    await restRequest("GET", "annual_allocations/ALLOC-2026-2027-V2", null, studentToken),
    403
  );
  assert.strictEqual(
    await restRequest("GET", "annual_allocations/ALLOC-2026-2027-V2", null, null),
    403
  );

  // Direct client writes to annual_allocations denied even for Admin (must use Cloud Functions)
  assert.strictEqual(
    await restRequest(
      "PATCH",
      "annual_allocations/ALLOC-2026-2027-V2",
      { fields: { notes: { stringValue: "hack" } } },
      adminToken
    ),
    403
  );
  assert.strictEqual(
    await restRequest(
      "PATCH",
      "annual_allocations/ALLOC-2026-2027-V2",
      { fields: { notes: { stringValue: "hack" } } },
      driverToken
    ),
    403
  );

  // Publication metadata access restrictions
  assert.strictEqual(
    await restRequest("GET", "allocation_publications/PUB-2026-2027-V1", null, adminToken),
    200
  );
  assert.strictEqual(
    await restRequest("GET", "allocation_publications/PUB-2026-2027-V1", null, driverToken),
    403
  );
  assert.strictEqual(
    await restRequest("GET", "allocation_publications/PUB-2026-2027-V1", null, studentToken),
    403
  );
  assert.strictEqual(
    await restRequest("GET", "allocation_publications/PUB-2026-2027-V1", null, null),
    403
  );
  assert.strictEqual(
    await restRequest(
      "PATCH",
      "allocation_publications/PUB-2026-2027-V1",
      { fields: { publicationStatus: { stringValue: "ROLLED_BACK" } } },
      adminToken
    ),
    403
  );
  console.log("  ✅ 9, 10, 13. Firestore rules enforce admin-only reads & backend-only writes");

  console.log("ALL 13 M3 ANNUAL ALLOCATION TESTS PASSED!");
}

runTests().catch((err) => {
  console.error("M3 Test failed:", err);
  process.exit(1);
});
