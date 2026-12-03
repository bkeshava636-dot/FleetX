/**
 * M3 — Annual Allocation Database & Draft Management
 *
 * Core principle:
 * - Drivers (`users/{uid}`), buses (`buses/{busId}`), and stops (`stops/{masterStopId}`)
 *   are permanent master records.
 * - Annual allocations (`annual_allocations/{allocationId}`) are staged, versioned
 *   configurations per academic year.
 * - M3 NEVER modifies live operational Firestore collections (`routes`, `buses`,
 *   `users`, `stops`, `public_*`) or RTDB (`/live_locations`, `/operational_state`).
 */

const ALLOCATION_STATUSES = [
  "DRAFT",
  "PROCESSING",
  "REVIEW_REQUIRED",
  "VALIDATION_PENDING",
  "VALIDATED",
  "APPROVED",
  "PUBLISHED",
  "SUPERSEDED",
  "ARCHIVED",
];

const EDITABLE_STATUSES = [
  "DRAFT",
  "PROCESSING",
  "REVIEW_REQUIRED",
  "VALIDATION_PENDING",
  "VALIDATED",
];

const IMMUTABLE_STATUSES = [
  "APPROVED",
  "PUBLISHED",
  "SUPERSEDED",
  "ARCHIVED",
];

function normalizeAcademicYear(raw) {
  const cleaned = String(raw || "").trim();
  const match = cleaned.match(/^(20\d{2})\s*[-/]\s*(20\d{2}|\d{2})$/);
  if (!match) {
    throw new Error(
      "Academic year must be in YYYY-YYYY or YYYY-YY format (e.g. 2026-2027)."
    );
  }
  const startYear = Number(match[1]);
  const endPart = match[2];
  const endYear =
    endPart.length === 2
      ? Number(`${String(startYear).slice(0, 2)}${endPart}`)
      : Number(endPart);
  if (endYear !== startYear + 1) {
    throw new Error(
      `Academic year end (${endYear}) must be start year + 1 (${startYear + 1}).`
    );
  }
  const academicYear = `${startYear}-${endYear}`;
  return {
    academicYear,
    academicYearKey: academicYear,
  };
}

function isValidIsoDate(value) {
  const s = String(value || "").trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(s)) return false;
  const d = new Date(`${s}T00:00:00Z`);
  return !Number.isNaN(d.getTime()) && d.toISOString().slice(0, 10) === s;
}

function makeAllocationId(academicYearKey, version) {
  return `ALLOC-${academicYearKey}-V${version}`;
}

/**
 * Validates that proposedRoutes only reference existing permanent master records
 * (`buses`, `users` drivers, and `stops`) without modifying any master record.
 */
async function validateProposedRoutesReferences(db, proposedRoutes) {
  if (!Array.isArray(proposedRoutes)) {
    throw new Error("proposedRoutes must be an array.");
  }

  const busIds = new Set();
  const driverIds = new Set();
  const masterStopIds = new Set();

  for (const r of proposedRoutes) {
    if (!r || typeof r !== "object") {
      throw new Error("Each proposed route must be an object.");
    }
    if (r.busId) busIds.add(String(r.busId).trim());
    if (r.driverId) driverIds.add(String(r.driverId).trim());
    if (Array.isArray(r.stops)) {
      for (const s of r.stops) {
        if (!s || !s.masterStopId) {
          throw new Error("Each proposed route stop must reference a masterStopId.");
        }
        masterStopIds.add(String(s.masterStopId).trim());
      }
    }
  }

  for (const busId of busIds) {
    const snap = await db.collection("buses").doc(busId).get();
    if (!snap.exists) {
      throw new Error(`Referenced bus '${busId}' does not exist in buses master.`);
    }
  }

  for (const driverId of driverIds) {
    const snap = await db.collection("users").doc(driverId).get();
    if (!snap.exists || (snap.data() || {}).role !== "DRIVER") {
      throw new Error(`Referenced driver '${driverId}' does not exist as a DRIVER.`);
    }
  }

  for (const stopId of masterStopIds) {
    const snap = await db.collection("stops").doc(stopId).get();
    if (!snap.exists) {
      throw new Error(`Referenced master stop '${stopId}' does not exist in stops master.`);
    }
  }

  return proposedRoutes.map((r, idx) => ({
    proposedRouteId: String(r.proposedRouteId || `PROUTE-${idx + 1}`).trim(),
    routeId: r.routeId ? String(r.routeId).trim() : null,
    routeName: String(r.routeName || `Route ${idx + 1}`).trim(),
    busId: r.busId ? String(r.busId).trim() : null,
    driverId: r.driverId ? String(r.driverId).trim() : null,
    morningStartTime: r.morningStartTime ? String(r.morningStartTime).trim() : null,
    eveningStartTime: r.eveningStartTime ? String(r.eveningStartTime).trim() : null,
    specialInstructions: r.specialInstructions ? String(r.specialInstructions).trim() : null,
    stops: Array.isArray(r.stops)
      ? r.stops.map((s, sIdx) => ({
          masterStopId: String(s.masterStopId).trim(),
          order: Number.isFinite(Number(s.order)) ? Number(s.order) : sIdx + 1,
          morningTime: s.morningTime ? String(s.morningTime).trim() : null,
          eveningTime: s.eveningTime ? String(s.eveningTime).trim() : null,
          notes: s.notes ? String(s.notes).trim() : null,
        }))
      : [],
  }));
}

