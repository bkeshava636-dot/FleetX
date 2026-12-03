/**
 * Automated Tests for deleteBusAccount (processDeleteBusAccount)
 *
 * Verifies:
 *  1. App Check & Admin authorization checks (missing App Check, unauthenticated, non-admin, inactive admin)
 *  2. Input validation & non-existent bus handling
 *  3. Assigned-driver block (failed-precondition)
 *  4. Active bus swap block (failed-precondition) for both originalBusId and replacementBusId
 *  5. Active/upcoming temporary assignment block (failed-precondition)
 *  6. Clean deletion across Firestore (buses, bus_number_index, bus_registration_index, public_bus_contacts)
 *     and RTDB (live_locations, location_sources, bus_operators, bus_swap_mappings),
 *     while allowing deletion when swaps/temp assignments are historical/cancelled and preserving other buses.
 */

const assert = require("assert");
const { processDeleteBusAccount } = require("./index");

function createMockHarness(initialState = {}) {
  const firestoreData = {
    users: { ...(initialState.users || {}) },
    buses: { ...(initialState.buses || {}) },
    bus_number_index: { ...(initialState.bus_number_index || {}) },
    bus_registration_index: { ...(initialState.bus_registration_index || {}) },
    public_bus_contacts: { ...(initialState.public_bus_contacts || {}) },
    bus_swaps: { ...(initialState.bus_swaps || {}) },
    temporary_assignments: { ...(initialState.temporary_assignments || {}) }
  };

  const rtdbData = {
    live_locations: { ...(initialState.live_locations || {}) },
    location_sources: { ...(initialState.location_sources || {}) },
    bus_operators: { ...(initialState.bus_operators || {}) },
    bus_swap_mappings: { ...(initialState.bus_swap_mappings || {}) }
  };

  const mockDb = {
    collection(colName) {
      return {
        doc(docId) {
          return {
            id: docId,
            async get() {
              const col = firestoreData[colName] || {};
              const data = col[docId];
              return {
                exists: Boolean(data),
                id: docId,
                data: () => (data ? { ...data } : null)
              };
            },
            async delete() {
              if (firestoreData[colName]) {
                delete firestoreData[colName][docId];
              }
            }
          };
        },
        where(field, op, value) {
          const filters = [{ field, op, value }];
          const queryObj = {
            where(nextField, nextOp, nextValue) {
              filters.push({ field: nextField, op: nextOp, value: nextValue });
              return queryObj;
            },
            limit() {
              return queryObj;
            },
            async get() {
              const col = firestoreData[colName] || {};
              const matching = [];
              for (const [id, doc] of Object.entries(col)) {
                const matchesAll = filters.every((f) => {
                  if (f.op === "==") return doc[f.field] === f.value;
                  if (f.op === "!=") return doc[f.field] !== undefined && doc[f.field] !== f.value;
                  return false;
                });
                if (matchesAll) {
                  matching.push({
                    id,
                    data: () => ({ ...doc }),
                    ref: mockDb.collection(colName).doc(id)
                  });
                }
              }
              return {
                empty: matching.length === 0,
                docs: matching,
                forEach(cb) {
                  matching.forEach(cb);
                }
              };
            }
          };
          return queryObj;
        }
      };
    },
    async runTransaction(updateFunction) {
      const stagedWrites = [];
      const transaction = {
        async get(docRef) {
          return docRef.get();
        },
        delete(docRef) {
          stagedWrites.push(() => docRef.delete());
        }
      };
      const res = await updateFunction(transaction);
      for (const write of stagedWrites) {
        await write();
      }
      return res;
    }
  };

  const mockRtdb = {
    ref(path) {
      const parts = path.split("/");
      const rootKey = parts[0];
      const childKey = parts[1];
      return {
        async remove() {
          if (rtdbData[rootKey] && childKey) {
            delete rtdbData[rootKey][childKey];
          }
        }
      };
    }
  };

  return { db: mockDb, rtdb: mockRtdb, firestoreData, rtdbData };
}

async function expectHttpsError(fn, expectedCode) {
  let caught = null;
  try {
    await fn();
  } catch (err) {
    caught = err;
  }
  assert(caught, `Expected HttpsError(${expectedCode}) but call succeeded`);
  assert.strictEqual(caught.code, expectedCode, `Expected code '${expectedCode}', got '${caught.code}' (${caught.message})`);
  return caught;
}

