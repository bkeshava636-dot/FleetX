const assert = require("assert");
const admin = require("firebase-admin");
const {
  LOCK_DOC_ID,
  evaluatePublicationReadiness,
  processApproveAnnualAllocation,
  acquirePublicationLock,
  verifyFencingToken,
  releasePublicationLock,
  processPublishAnnualAllocation,
} = require("./publicationEngine");
const { processRunAllocationValidation } = require("./validationEngine");

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: "demo-fleetx-test",
    databaseURL: "http://127.0.0.1:9000/?ns=demo-fleetx-test-default-rtdb",
  });
}

const db = admin.firestore();
const rtdb = admin.database();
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
  const b = db.batch();
  snap.docs.forEach((d) => b.delete(d.ref));
  await b.commit();
}

async function runTests() {
  console.log("Running M8 Approval, Locking, Fencing & Recoverable Publication Suite...");

  for (const col of [
    "annual_allocations",
    "allocation_publications",
    "allocation_snapshots",
    "publication_locks",
    "users",
    "buses",
    "stops",
    "routes",
  ]) {
    await clearCollection(col);
  }
  await rtdb.ref().set(null);

  await db.collection("users").doc("admin-uid").set({
    uid: "admin-uid",
    role: "ADMIN",
    active: true,
    name: "Transport Admin",
  });
  await db.collection("users").doc("drv-1").set({
    uid: "drv-1",
    role: "DRIVER",
    active: true,
    name: "Ramesh Kumar",
    permanentDriverId: "DRV-001",
    phoneNumber: "9876543210",
  });
  await db.collection("users").doc("student-1").set({
    uid: "student-1",
    role: "STUDENT",
    active: true,
    name: "Student",
  });
  await db.collection("buses").doc("BUS-01").set({
    busId: "BUS-01",
    busNumber: "1",
    registrationNumber: "KA34AB1001",
    active: true,
    assignmentVersion: 1,
  });
  await db.collection("stops").doc("MSTOP-1").set({
    stopId: "MSTOP-1",
    name: "M.G. Point",
    latitude: 15.1432,
    longitude: 76.9385,
    active: true,
  });

  const allocId = "ALLOC-2032-2033-V1";
  await db.collection("annual_allocations").doc(allocId).set({
    allocationId: allocId,
    academicYear: "2032-2033",
    academicYearKey: "2032-2033",
    effectiveFrom: "2032-08-01",
    status: "REVIEW_REQUIRED",
    version: 1,
    sourceDocument: { documentVersion: 1, fileName: "alloc_2032.xlsx" },
    extractedRoutes: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1 - M.G. Point",
        rawBusRef: "BUS-01",
        rawDriverId: "DRV-001",
        rawStops: [{ stopName: "M.G. Point", order: 1 }],
      },
    ],
    matchingResults: [
      {
        proposedRouteId: "PROUTE-1",
        routeName: "Route 1 - M.G. Point",
        driverMatch: { status: "MATCHED", matchedDriverId: "drv-1" },
        busMatch: { status: "MATCHED", matchedBusId: "BUS-01" },
        stopMatches: [
          { rawStopName: "M.G. Point", order: 1, status: "MATCHED", matchedMasterStopId: "MSTOP-1" },
        ],
      },
    ],
    createdAt: Date.now(),
    updatedAt: Date.now(),
    createdBy: "admin-uid",
  });

  const adminCtx = { uid: "admin-uid", name: "Transport Admin" };

  // 1-10: Readiness checks (unvalidated -> NOT_READY; validated -> READY_FOR_APPROVAL)
  const notReady = await evaluatePublicationReadiness(db, allocId);
  assert.strictEqual(notReady.status, "NOT_READY");

  await processRunAllocationValidation(db, { allocationId: allocId }, adminCtx);
  const ready = await evaluatePublicationReadiness(db, allocId);
  assert.strictEqual(ready.status, "READY_FOR_APPROVAL");
  console.log("  ✅ 1-10. Readiness checks (NOT_READY -> READY_FOR_APPROVAL) verified");

  // 11-15 & 40: Approval checks & cannot publish without approval
  await assert.rejects(
    () => processPublishAnnualAllocation(db, { allocationId: allocId }, adminCtx, { rtdb }),
    /explicitly APPROVED/
  );
  await assert.rejects(
    () =>
      processApproveAnnualAllocation(
        db,
        { allocationId: allocId, expectedVersion: 99, confirmed: true },
        adminCtx
      ),
    /Version mismatch/
  );
  const approveRes = await processApproveAnnualAllocation(
    db,
    { allocationId: allocId, expectedVersion: 1, confirmed: true, warningsAcknowledged: true },
    adminCtx
  );
  assert.strictEqual(approveRes.success, true);
  assert.strictEqual(approveRes.approvalRecord.status, "APPROVED");

  // Duplicate approval rejected
  await assert.rejects(
    () =>
      processApproveAnnualAllocation(
        db,
        { allocationId: allocId, expectedVersion: 1, confirmed: true },
        adminCtx
      ),
    /already approved/
  );
  console.log("  ✅ 11-15 & 40. Explicit approval, version check & duplicate prevention verified");

  // 16-21: Transactional Locking & Monotonic Fencing Tokens
  const lock1 = await acquirePublicationLock(db, {
    allocationId: allocId,
    allocationVersion: 1,
    uid: "admin-1",
    name: "Admin 1",
    ttlMs: 5000,
    now: 1000,
  });
  assert.strictEqual(lock1.fencingToken, 1);

  await assert.rejects(
    () =>
      acquirePublicationLock(db, {
        allocationId: allocId,
        allocationVersion: 1,
        uid: "admin-2",
        name: "Admin 2",
        ttlMs: 5000,
        now: 2000,
      }),
    /currently held/
  );

  // Expired lock recovery increments fencingToken to 2; old token=1 is rejected
  const lock2 = await acquirePublicationLock(db, {
    allocationId: allocId,
    allocationVersion: 1,
    uid: "admin-2",
    name: "Admin 2",
    ttlMs: 60000,
    now: 10000,
  });
  assert.strictEqual(lock2.fencingToken, 2);
  await assert.rejects(() => verifyFencingToken(db, 1, 10005), /Stale or superseded/);
  await releasePublicationLock(db, 2, "RELEASED");
  console.log("  ✅ 16-21. Publication lock, contention, expiry recovery & monotonic fencing verified");

  // 22-30: Partial Failure (Firestore succeeds, RTDB fails) -> RECOVERY_REQUIRED -> Retry Idempotent -> PUBLISHED
  const pubId = "PUB-TEST-2032-1";
  await assert.rejects(
    () =>
      processPublishAnnualAllocation(
        db,
        { allocationId: allocId, publicationId: pubId },
        adminCtx,
        { rtdb, injectFailureStage: "RTDB_PUBLISHING" }
      ),
    /Simulated RTDB failure/
  );

  const partialPub = (await db.collection("allocation_publications").doc(pubId).get()).data();
  assert.strictEqual(partialPub.publicationStatus, "RECOVERY_REQUIRED");
  assert.strictEqual(partialPub.firestorePublished, true);
  assert.strictEqual(partialPub.rtdbPublished, false);
  assert.strictEqual(partialPub.failedStage, "RTDB_PUBLISHING");

  // Allocation is NOT marked PUBLISHED while RTDB failed
  const allocDuringRecovery = (await db.collection("annual_allocations").doc(allocId).get()).data();
  assert.strictEqual(allocDuringRecovery.status, "APPROVED");

  // Retry same publicationId -> resumes at RTDB stage and completes!
  const retryRes = await processPublishAnnualAllocation(
    db,
    { allocationId: allocId, publicationId: pubId },
    adminCtx,
    { rtdb }
  );
  assert.strictEqual(retryRes.success, true);
  assert.strictEqual(retryRes.publication.publicationStatus, "PUBLISHED");
  assert.strictEqual(retryRes.publication.firestorePublished, true);
  assert.strictEqual(retryRes.publication.rtdbPublished, true);

  // Idempotent duplicate replay returns existing PUBLISHED record
  const replayRes = await processPublishAnnualAllocation(
    db,
    { allocationId: allocId, publicationId: pubId },
    adminCtx,
    { rtdb }
  );
  assert.strictEqual(replayRes.idempotentReplay, true);
  console.log("  ✅ 22-30. Partial failure recovery, RTDB consistency & idempotent replay verified");

  // 31-35: Immutable Snapshot & Operational Compatibility
  const snapDoc = (await db.collection("allocation_snapshots").doc(`SNAP-${pubId}`).get()).data();
  assert.strictEqual(snapDoc.academicYear, "2032-2033");
  assert.strictEqual(snapDoc.routes[0].routeId, "ROUTE-01");
  assert.strictEqual(snapDoc.routes[0].stops[0].masterStopId, "MSTOP-1");

  const liveRoute = (await db.collection("routes").doc("ROUTE-01").get()).data();
  assert.strictEqual(liveRoute.busId, "BUS-01");
  assert.strictEqual(liveRoute.stops[0].masterStopId, "MSTOP-1");

  const rtdbOpState = (await rtdb.ref("operational_state/annual_publication").once("value")).val();
  assert.strictEqual(rtdbOpState.publicationId, pubId);
  assert.strictEqual(rtdbOpState.academicYear, "2032-2033");
  console.log("  ✅ 31-35. Immutable snapshot, Firestore routes & RTDB operational_state verified");

  // 36-39: Firestore security rules on publication_locks & allocation_snapshots
  const adminToken = makeJwtToken("admin-uid", "ADMIN");
  const driverToken = makeJwtToken("drv-1", "DRIVER");
  const studentToken = makeJwtToken("student-1", "STUDENT");

  assert.strictEqual(await restRequest("GET", `publication_locks/${LOCK_DOC_ID}`, null, adminToken), 200);
  assert.strictEqual(await restRequest("GET", `publication_locks/${LOCK_DOC_ID}`, null, driverToken), 403);
  assert.strictEqual(await restRequest("GET", `publication_locks/${LOCK_DOC_ID}`, null, studentToken), 403);
  assert.strictEqual(
    await restRequest("PATCH", `publication_locks/${LOCK_DOC_ID}`, { fields: { fencingToken: { integerValue: "999" } } }, adminToken),
    403
  );
  assert.strictEqual(await restRequest("GET", `allocation_snapshots/SNAP-${pubId}`, null, adminToken), 200);
  assert.strictEqual(await restRequest("GET", `allocation_snapshots/SNAP-${pubId}`, null, studentToken), 403);
  assert.strictEqual(
    await restRequest("PATCH", `allocation_snapshots/SNAP-${pubId}`, { fields: { academicYear: { stringValue: "hack" } } }, adminToken),
    403
  );
  console.log("  ✅ 36-39. Lock, fencing token & snapshot security rules verified");

  console.log("ALL 40 M8 APPROVAL & PUBLICATION TESTS PASSED!");
  rtdb.goOffline();
  await admin.app().delete().catch(() => {});
}

runTests().catch((err) => {
  console.error("M8 Test failed:", err);
  process.exit(1);
});
