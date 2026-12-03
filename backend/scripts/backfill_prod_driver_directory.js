/**
 * Production-Only `public_driver_directory` Backfill Script (Dry-run by default)
 *
 * Purpose:
 *   Idempotently populates `public_driver_directory` in `college-bus-tracker-prod`
 *   from active `DRIVER` documents in `/users`, publishing ONLY minimal non-PII fields:
 *     - driverId: user.customId || docId
 *     - driverName: user.name || "Driver"
 *     - assignedBusId: active bus ID (or null if unassigned/inactive)
 *     - active: true
 *     - updatedAt: timestamp (ms)
 *
 * Safety Invariants:
 *   - Hard-locked to `college-bus-tracker-prod` ONLY.
 *   - Default mode is strictly DRY-RUN. Pass `--execute` to write to production.
 *   - Never writes phone numbers, emails, recovery emails, or credentials.
 *   - Never logs personal information (logs doc IDs and counts only).
 *
 * Usage:
 *   node backend/scripts/backfill_prod_driver_directory.js            # Dry-run
 *   node backend/scripts/backfill_prod_driver_directory.js --execute  # Execute (when approved)
 */

const { execSync } = require("child_process");
const https = require("https");

const ALLOWED_PROJECT_ID = "college-bus-tracker-prod";
const BASE_PATH = `/v1/projects/${ALLOWED_PROJECT_ID}/databases/(default)/documents`;
const isExecute = process.argv.includes("--execute");

function assertProdProject() {
  const envProj =
    process.env.GCLOUD_PROJECT ||
    process.env.GOOGLE_CLOUD_PROJECT ||
    process.env.FIREBASE_PROJECT_ID;
  if (envProj && envProj !== ALLOWED_PROJECT_ID) {
    throw new Error(`Refusing to run: env project '${envProj}' != '${ALLOWED_PROJECT_ID}'`);
  }
}

function httpsJson(method, path, token, body = null) {
  return new Promise((resolve, reject) => {
    const req = https.request(
      {
        hostname: "firestore.googleapis.com",
        port: 443,
        path,
        method,
        headers: {
          Authorization: `Bearer ${token}`,
          ...(body ? { "Content-Type": "application/json" } : {}),
        },
        family: 4,
      },
      (res) => {
        let d = "";
        res.on("data", (c) => (d += c));
        res.on("end", () => {
          resolve({ status: res.statusCode, ok: res.statusCode >= 200 && res.statusCode < 300, text: d });
        });
      }
    );
    req.on("error", reject);
    if (body) req.write(body);
    req.end();
  });
}

async function listCollection(token, col) {
  const docs = [];
  let pageToken = null;
  do {
    let p = `${BASE_PATH}/${col}?pageSize=300`;
    if (pageToken) p += `&pageToken=${encodeURIComponent(pageToken)}`;
    const res = await httpsJson("GET", p, token);
    if (!res.ok) throw new Error(`List ${col} failed (${res.status}): ${res.text}`);
    const json = JSON.parse(res.text);
    if (Array.isArray(json.documents)) docs.push(...json.documents);
    pageToken = json.nextPageToken || null;
  } while (pageToken);
  return docs;
}

function strVal(field) {
  return field && field.stringValue !== undefined ? String(field.stringValue).trim() : null;
}

function boolVal(field) {
  return field && field.booleanValue !== undefined ? Boolean(field.booleanValue) : null;
}

async function main() {
  assertProdProject();
  const token = execSync("gcloud auth print-access-token", { encoding: "utf8" }).trim();
  if (!token) throw new Error("Unable to acquire gcloud OAuth token");

  console.log("============================================================");
  console.log(`FLEETX PROD DRIVER DIRECTORY BACKFILL (${isExecute ? "EXECUTE" : "DRY-RUN"})`);
  console.log(`Target Project: ${ALLOWED_PROJECT_ID}`);
  console.log("============================================================");

  const [userDocs, busDocs, existingDirDocs] = await Promise.all([
    listCollection(token, "users"),
    listCollection(token, "buses"),
    listCollection(token, "public_driver_directory"),
  ]);

  const activeBusIds = new Set();
  for (const b of busDocs) {
    const id = b.name.split("/").pop();
    const isActive = boolVal((b.fields || {}).active);
    if (isActive !== false) activeBusIds.add(id);
  }

  const existingIds = new Set(existingDirDocs.map((d) => d.name.split("/").pop()));
  console.log(`Before count — public_driver_directory: ${existingDirDocs.length}`);
  console.log(`Total /users docs inspected: ${userDocs.length}`);

  let activeDrivers = 0;
  let toSync = 0;
  let synced = 0;

  for (const u of userDocs) {
    const uid = u.name.split("/").pop();
    const f = u.fields || {};
    if (strVal(f.role) !== "DRIVER" || boolVal(f.active) !== true) continue;
    activeDrivers += 1;

    const rawBus = strVal(f.assignedBusId);
    const assignedBusId = rawBus && activeBusIds.has(rawBus) ? rawBus : null;
    const driverId = strVal(f.customId) || uid;
    const driverName = strVal(f.name) || "Driver";

    toSync += 1;
    if (isExecute) {
      assertProdProject();
      const payload = {
        fields: {
          driverId: { stringValue: driverId },
          driverName: { stringValue: driverName },
          assignedBusId: assignedBusId ? { stringValue: assignedBusId } : { nullValue: null },
          active: { booleanValue: true },
          updatedAt: { integerValue: String(Date.now()) },
        },
      };
      const res = await httpsJson("PATCH", `${BASE_PATH}/public_driver_directory/${uid}`, token, JSON.stringify(payload));
      if (!res.ok) throw new Error(`Failed syncing ${uid} (${res.status}): ${res.text}`);
      synced += 1;
      console.log(`  [SYNCED] uid=${uid} alreadyExisted=${existingIds.has(uid)} hasBus=${Boolean(assignedBusId)}`);
    } else {
      console.log(`  [DRY-RUN] uid=${uid} alreadyExisted=${existingIds.has(uid)} hasBus=${Boolean(assignedBusId)}`);
    }
  }

  const afterDocs = isExecute ? await listCollection(token, "public_driver_directory") : existingDirDocs;
  console.log("------------------------------------------------------------");
  console.log(`Active DRIVER accounts: ${activeDrivers}`);
  console.log(`Candidates to sync: ${toSync}, Synced: ${synced}`);
  console.log(`After count — public_driver_directory: ${afterDocs.length}`);
}

main().catch((e) => {
  console.error("Backfill failed:", e.message);
  process.exit(1);
});
