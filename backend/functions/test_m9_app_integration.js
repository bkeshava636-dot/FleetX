const assert = require("assert");
const admin = require("firebase-admin");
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
const FIRESTORE_HOST = process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8080";
const RTDB_HOST = process.env.FIREBASE_DATABASE_EMULATOR_HOST || "127.0.0.1:9000";
const AUTH_HOST = process.env.FIREBASE_AUTH_EMULATOR_HOST || "127.0.0.1:9099";
const REST_FS = `http://${FIRESTORE_HOST}/v1/projects/demo-fleetx-test/databases/(default)/documents`;
const REST_RTDB = `http://${RTDB_HOST}`;

async function createAuthDriver(email) {
  const res = await fetch(`http://${AUTH_HOST}/identitytoolkit.googleapis.com/v1/accounts:signUp?key=fake-key`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ email, password: "Password@123", returnSecureToken: true }),
  });
  const data = await res.json();
  if (!data.localId || !data.idToken) {
    throw new Error("Auth emulator signUp failed: " + JSON.stringify(data));
  }
  return { uid: data.localId, idToken: data.idToken };
}

async function rtdbPut(path, data, token = null) {
  const qs = `ns=demo-fleetx-test-default-rtdb${token ? `&auth=${token}` : ""}`;
  const res = await fetch(`${REST_RTDB}/${path}.json?${qs}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  return res.status;
}

async function fsGet(docPath, token = null) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(`${REST_FS}/${docPath}`, { headers });
  return res.status;
}

async function runTests() {
  console.log("Running M9 Driver & Student App Integration Emulator Suite...");

  await rtdb.ref().set(null);
  for (const col of ["annual_allocations", "allocation_publications", "allocation_snapshots", "publication_locks", "users", "buses", "stops", "routes"]) {
    const snap = await db.collection(col).get();
    if (!snap.empty) {
      const b = db.batch();
      snap.docs.forEach((d) => b.delete(d.ref));
      await b.commit();
    }
  }

  const oldAcc = await createAuthDriver(`old_${Date.now()}@fleetx.test`);
  const newAcc = await createAuthDriver(`new_${Date.now()}@fleetx.test`);
  const tempAcc = await createAuthDriver(`temp_${Date.now()}@fleetx.test`);
  const oldUid = oldAcc.uid;
  const newUid = newAcc.uid;
  const tempUid = tempAcc.uid;

  // Seed admin, old driver, new driver, student, bus, stop
  await db.collection("users").doc("admin-uid").set({ uid: "admin-uid", role: "ADMIN", active: true, name: "Admin" });
  await db.collection("users").doc(oldUid).set({ uid: oldUid, role: "DRIVER", active: true, name: "Old Driver", assignedBusId: "BUS-01", permanentDriverId: "DRV-OLD" });
  await db.collection("users").doc(newUid).set({ uid: newUid, role: "DRIVER", active: true, name: "New Driver", assignedBusId: null, permanentDriverId: "DRV-NEW" });
  await db.collection("users").doc(tempUid).set({ uid: tempUid, role: "DRIVER", active: true, name: "Temp Driver", assignedBusId: null, permanentDriverId: "DRV-TEMP" });
  await db.collection("buses").doc("BUS-01").set({ busId: "BUS-01", busNumber: "1", registrationNumber: "KA34AB1001", active: true, driverId: oldUid });
  await db.collection("buses").doc("BUS-02").set({ busId: "BUS-02", busNumber: "2", registrationNumber: "KA34AB1002", active: true, driverId: tempUid });
  await db.collection("stops").doc("MSTOP-1").set({ stopId: "MSTOP-1", name: "M.G. Point", latitude: 15.1432, longitude: 76.9385, active: true });

  // Seed RTDB users for RTDB security rules
  await rtdb.ref(`users/${oldUid}`).set({ role: "DRIVER", active: true, assignedBusId: "BUS-01" });
  await rtdb.ref(`users/${newUid}`).set({ role: "DRIVER", active: true, assignedBusId: null });
  await rtdb.ref(`users/${tempUid}`).set({ role: "DRIVER", active: true, assignedBusId: "BUS-02" });
  // Active temporary assignment on BUS-02
  await rtdb.ref("bus_operators/BUS-02").set({
    busId: "BUS-02",
    permanentDriverUid: oldUid,
    hasTemporary: true,
    temporaryDriverUid: tempUid,
    startAt: Date.now() - 60000,
    endAt: Date.now() + 3600000,
    operatorEpoch: 100,
  });

  // Publish new annual allocation reassigning BUS-01 to drv-new
  const allocId = "ALLOC-2033-2034-V1";
  await db.collection("annual_allocations").doc(allocId).set({
    allocationId: allocId,
    academicYear: "2033-2034",
    academicYearKey: "2033-2034",
    effectiveFrom: "2033-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc_2033.xlsx" },
    extractedRoutes: [
      { proposedRouteId: "PROUTE-1", routeName: "Route 1", rawBusRef: "BUS-01", rawDriverId: "DRV-NEW", rawStops: [{ stopName: "M.G. Point", order: 1 }] },
    ],
    matchingResults: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1",
        driverMatch: { status: "MATCHED", matchedDriverId: newUid },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
        stopMatches: [{ rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" }],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });

  const adminCtx = { uid: "admin-uid", name: "Admin" };
  await processRunAllocationValidation(db, { allocationId: allocId }, adminCtx);
  await processApproveAnnualAllocation(db, { allocationId: allocId, expectedVersion: 1, confirmed: true }, adminCtx);
  await processPublishAnnualAllocation(db, { allocationId: allocId, publicationId: "PUB-M9-1" }, adminCtx, { rtdb });

  const publishedEpoch = (await rtdb.ref("bus_operators/BUS-01/operatorEpoch").once("value")).val();

  // Clear old driver's RTDB assignedBusId (simulating reassignment sync)
  await rtdb.ref(`users/${oldUid}/assignedBusId`).set(null);

  const oldToken = oldAcc.idToken;
  const newToken = newAcc.idToken;
  const tempToken = tempAcc.idToken;

  // 1. Old driver telemetry to BUS-01 MUST be rejected by RTDB rules
  const oldWriteStatus = await rtdbPut(
    "live_locations/BUS-01",
    { busId: "BUS-01", latitude: 15.14, longitude: 76.93, trackingStatus: "ACTIVE", lastUpdated: Date.now(), operatorEpoch: publishedEpoch },
    oldToken
  );
  assert.ok(oldWriteStatus === 401 || oldWriteStatus === 403, `Expected old driver rejected, got ${oldWriteStatus}`);

  // 2. New driver telemetry with current epoch MUST succeed (200)
  const newWriteStatus = await rtdbPut(
    "live_locations/BUS-01",
    { busId: "BUS-01", latitude: 15.14, longitude: 76.93, trackingStatus: "ACTIVE", lastUpdated: Date.now(), operatorEpoch: publishedEpoch },
    newToken
  );
  assert.strictEqual(newWriteStatus, 200);

  // 3. Stale operatorEpoch (< publishedEpoch) MUST be rejected
  const staleEpochStatus = await rtdbPut(
    "live_locations/BUS-01",
    { busId: "BUS-01", latitude: 15.15, longitude: 76.94, trackingStatus: "ACTIVE", lastUpdated: Date.now(), operatorEpoch: publishedEpoch - 1 },
    newToken
  );
  assert.ok(staleEpochStatus === 401 || staleEpochStatus === 403, `Expected stale epoch rejected, got ${staleEpochStatus}`);
  console.log("  ✅ 1-3. Old driver & stale operatorEpoch telemetry rejected; new driver accepted");

  // 4. Temporary assignment on BUS-02 remains functional
  const tempWriteStatus = await rtdbPut(
    "live_locations/BUS-02",
    { busId: "BUS-02", latitude: 15.16, longitude: 76.95, trackingStatus: "ACTIVE", lastUpdated: Date.now(), operatorEpoch: 100 },
    tempToken
  );
  assert.strictEqual(tempWriteStatus, 200);
  console.log("  ✅ 4. Active temporary assignment preserved & functional");

  // 5. Student can read public routes/stops/operational_state, CANNOT read annual_allocations
  assert.strictEqual(await fsGet("routes/ROUTE-01", null), 200);
  assert.strictEqual(await fsGet(`annual_allocations/${allocId}`, null), 403);
  const opStateRes = await fetch(`${REST_RTDB}/operational_state/annual_publication.json?ns=demo-fleetx-test-default-rtdb`);
  assert.strictEqual(opStateRes.status, 200);
  const opVal = await opStateRes.json();
  assert.strictEqual(opVal.publicationId, "PUB-M9-1");
  console.log("  ✅ 5. Student public read vs draft isolation verified");

  console.log("ALL M9 APP INTEGRATION TESTS PASSED!");
  rtdb.goOffline();
  await admin.app().delete().catch(() => {});
}

runTests().catch((err) => {
  console.error("M9 Test failed:", err);
  process.exit(1);
});
