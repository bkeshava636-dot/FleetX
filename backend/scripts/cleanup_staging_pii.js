/**
 * Staging-Only Historical Driver PII Cleanup Script (Dry-run by default)
 *
 * Purpose:
 *   Removes legacy/exposed driver phone and email fields from public Firestore
 *   collections in `college-bus-tracker-staging` using Firestore field-mask
 *   deletion (`PATCH` with `updateMask.fieldPaths` and omitted fields):
 *     1. public_driver_directory: contactNumber, phoneNumber, email
 *     2. temporary_assignments: replacementDriverPhone, permanentDriverPhone
 *     3. buses: driverPhone
 *
 * Safety Invariants:
 *   - Hard-locked to `college-bus-tracker-staging` ONLY. Refuses any other project.
 *   - Verifies active Firebase project ID immediately before each collection cleanup.
 *   - Default mode is strictly DRY-RUN. Pass `--execute` to apply updates.
 *   - Never deletes documents, never replaces entire documents, never alters
 *     assignments or driver identities, and never logs field values/phone numbers.
 *   - Idempotent: only updates documents that actually contain target fields.
 *
 * Usage:
 *   node backend/scripts/cleanup_staging_pii.js            # Dry-run
 *   node backend/scripts/cleanup_staging_pii.js --execute  # Execute against staging
 */

const { execSync } = require("child_process");
const https = require("https");

function httpsRequestJson(urlString, { method = "GET", headers = {}, body = null } = {}) {
  return new Promise((resolve, reject) => {
    const url = new URL(urlString);
    const req = https.request(
      {
        hostname: url.hostname,
        port: url.port || 443,
        path: url.pathname + url.search,
        method,
        headers,
        family: 4,
      },
      (res) => {
        let data = "";
        res.on("data", (chunk) => {
          data += chunk;
        });
        res.on("end", () => {
          resolve({ status: res.statusCode, ok: res.statusCode >= 200 && res.statusCode < 300, text: data });
        });
      }
    );
    req.on("error", reject);
    if (body) {
      req.write(body);
    }
    req.end();
  });
}

const ALLOWED_PROJECT_ID = "college-bus-tracker-staging";
const BASE_URL = `https://firestore.googleapis.com/v1/projects/${ALLOWED_PROJECT_ID}/databases/(default)/documents`;
const isExecute = process.argv.includes("--execute");

const TARGET_SPECS = [
  {
    collection: "public_driver_directory",
    fieldsToDelete: ["contactNumber", "phoneNumber", "email"],
    operationalCheckFields: ["driverName"],
  },
  {
    collection: "temporary_assignments",
    fieldsToDelete: ["replacementDriverPhone", "permanentDriverPhone"],
    operationalCheckFields: ["busId", "replacementDriverId", "replacementDriverName", "status"],
  },
  {
    collection: "buses",
    fieldsToDelete: ["driverPhone"],
    operationalCheckFields: ["busNumber"],
  },
];

function assertStagingProject() {
  const envProject =
    process.env.GCLOUD_PROJECT ||
    process.env.GOOGLE_CLOUD_PROJECT ||
    process.env.FIREBASE_PROJECT_ID;
  if (envProject && envProject !== ALLOWED_PROJECT_ID) {
    throw new Error(
      `Refusing to run: environment project '${envProject}' is not '${ALLOWED_PROJECT_ID}'.`
    );
  }
  if (!BASE_URL.includes(`/projects/${ALLOWED_PROJECT_ID}/`)) {
    throw new Error(`Refusing to run: BASE_URL does not target '${ALLOWED_PROJECT_ID}'.`);
  }
}

function getAccessToken() {
  const token = execSync("gcloud auth print-access-token", { encoding: "utf8" }).trim();
  if (!token) {
    throw new Error("Unable to acquire OAuth access token from gcloud CLI.");
  }
  return token;
}