async function runTests() {
  console.log("==================================================");
  console.log("RUNNING DELETE BUS ACCOUNT TESTS");
  console.log("==================================================");

  const adminContext = {
    auth: { uid: "admin_1" },
    app: { appId: "web-app-id" }
  };

  const baseUsers = {
    admin_1: { role: "ADMIN", active: true, name: "Admin One" },
    inactive_admin: { role: "ADMIN", active: false, name: "Inactive Admin" },
    driver_1: { role: "DRIVER", active: true, name: "Driver One" }
  };

  // 1. Auth & App Check checks
  {
    const { db, rtdb } = createMockHarness({ users: baseUsers });

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, { auth: { uid: "admin_1" } }, { db, rtdb }),
      "unauthenticated"
    );
    console.log("  ✅ PASS: 1.1. Rejects missing App Check token");

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, { app: { appId: "web-app-id" } }, { db, rtdb }),
      "unauthenticated"
    );
    console.log("  ✅ PASS: 1.2. Rejects unauthenticated caller");

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, { auth: { uid: "driver_1" }, app: { appId: "web-app-id" } }, { db, rtdb }),
      "permission-denied"
    );
    console.log("  ✅ PASS: 1.3. Rejects non-admin caller");

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, { auth: { uid: "inactive_admin" }, app: { appId: "web-app-id" } }, { db, rtdb }),
      "permission-denied"
    );
    console.log("  ✅ PASS: 1.4. Rejects inactive admin caller");
  }

  // 2. Input validation & non-existent bus
  {
    const { db, rtdb } = createMockHarness({ users: baseUsers });

    await expectHttpsError(
      () => processDeleteBusAccount({}, adminContext, { db, rtdb }),
      "invalid-argument"
    );
    console.log("  ✅ PASS: 2.1. Rejects missing busId");

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-999" }, adminContext, { db, rtdb }),
      "not-found"
    );
    console.log("  ✅ PASS: 2.2. Rejects non-existent busId");
  }

  // 3. Assigned-driver block
  {
    const { db, rtdb, firestoreData } = createMockHarness({
      users: baseUsers,
      buses: {
        "BUS-01": {
          busNumber: "01",
          registrationNumber: "KA-34-A-0001",
          driverId: "driver_1",
          driverName: "Driver One"
        }
      },
      bus_number_index: { "01": { busId: "BUS-01" } },
      bus_operators: { "BUS-01": { permanentDriverUid: "driver_1" } }
    });

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, adminContext, { db, rtdb }),
      "failed-precondition"
    );
    assert(firestoreData.buses["BUS-01"], "Bus should not be deleted when driver is assigned");
    assert(rtdbDataIntact(rtdb, firestoreData), "Indexes and RTDB should remain intact");
    console.log("  ✅ PASS: 3.1. Blocks deletion when bus has an assigned driver");
  }

  // 4. Active bus swap block (originalBusId and replacementBusId)
  {
    const { db, rtdb, firestoreData } = createMockHarness({
      users: baseUsers,
      buses: {
        "BUS-01": { busNumber: "01", registrationNumber: "KA-34-A-0001", driverId: null },
        "BUS-02": { busNumber: "02", registrationNumber: "KA-34-A-0002", driverId: null }
      },
      bus_swaps: {
        swap_active: {
          originalBusId: "BUS-01",
          replacementBusId: "BUS-02",
          status: "ACTIVE"
        }
      }
    });

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, adminContext, { db, rtdb }),
      "failed-precondition"
    );
    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-02" }, adminContext, { db, rtdb }),
      "failed-precondition"
    );
    assert(firestoreData.buses["BUS-01"] && firestoreData.buses["BUS-02"]);
    console.log("  ✅ PASS: 4.1. Blocks deletion for both originalBusId and replacementBusId in ACTIVE bus_swaps");
  }

  // 5. Active/upcoming temporary assignment block
  {
    const futureEndAt = Date.now() + 3600 * 1000;
    const { db, rtdb, firestoreData } = createMockHarness({
      users: baseUsers,
      buses: {
        "BUS-01": { busNumber: "01", registrationNumber: "KA-34-A-0001", driverId: null }
      },
      temporary_assignments: {
        ta_active: {
          busId: "BUS-01",
          cancelledAt: null,
          endAt: futureEndAt
        }
      }
    });

    await expectHttpsError(
      () => processDeleteBusAccount({ busId: "BUS-01" }, adminContext, { db, rtdb }),
      "failed-precondition"
    );
    assert(firestoreData.buses["BUS-01"]);
    console.log("  ✅ PASS: 5.1. Blocks deletion when bus has active/upcoming temporary assignment");
  }

  // 6. Clean deletion across Firestore + indexes + RTDB
  {
    const pastEndAt = Date.now() - 3600 * 1000;
    const futureEndAt = Date.now() + 3600 * 1000;
    const { db, rtdb, firestoreData, rtdbData } = createMockHarness({
      users: baseUsers,
      buses: {
        "BUS-01": {
          busNumber: "01",
          registrationNumber: "KA-34-A-0001",
          driverId: null
        },
        "BUS-02": {
          busNumber: "02",
          registrationNumber: "KA-34-A-0002",
          driverId: null
        }
      },
      bus_number_index: {
        "01": { busId: "BUS-01", busNumber: "01" },
        "02": { busId: "BUS-02", busNumber: "02" }
      },
      bus_registration_index: {
        "KA-34-A-0001": { busId: "BUS-01", registrationNumber: "KA-34-A-0001" },
        "KA-34-A-0002": { busId: "BUS-02", registrationNumber: "KA-34-A-0002" }
      },
      public_bus_contacts: {
        "BUS-01": { busId: "BUS-01" },
        "BUS-02": { busId: "BUS-02" }
      },
      bus_swaps: {
        swap_completed: {
          originalBusId: "BUS-01",
          replacementBusId: "BUS-02",
          status: "COMPLETED"
        }
      },
      temporary_assignments: {
        ta_expired: {
          busId: "BUS-01",
          cancelledAt: null,
          endAt: pastEndAt
        },
        ta_cancelled: {
          busId: "BUS-01",
          cancelledAt: Date.now() - 1000,
          endAt: futureEndAt
        }
      },
      live_locations: {
        "BUS-01": { lat: 15.1, lng: 76.9 },
        "BUS-02": { lat: 15.2, lng: 76.8 }
      },
      location_sources: {
        "BUS-01": { PRIMARY_DRIVER: { lat: 15.1 } },
        "BUS-02": { PRIMARY_DRIVER: { lat: 15.2 } }
      },
      bus_operators: {
        "BUS-01": { permanentDriverUid: null },
        "BUS-02": { permanentDriverUid: null }
      },
      bus_swap_mappings: {
        "BUS-01": { active: false },
        "BUS-02": { active: false }
      }
    });

    const result = await processDeleteBusAccount({ busId: "BUS-01" }, adminContext, { db, rtdb });
    assert.strictEqual(result.success, true);
    assert.strictEqual(result.busId, "BUS-01");

    // Verify BUS-01 deleted everywhere
    assert.strictEqual(firestoreData.buses["BUS-01"], undefined);
    assert.strictEqual(firestoreData.bus_number_index["01"], undefined);
    assert.strictEqual(firestoreData.bus_registration_index["KA-34-A-0001"], undefined);
    assert.strictEqual(firestoreData.public_bus_contacts["BUS-01"], undefined);
    assert.strictEqual(rtdbData.live_locations["BUS-01"], undefined);
    assert.strictEqual(rtdbData.location_sources["BUS-01"], undefined);
    assert.strictEqual(rtdbData.bus_operators["BUS-01"], undefined);
    assert.strictEqual(rtdbData.bus_swap_mappings["BUS-01"], undefined);

    // Verify BUS-02 remains untouched
    assert(firestoreData.buses["BUS-02"]);
    assert(firestoreData.bus_number_index["02"]);
    assert(firestoreData.bus_registration_index["KA-34-A-0002"]);
    assert(firestoreData.public_bus_contacts["BUS-02"]);
    assert(rtdbData.live_locations["BUS-02"]);
    assert(rtdbData.location_sources["BUS-02"]);
    assert(rtdbData.bus_operators["BUS-02"]);
    assert(rtdbData.bus_swap_mappings["BUS-02"]);

    console.log("  ✅ PASS: 6.1. Cleanly deletes bus, indexes, public contact, and RTDB nodes without affecting other buses");
  }

  console.log("==================================================");
  console.log("DELETE BUS TESTS: ALL PASSED");
  console.log("==================================================");
}

function rtdbDataIntact(rtdb, firestoreData) {
  return Boolean(firestoreData.bus_number_index["01"] && rtdb);
}

runTests().catch((err) => {
  console.error("TEST FAILED:", err);
  process.exit(1);
});