async function processCreateAnnualAllocationDraft(db, data, adminContext) {
  const { academicYear, academicYearKey } = normalizeAcademicYear(data && data.academicYear);
  const effectiveFrom = String((data && data.effectiveFrom) || "").trim();
  if (!isValidIsoDate(effectiveFrom)) {
    throw new Error("effectiveFrom must be a valid YYYY-MM-DD date.");
  }

  const rawEffectiveTo = data && data.effectiveTo ? String(data.effectiveTo).trim() : "";
  const effectiveTo = rawEffectiveTo || null;
  if (effectiveTo) {
    if (!isValidIsoDate(effectiveTo)) {
      throw new Error("effectiveTo must be a valid YYYY-MM-DD date.");
    }
    if (effectiveTo < effectiveFrom) {
      throw new Error("effectiveTo cannot be earlier than effectiveFrom.");
    }
  }

  const notes = data && data.notes ? String(data.notes).trim() : "";
  const sanitizedRoutes =
    data && Array.isArray(data.proposedRoutes)
      ? await validateProposedRoutesReferences(db, data.proposedRoutes)
      : [];

  const now = Date.now();
  const createdBy = (adminContext && adminContext.uid) || "admin";
  const createdByName = (adminContext && adminContext.name) || "Administrator";

  const created = await db.runTransaction(async (tx) => {
    const existingSnap = await tx.get(
      db.collection("annual_allocations").where("academicYearKey", "==", academicYearKey).limit(1)
    );
    if (!existingSnap.empty) {
      const err = new Error(`Academic year '${academicYear}' already exists.`);
      err.code = "already-exists";
      throw err;
    }

    const version = 1;
    const allocationId = makeAllocationId(academicYearKey, version);
    const ref = db.collection("annual_allocations").doc(allocationId);
    const payload = {
      allocationId,
      academicYear,
      academicYearKey,
      effectiveFrom,
      effectiveTo,
      status: "DRAFT",
      version,
      parentAllocationId: null,
      sourceDocument: null,
      proposedRoutes: sanitizedRoutes,
      notes,
      createdAt: now,
      updatedAt: now,
      createdBy,
      createdByName,
      updatedBy: createdBy,
    };
    tx.set(ref, payload);
    return payload;
  });

  return { success: true, allocation: created };
}