async function listCollectionDocs(token, collection) {
  const docs = [];
  let pageToken = null;
  do {
    const url = new URL(`${BASE_URL}/${collection}`);
    url.searchParams.set("pageSize", "300");
    if (pageToken) {
      url.searchParams.set("pageToken", pageToken);
    }
    const res = await httpsRequestJson(url.toString(), {
      headers: { Authorization: `Bearer ${token}` },
    });
    if (!res.ok) {
      throw new Error(`Failed to list ${collection} (${res.status}): ${res.text}`);
    }
    const json = JSON.parse(res.text);
    if (Array.isArray(json.documents)) {
      docs.push(...json.documents);
    }
    pageToken = json.nextPageToken || null;
  } while (pageToken);
  return docs;
}

async function deleteDocumentFields(token, docName, fieldsToRemove) {
  assertStagingProject();
  if (!docName.startsWith(`projects/${ALLOWED_PROJECT_ID}/databases/(default)/documents/`)) {
    throw new Error(`Refusing to update document outside '${ALLOWED_PROJECT_ID}': ${docName}`);
  }
  const url = new URL(`https://firestore.googleapis.com/v1/${docName}`);
  for (const field of fieldsToRemove) {
    url.searchParams.append("updateMask.fieldPaths", field);
  }
  const res = await httpsRequestJson(url.toString(), {
    method: "PATCH",
    headers: {
      Authorization: `Bearer ${token}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ fields: {} }),
  });
  if (!res.ok) {
    throw new Error(`Failed to patch ${docName} (${res.status}): ${res.text}`);
  }
}

async function processCollection(token, spec) {
  assertStagingProject();
  console.log(`\n[Verify Project] Confirmed active project: ${ALLOWED_PROJECT_ID}`);
  console.log(`[Collection] ${spec.collection} (target fields: ${spec.fieldsToDelete.join(", ")})`);

  const docs = await listCollectionDocs(token, spec.collection);
  let affectedCount = 0;
  let updatedCount = 0;
  let intactOperationalCount = 0;

  for (const doc of docs) {
    const docId = doc.name.split("/").pop();
    const fields = doc.fields || {};
    const presentFields = spec.fieldsToDelete.filter((field) =>
      Object.prototype.hasOwnProperty.call(fields, field)
    );

    const hasOperationalFields = spec.operationalCheckFields.every((field) =>
      Object.prototype.hasOwnProperty.call(fields, field)
    );
    if (hasOperationalFields) {
      intactOperationalCount += 1;
    }

    if (presentFields.length === 0) {
      continue;
    }

    affectedCount += 1;
    if (isExecute) {
      await deleteDocumentFields(token, doc.name, presentFields);
      updatedCount += 1;
      console.log(`  [CLEANED] docId=${docId} removedFields=[${presentFields.join(", ")}]`);
    } else {
      console.log(`  [DRY-RUN] docId=${docId} wouldRemove=[${presentFields.join(", ")}]`);
    }
  }

  console.log(
    `[Summary] ${spec.collection}: totalDocs=${docs.length}, docsWithTargetFields=${affectedCount}, cleaned=${updatedCount}, operationalFieldsIntact=${intactOperationalCount}`
  );

  return {
    collection: spec.collection,
    totalDocs: docs.length,
    affectedCount,
    updatedCount,
    intactOperationalCount,
  };
}

async function main() {
  assertStagingProject();
  const token = getAccessToken();

  console.log("============================================================");
  console.log(
    `FLEETX STAGING PII CLEANUP (${isExecute ? "EXECUTE MODE" : "DRY-RUN MODE"})`
  );
  console.log(`Target Project: ${ALLOWED_PROJECT_ID}`);
  console.log("============================================================");

  const results = [];
  for (const spec of TARGET_SPECS) {
    results.push(await processCollection(token, spec));
  }

  console.log("\n============================================================");
  console.log("FINAL CLEANUP SUMMARY");
  console.log("============================================================");
  for (const res of results) {
    console.log(
      `${res.collection}: total=${res.totalDocs}, matching=${res.affectedCount}, updated=${res.updatedCount}, operationalIntact=${res.intactOperationalCount}`
    );
  }
}

main().catch((err) => {
  console.error("Cleanup script failed:", err.message);
  process.exit(1);
});
