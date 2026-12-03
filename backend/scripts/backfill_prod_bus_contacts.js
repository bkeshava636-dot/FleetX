/**
 * Production-Only `public_bus_contacts` Backfill Script (Dry-run by default)
 *
 * Purpose:
 *   Idempotently populates `public_bus_contacts/{busId}` in `college-bus-tracker-prod`
 *   using the currently effective active driver (active temporary replacement or permanent
 *   driver) for each active bus, storing ONLY minimal contact fields:
 *     - busId
 *     - driverName
 *     - phoneNumber
 *     - isTemporary
 *     - active: true
 *     - updatedAt: timestamp (ms)
 *
 * Safety Invariants:
 *   - Hard-locked to `college-bus-tracker-prod` ONLY.
 *   - Default mode is strictly DRY-RUN. Pass `--execute` to write to production.
 *   - Never writes email, uid, customId, or unrelated PII.
 *   - Never logs phone numbers or personal information (logs bus IDs, counts, and actions only).
 *
 * Usage:
 *   node backend/scripts/backfill_prod_bus_contacts.js            # Dry-run
 *   node backend/scripts/backfill_prod_bus_contacts.js --execute  # Execute (when approved)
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
        path,
        method,
        headers: {
          Authorization: `Bearer ${token}`,
          "Content-Type": "application/json",
        },
      },
      (res) => {
        let data = "";
        res.on("data", (c) => (data += c));
        res.on("end", () => resolve({ status: res.statusCode, body: data }));
      }
    );
    req.on("error", reject);
    if (body) req.write(body);
    req.end();
  });
}

function fieldStr(fields, key) {
  const f = fields && fields[key];
  return f && f.stringValue !== undefined ? String(f.stringValue).trim() : null;
}

function fieldBool(fields, key, def = false) {
  const f = fields && fields[key];
  return f && f.booleanValue !== undefined ? Boolean(f.booleanValue) : def;
}

function fieldNum(fields, key) {
  const f = fields && fields[key];
  if (!f) return 0;
  if (f.integerValue !== undefined) return Number(f.integerValue);
  if (f.doubleValue !== undefined) return Number(f.doubleValue);
  return 0;
}

async function listCollection(token, col) {
  const docs = [];
  let pageToken = null;
  do {
    let p = `${BASE_PATH}/${col}?pageSize=300`;
    if (pageToken) p += `&pageToken=${encodeURIComponent(pageToken)}`;
    const res = await httpsJson("GET", p, token);
    if (res.status !== 200) throw new Error(`GET ${col} failed: ${res.status} ${res.body}`);
    const json = JSON.parse(res.body);
    if (json.documents) docs.push(...json.documents);
    pageToken = json.nextPageToken || null;
  } while (pageToken);
  return docs;
}

async function main() {
  assertProdProject();
  const mode = isExecute ? "EXECUTE" : "DRY-RUN";
  console.log("============================================================");
  console.log(`FLEETX PROD BUS CONTACTS BACKFILL (${mode})`);
  console.log(`Target Project: ${ALLOWED_PROJECT_ID}`);
  console.log("============================================================");

  const token = execSync("gcloud auth print-access-token", { encoding: "utf8" }).trim();
  if (!token) throw new Error("Unable to acquire gcloud OAuth token");

  const now = Date.now();
  const [busDocs, userDocs, tempDocs, existingContacts] = await Promise.all([
    listCollection(token, "buses"),
    listCollection(token, "users"),
    listCollection(token, "temporary_assignments"),
    listCollection(token, "public_bus_contacts"),
  ]);

  const usersByUid = new Map();
  for (const u of userDocs) {
    usersByUid.set(u.name.split("/").pop(), u.fields || {});
  }

  const activeTempByBus = new Map();
  for (const t of tempDocs) {
    const f = t.fields || {};
    const status = fieldStr(f, "status");
    const cancelledAt = f.cancelledAt && f.cancelledAt.nullValue === undefined ? fieldNum(f, "cancelledAt") : null;
    if (status === "CANCELLED" || cancelledAt !== null) continue;
    const busId = fieldStr(f, "busId");
    const startAt = fieldNum(f, "startAt");
    const endAt = fieldNum(f, "endAt");
    if (busId && now >= startAt && now < endAt) {
      activeTempByBus.set(busId, f);
    }
  }

  const existingByBus = new Map();
  for (const c of existingContacts) {
    existingByBus.set(c.name.split("/").pop(), c.fields || {});
  }

  console.log(`Before count — public_bus_contacts: ${existingByBus.size}`);
  console.log(`Buses inspected: ${busDocs.length}, Users inspected: ${userDocs.length}, Active temp assignments: ${activeTempByBus.size}`);

  let toCreate = 0;
  let toUpdate = 0;
  let toRemove = 0;
  let unchanged = 0;
  const desiredBusIds = new Set();

  for (const b of busDocs) {
    const busId = b.name.split("/").pop();
    const bf = b.fields || {};
    const busActive = fieldBool(bf, "active", true);
    if (!busActive) continue;

    const tempFields = activeTempByBus.get(busId);
    const targetUid = tempFields
      ? fieldStr(tempFields, "replacementDriverUid")
      : fieldStr(bf, "driverId");
    if (!targetUid) continue;

    const uf = usersByUid.get(targetUid);
    if (!uf) continue;
    if (fieldStr(uf, "role") !== "DRIVER" || !fieldBool(uf, "active", false)) continue;

    const phone = fieldStr(uf, "phoneNumber");
    if (!phone) continue;

    const fallbackName = tempFields ? fieldStr(tempFields, "replacementDriverName") : fieldStr(bf, "driverName");
    const driverName = fieldStr(uf, "name") || fallbackName || "Driver";
    const isTemporary = Boolean(tempFields);

    desiredBusIds.add(busId);
    const prev = existingByBus.get(busId);
    const isSame = prev &&
      fieldStr(prev, "driverName") === driverName &&
      fieldStr(prev, "phoneNumber") === phone &&
      fieldBool(prev, "isTemporary", false) === isTemporary &&
      fieldBool(prev, "active", true) === true;

    if (!prev) {
      toCreate++;
      console.log(`  [${mode} CREATE] busId=${busId} isTemporary=${isTemporary}`);
    } else if (!isSame) {
      toUpdate++;
      console.log(`  [${mode} UPDATE] busId=${busId} isTemporary=${isTemporary}`);
    } else {
      unchanged++;
      continue;
    }

    if (isExecute) {
      const payload = {
        fields: {
          busId: { stringValue: busId },
          driverName: { stringValue: driverName },
          phoneNumber: { stringValue: phone },
          isTemporary: { booleanValue: isTemporary },
          active: { booleanValue: true },
          updatedAt: { integerValue: String(now) },
        },
      };
      const res = await httpsJson("PATCH", `${BASE_PATH}/public_bus_contacts/${busId}`, token, JSON.stringify(payload));
      if (res.status !== 200) throw new Error(`PATCH ${busId} failed: ${res.status} ${res.body}`);
    }
  }

  for (const [busId] of existingByBus) {
    if (!desiredBusIds.has(busId)) {
      toRemove++;
      console.log(`  [${mode} REMOVE] busId=${busId}`);
      if (isExecute) {
        const res = await httpsJson("DELETE", `${BASE_PATH}/public_bus_contacts/${busId}`, token);
        if (res.status !== 200) throw new Error(`DELETE ${busId} failed: ${res.status} ${res.body}`);
      }
    }
  }

  console.log("------------------------------------------------------------");
  console.log(`Summary — Create: ${toCreate}, Update: ${toUpdate}, Remove: ${toRemove}, Unchanged: ${unchanged}`);
}

main().catch((err) => {
  console.error("BACKFILL FAILED:", err.message);
  process.exit(1);
});