async function processUpdateAnnualAllocationDraft(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  if (!allocationId) {
    throw new Error("allocationId is required.");
  }

  let sanitizedRoutes;
  if (data && data.proposedRoutes !== undefined) {
    sanitizedRoutes = await validateProposedRoutesReferences(db, data.proposedRoutes);
  }

  const now = Date.now();
  const updatedBy = (adminContext && adminContext.uid) || "admin";

  const updated = await db.runTransaction(async (tx) => {
    const ref = db.collection("annual_allocations").doc(allocationId);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      const err = new Error(`Allocation '${allocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }

    const cur = snap.data() || {};
    if (IMMUTABLE_STATUSES.includes(cur.status) || !EDITABLE_STATUSES.includes(cur.status)) {
      const err = new Error(
        `Allocation '${allocationId}' has status '${cur.status}' and cannot be modified. Duplicate it into a new draft version instead.`
      );
      err.code = "failed-precondition";
      throw err;
    }

    const nextEffectiveFrom =
      data.effectiveFrom !== undefined ? String(data.effectiveFrom).trim() : cur.effectiveFrom;
    if (!isValidIsoDate(nextEffectiveFrom)) {
      throw new Error("effectiveFrom must be a valid YYYY-MM-DD date.");
    }

    let nextEffectiveTo = cur.effectiveTo || null;
    if (data.effectiveTo !== undefined) {
      const rawTo = data.effectiveTo ? String(data.effectiveTo).trim() : "";
      nextEffectiveTo = rawTo || null;
    }
    if (nextEffectiveTo) {
      if (!isValidIsoDate(nextEffectiveTo)) {
        throw new Error("effectiveTo must be a valid YYYY-MM-DD date.");
      }
      if (nextEffectiveTo < nextEffectiveFrom) {
        throw new Error("effectiveTo cannot be earlier than effectiveFrom.");
      }
    }

    const patch = {
      effectiveFrom: nextEffectiveFrom,
      effectiveTo: nextEffectiveTo,
      notes: data.notes !== undefined ? String(data.notes || "").trim() : cur.notes || "",
      updatedAt: now,
      updatedBy,
    };
    if (sanitizedRoutes !== undefined) {
      patch.proposedRoutes = sanitizedRoutes;
    }

    tx.update(ref, patch);
    return { ...cur, ...patch };
  });

  return { success: true, allocation: updated };
}

async function processDuplicateAnnualAllocationVersion(db, data, adminContext) {
  const sourceAllocationId =
    data && data.sourceAllocationId ? String(data.sourceAllocationId).trim() : "";
  if (!sourceAllocationId) {
    throw new Error("sourceAllocationId is required.");
  }

  const now = Date.now();
  const createdBy = (adminContext && adminContext.uid) || "admin";
  const createdByName = (adminContext && adminContext.name) || "Administrator";

  const created = await db.runTransaction(async (tx) => {
    const sourceRef = db.collection("annual_allocations").doc(sourceAllocationId);
    const sourceSnap = await tx.get(sourceRef);
    if (!sourceSnap.exists) {
      const err = new Error(`Source allocation '${sourceAllocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }
    const src = sourceSnap.data() || {};

    const yearSnap = await tx.get(
      db.collection("annual_allocations").where("academicYearKey", "==", src.academicYearKey)
    );
    let maxVersion = Number(src.version) || 1;
    for (const d of yearSnap.docs) {
      const v = Number((d.data() || {}).version) || 0;
      if (v > maxVersion) maxVersion = v;
    }

    const nextVersion = maxVersion + 1;
    const newAllocationId = makeAllocationId(src.academicYearKey, nextVersion);
    const newRef = db.collection("annual_allocations").doc(newAllocationId);

    const payload = {
      allocationId: newAllocationId,
      academicYear: src.academicYear,
      academicYearKey: src.academicYearKey,
      effectiveFrom: src.effectiveFrom,
      effectiveTo: src.effectiveTo || null,
      status: "DRAFT",
      version: nextVersion,
      parentAllocationId: src.allocationId,
      sourceDocument: null,
      proposedRoutes: Array.isArray(src.proposedRoutes) ? src.proposedRoutes : [],
      notes:
        data && data.notes !== undefined
          ? String(data.notes || "").trim()
          : src.notes || "",
      createdAt: now,
      updatedAt: now,
      createdBy,
      createdByName,
      updatedBy: createdBy,
    };

    tx.set(newRef, payload);
    return payload;
  });

  return { success: true, allocation: created };
}

async function processArchiveAnnualAllocation(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  if (!allocationId) {
    throw new Error("allocationId is required.");
  }
  const now = Date.now();
  const updatedBy = (adminContext && adminContext.uid) || "admin";

  const archived = await db.runTransaction(async (tx) => {
    const ref = db.collection("annual_allocations").doc(allocationId);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      const err = new Error(`Allocation '${allocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }
    const cur = snap.data() || {};
    if (cur.status === "PUBLISHED" || cur.status === "APPROVED" || cur.status === "SUPERSEDED") {
      const err = new Error(
        `Cannot archive '${cur.status}' allocation '${allocationId}'. Historical published records must be preserved.`
      );
      err.code = "failed-precondition";
      throw err;
    }
    if (cur.status === "ARCHIVED") {
      return cur;
    }
    const patch = {
      status: "ARCHIVED",
      updatedAt: now,
      updatedBy,
    };
    tx.update(ref, patch);
    return { ...cur, ...patch };
  });

  return { success: true, allocation: archived };
}

async function processDeleteAnnualAllocation(db, data, adminContext) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  if (!allocationId) {
    throw new Error("allocationId is required.");
  }

  await db.runTransaction(async (tx) => {
    const ref = db.collection("annual_allocations").doc(allocationId);
    const snap = await tx.get(ref);
    if (!snap.exists) {
      const err = new Error(`Allocation '${allocationId}' not found.`);
      err.code = "not-found";
      throw err;
    }
    const cur = snap.data() || {};
    if (cur.status === "PUBLISHED" || cur.status === "APPROVED" || cur.status === "SUPERSEDED") {
      const err = new Error(
        `Cannot delete '${cur.status}' allocation '${allocationId}'. Historical published records must be preserved.`
      );
      err.code = "failed-precondition";
      throw err;
    }
    tx.delete(ref);
  });

  return { success: true, allocationId };
}

module.exports = {
  ALLOCATION_STATUSES,
  EDITABLE_STATUSES,
  IMMUTABLE_STATUSES,
  normalizeAcademicYear,
  isValidIsoDate,
  makeAllocationId,
  validateProposedRoutesReferences,
  processCreateAnnualAllocationDraft,
  processUpdateAnnualAllocationDraft,
  processDuplicateAnnualAllocationVersion,
  processArchiveAnnualAllocation,
  processDeleteAnnualAllocation,
};
