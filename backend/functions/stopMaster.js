/**
 * M2 — Permanent Stop Master, Matching & Idempotent Migration Engine
 *
 * Core principle:
 * - Stop identity (`stops/{masterStopId}`) and coordinates are permanent master data.
 * - Route assignments and stop sequences (`routes/{routeId}.stops`) remain route-specific
 *   and reference `masterStopId` while preserving existing embedded fields for compatibility.
 */

function normalizeStopName(name) {
  return String(name || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, " ")
    .trim();
}

function makeMasterStopSlug(normalizedName) {
  const slug = String(normalizedName || "stop")
    .toUpperCase()
    .replace(/[^A-Z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
  return `MSTOP-${slug || "UNNAMED"}`;
}

function parseCoordinateValue(value) {
  if (value === null || value === undefined) return NaN;
  if (typeof value === "boolean") return NaN;
  if (typeof value === "string") {
    const trimmed = value.trim();
    if (!trimmed) return NaN;
    return Number(trimmed);
  }
  if (typeof value === "number") return value;
  return NaN;
}

function hasValidCoordinates(stop) {
  if (!stop) return false;
  if (stop.visibleOnMap === false) return false;
  const lat = parseCoordinateValue(stop.latitude);
  const lng = parseCoordinateValue(stop.longitude);
  if (!Number.isFinite(lat) || !Number.isFinite(lng)) return false;
  if (lat === 0 && lng === 0) return false;
  return lat >= -90 && lat <= 90 && lng >= -180 && lng <= 180;
}

function haversineDistanceMeters(lat1, lng1, lat2, lng2) {
  const R = 6371000;
  const toRad = (deg) => (deg * Math.PI) / 180;
  const dLat = toRad(lat2 - lat1);
  const dLng = toRad(lng2 - lng1);
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
  return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}

function bigramSimilarity(a, b) {
  const s1 = normalizeStopName(a);
  const s2 = normalizeStopName(b);
  if (!s1 || !s2) return 0;
  if (s1 === s2) return 1;
  if (s1.length < 2 || s2.length < 2) return 0;

  const map1 = new Map();
  for (let i = 0; i < s1.length - 1; i++) {
    const bg = s1.slice(i, i + 2);
    map1.set(bg, (map1.get(bg) || 0) + 1);
  }
  let intersection = 0;
  for (let i = 0; i < s2.length - 1; i++) {
    const bg = s2.slice(i, i + 2);
    const count = map1.get(bg) || 0;
    if (count > 0) {
      map1.set(bg, count - 1);
      intersection++;
    }
  }
  return (2 * intersection) / (s1.length - 1 + (s2.length - 1));
}

/**
 * Matches an extracted/input stop against the Permanent Stop Master list.
 * Priority:
 * 1. Exact masterStopId (1.00, auto)
 * 2. Exact name (0.98, auto if unique)
 * 3. Alias match (0.95, auto if unique)
 * 4. Normalized name (0.92, auto if unique)
 * 5. Fuzzy similarity >= 0.78 (requires admin confirmation)
 * 6. No match (0.00, new stop candidate)
 */
function matchStopCandidate(candidate, masterStops) {
  const inputId = candidate && candidate.masterStopId ? String(candidate.masterStopId).trim() : "";
  const inputName = candidate && candidate.name ? String(candidate.name).trim() : "";
  const inputNorm = normalizeStopName(inputName);
  const stops = Array.isArray(masterStops) ? masterStops : [];

  if (inputId) {
    const exactId = stops.find((s) => s.stopId === inputId || s.masterStopId === inputId);
    if (exactId) {
      return {
        status: "AUTO_MATCH",
        matchType: "EXACT_ID",
        confidence: 1.0,
        matchedStop: exactId,
        candidates: [exactId],
        requiresConfirmation: false,
      };
    }
  }

  if (inputName) {
    const lower = inputName.toLowerCase();
    const exactNameMatches = stops.filter((s) => String(s.name || "").trim().toLowerCase() === lower);
    if (exactNameMatches.length === 1) {
      return {
        status: "AUTO_MATCH",
        matchType: "EXACT_NAME",
        confidence: 0.98,
        matchedStop: exactNameMatches[0],
        candidates: exactNameMatches,
        requiresConfirmation: false,
      };
    }
    if (exactNameMatches.length > 1) {
      return {
        status: "AMBIGUOUS",
        matchType: "EXACT_NAME_MULTIPLE",
        confidence: 0.7,
        matchedStop: null,
        candidates: exactNameMatches,
        requiresConfirmation: true,
      };
    }
  }

  if (inputNorm) {
    const aliasMatches = stops.filter(
      (s) =>
        Array.isArray(s.aliases) &&
        s.aliases.some((al) => normalizeStopName(al) === inputNorm)
    );
    if (aliasMatches.length === 1) {
      return {
        status: "AUTO_MATCH",
        matchType: "ALIAS_MATCH",
        confidence: 0.95,
        matchedStop: aliasMatches[0],
        candidates: aliasMatches,
        requiresConfirmation: false,
      };
    }
    if (aliasMatches.length > 1) {
      return {
        status: "AMBIGUOUS",
        matchType: "ALIAS_MULTIPLE",
        confidence: 0.65,
        matchedStop: null,
        candidates: aliasMatches,
        requiresConfirmation: true,
      };
    }

    const normMatches = stops.filter((s) => normalizeStopName(s.normalizedName || s.name) === inputNorm);
    if (normMatches.length === 1) {
      return {
        status: "AUTO_MATCH",
        matchType: "NORMALIZED_NAME",
        confidence: 0.92,
        matchedStop: normMatches[0],
        candidates: normMatches,
        requiresConfirmation: false,
      };
    }
    if (normMatches.length > 1) {
      return {
        status: "AMBIGUOUS",
        matchType: "NORMALIZED_MULTIPLE",
        confidence: 0.6,
        matchedStop: null,
        candidates: normMatches,
        requiresConfirmation: true,
      };
    }

    // Fuzzy similarity — NEVER auto-merge; always requires admin confirmation
    const fuzzyScored = stops
      .map((s) => ({
        stop: s,
        score: bigramSimilarity(inputNorm, s.normalizedName || s.name),
      }))
      .filter((x) => x.score >= 0.78)
      .sort((a, b) => b.score - a.score)
      .slice(0, 5);

    if (fuzzyScored.length > 0) {
      return {
        status: "NEEDS_REVIEW",
        matchType: "FUZZY_SIMILARITY",
        confidence: Number(fuzzyScored[0].score.toFixed(2)),
        matchedStop: null,
        candidates: fuzzyScored.map((x) => x.stop),
        requiresConfirmation: true,
      };
    }
  }

  return {
    status: "NEW_STOP",
    matchType: "NO_MATCH",
    confidence: 0,
    matchedStop: null,
    candidates: [],
    requiresConfirmation: true,
  };
}

/**
 * Builds a deterministic, idempotent migration plan from `routes/{routeId}.stops`
 * into `stops/{masterStopId}` without modifying Firestore.
 */
function buildStopMigrationPlan(routes, existingMasterStops = [], now = Date.now()) {
  const masterMap = new Map();
  for (const m of existingMasterStops) {
    if (m && m.stopId) {
      masterMap.set(m.stopId, { ...m });
    }
  }

  let totalEmbeddedStops = 0;
  let coordinateBearingStops = 0;
  let missingCoordinateStops = 0;
  let mergedDuplicateCount = 0;
  const ambiguousDuplicates = [];
  const potentialFuzzyDuplicates = [];
  const routeUpdates = [];
  const newMasterStops = new Map();

  for (const route of routes) {
    const routeId = route.routeId;
    const rawStops = Array.isArray(route.stops) ? route.stops : [];
    let routeChanged = false;
    const updatedStops = rawStops.map((s) => {
      totalEmbeddedStops++;
      const hasCoords = hasValidCoordinates(s);
      if (hasCoords) coordinateBearingStops++;
      else missingCoordinateStops++;

      const name = String(s.name || s.stopName || "").trim() || `Stop ${s.stopId || ""}`.trim();
      const norm = normalizeStopName(name);
      const lat = hasCoords ? parseCoordinateValue(s.latitude) : null;
      const lng = hasCoords ? parseCoordinateValue(s.longitude) : null;

      // If route stop already has a valid masterStopId in masterMap, preserve it
      if (s.masterStopId && masterMap.has(s.masterStopId)) {
        return { ...s, masterStopId: s.masterStopId };
      }

      // Find existing master stop with same normalizedName
      const sameNorm = [...masterMap.values(), ...newMasterStops.values()].filter(
        (m) => m.normalizedName === norm
      );

      let chosenMaster = null;
      if (sameNorm.length > 0) {
        if (!hasCoords) {
          // Reuse first master stop if incoming has no coords, or flag if >1
          chosenMaster = sameNorm[0];
          if (sameNorm.length > 1) {
            ambiguousDuplicates.push({ routeId, stopId: s.stopId, name, reason: "MULTIPLE_NORM_MATCHES_NO_COORDS" });
          } else {
            mergedDuplicateCount++;
          }
        } else {
          // Check physical proximity (<= 150m) before merging
          const closeMatch = sameNorm.find(
            (m) =>
              !hasValidCoordinates(m) ||
              haversineDistanceMeters(lat, lng, m.latitude, m.longitude) <= 150
          );
          if (closeMatch) {
            chosenMaster = closeMatch;
            mergedDuplicateCount++;
          } else {
            // Same name but >150m apart — do NOT merge; create separate stop and flag ambiguous
            ambiguousDuplicates.push({
              routeId,
              stopId: s.stopId,
              name,
              lat,
              lng,
              reason: "SAME_NAME_DIFFERENT_COORDINATES_GT_150M",
            });
          }
        }
      }

      if (!chosenMaster) {
        const baseId = makeMasterStopSlug(norm);
        let candidateId = baseId;
        let suffix = 2;
        while (masterMap.has(candidateId) || newMasterStops.has(candidateId)) {
          candidateId = `${baseId}-${suffix++}`;
        }
        chosenMaster = {
          stopId: candidateId,
          name,
          normalizedName: norm,
          aliases: [],
          legacyStopIds: s.stopId ? [String(s.stopId)] : [],
          latitude: hasCoords ? lat : null,
          longitude: hasCoords ? lng : null,
          address: "",
          active: s.active !== false,
          needsReview: !hasCoords || sameNorm.length > 0,
          reviewReason: !hasCoords
            ? "MISSING_COORDINATES"
            : sameNorm.length > 0
              ? "SAME_NAME_DIFFERENT_COORDINATES"
              : null,
          createdAt: now,
          updatedAt: now,
        };
        newMasterStops.set(candidateId, chosenMaster);
      } else {
        // Record alias/legacyStopId without overwriting existing valid coordinates
        if (s.stopId && Array.isArray(chosenMaster.legacyStopIds) && !chosenMaster.legacyStopIds.includes(String(s.stopId))) {
          chosenMaster.legacyStopIds.push(String(s.stopId));
        }
        if (name !== chosenMaster.name && Array.isArray(chosenMaster.aliases) && !chosenMaster.aliases.includes(name)) {
          chosenMaster.aliases.push(name);
        }
        if (!hasValidCoordinates(chosenMaster) && hasCoords) {
          chosenMaster.latitude = lat;
          chosenMaster.longitude = lng;
          chosenMaster.needsReview = false;
          chosenMaster.reviewReason = null;
        }
      }

      if (s.masterStopId !== chosenMaster.stopId) {
        routeChanged = true;
      }
      return {
        ...s,
        masterStopId: chosenMaster.stopId,
      };
    });

    if (routeChanged) {
      routeUpdates.push({
        routeId,
        stops: updatedStops,
      });
    }
  }

  // Detect potential fuzzy duplicates across distinct normalized names
  const allProposed = [...masterMap.values(), ...newMasterStops.values()];
  for (let i = 0; i < allProposed.length; i++) {
    for (let j = i + 1; j < allProposed.length; j++) {
      const a = allProposed[i];
      const b = allProposed[j];
      if (a.normalizedName === b.normalizedName) continue;
      const sim = bigramSimilarity(a.normalizedName, b.normalizedName);
      if (sim >= 0.8) {
        potentialFuzzyDuplicates.push({
          stopA: a.stopId,
          nameA: a.name,
          stopB: b.stopId,
          nameB: b.name,
          similarity: Number(sim.toFixed(2)),
        });
      }
    }
  }

  return {
    summary: {
      totalRoutes: routes.length,
      totalEmbeddedStops,
      proposedMasterStops: allProposed.length,
      newMasterStopsCount: newMasterStops.size,
      coordinateBearingStops,
      missingCoordinateStops,
      mergedDuplicateCount,
      potentialFuzzyDuplicatesCount: potentialFuzzyDuplicates.length,
      ambiguousDuplicatesCount: ambiguousDuplicates.length,
      routesToUpdateCount: routeUpdates.length,
    },
    newMasterStops: [...newMasterStops.values()],
    ambiguousDuplicates,
    potentialFuzzyDuplicates,
    routeUpdates,
  };
}

/**
 * Executes or dry-runs the idempotent migration against Firestore.
 */
async function executeStopMigration(db, { dryRun = true } = {}) {
  const [routesSnap, stopsSnap] = await Promise.all([
    db.collection("routes").get(),
    db.collection("stops").get(),
  ]);

  const routes = routesSnap.docs.map((d) => ({ routeId: d.id, ...(d.data() || {}) }));
  const existingMasterStops = stopsSnap.docs.map((d) => ({ stopId: d.id, ...(d.data() || {}) }));

  const plan = buildStopMigrationPlan(routes, existingMasterStops, Date.now());
  if (dryRun) {
    return { dryRun: true, ...plan };
  }

  // Write in chunks <= 400 per WriteBatch
  const ops = [];
  for (const stop of plan.newMasterStops) {
    ops.push({ type: "set", ref: db.collection("stops").doc(stop.stopId), data: stop });
  }
  for (const ru of plan.routeUpdates) {
    ops.push({ type: "update", ref: db.collection("routes").doc(ru.routeId), data: { stops: ru.stops } });
  }

  for (let i = 0; i < ops.length; i += 400) {
    const batch = db.batch();
    for (const op of ops.slice(i, i + 400)) {
      if (op.type === "set") batch.set(op.ref, op.data);
      else batch.update(op.ref, op.data);
    }
    await batch.commit();
  }

  return {
    dryRun: false,
    summary: plan.summary,
    ambiguousDuplicates: plan.ambiguousDuplicates,
    potentialFuzzyDuplicates: plan.potentialFuzzyDuplicates,
  };
}

module.exports = {
  normalizeStopName,
  makeMasterStopSlug,
  hasValidCoordinates,
  haversineDistanceMeters,
  bigramSimilarity,
  matchStopCandidate,
  buildStopMigrationPlan,
  executeStopMigration,
};
