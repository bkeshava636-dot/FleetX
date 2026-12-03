/**
 * M4 — PDF/Excel Extraction, OCR & AI Structured Parsing
 *
 * Extracts proposed annual bus allocations (bus, driver, stops, timings, notes)
 * from uploaded PDF, Excel (.xlsx/.xls), or CSV documents into staged
 * `annual_allocations/{allocationId}` drafts with confidence scoring and
 * structured error/warning reporting.
 *
 * Boundaries:
 * - Does NOT perform M5 entity matching against `users`, `buses`, or `stops`.
 * - Does NOT modify live operational Firestore collections or RTDB.
 * - Never overwrites `PUBLISHED`, `APPROVED`, `SUPERSEDED`, or `ARCHIVED` allocations.
 */

const pdfParse = require("pdf-parse");
const XLSX = require("xlsx");
const { EDITABLE_STATUSES, IMMUTABLE_STATUSES } = require("./annualAllocation");

const MAX_DOCUMENT_BYTES = 15 * 1024 * 1024; // 15 MB

function detectDocumentType(fileName, mimeType) {
  const name = String(fileName || "").trim().toLowerCase();
  const mime = String(mimeType || "").trim().toLowerCase();
  if (name.endsWith(".pdf") || mime === "application/pdf") return "PDF";
  if (
    name.endsWith(".xlsx") ||
    name.endsWith(".xls") ||
    mime === "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" ||
    mime === "application/vnd.ms-excel"
  ) {
    return "EXCEL";
  }
  if (name.endsWith(".csv") || mime === "text/csv") return "CSV";
  return null;
}

function splitStopsList(rawStops) {
  if (Array.isArray(rawStops)) {
    return rawStops.map((s) => String(s || "").trim()).filter(Boolean);
  }
  const text = String(rawStops || "").trim();
  if (!text) return [];
  const sep = text.includes("->")
    ? "->"
    : text.includes("|")
      ? "|"
      : text.includes(";")
        ? ";"
        : ",";
  return text
    .split(sep)
    .map((s) => s.replace(/^\d+[.)]\s*/, "").trim())
    .filter(Boolean);
}

function scoreExtractedRoute(route) {
  let score = 0.25;
  const warnings = [];
  if (route.routeName && route.routeName.length >= 2) score += 0.2;
  else warnings.push("Missing route name.");

  if (route.rawBusRef) score += 0.2;
  else warnings.push("Missing bus number/ID.");

  if (route.rawDriverName || route.rawDriverPhone || route.rawDriverId) score += 0.15;
  else warnings.push("Missing driver name, phone, or ID.");

  if (Array.isArray(route.rawStops) && route.rawStops.length > 0) score += 0.2;
  else warnings.push("No stops extracted for this route.");

  return {
    confidence: Number(Math.min(1, score).toFixed(2)),
    warnings,
  };
}

function normalizeHeaderKey(key) {
  return String(key || "")
    .trim()
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "_");
}

function pickField(rowObj, candidates) {
  for (const key of candidates) {
    if (rowObj[key] !== undefined && String(rowObj[key]).trim() !== "") {
      return String(rowObj[key]).trim();
    }
  }
  return "";
}

/**
 * Parses Excel (.xlsx/.xls) or CSV buffer into extracted route records.
 */
function extractFromSpreadsheetBuffer(buffer, docType = "EXCEL") {
  const workbook = XLSX.read(buffer, { type: "buffer" });
  const sheetNames = Array.isArray(workbook.SheetNames) ? workbook.SheetNames : [];
  if (sheetNames.length === 0) {
    return {
      extractionMethod: docType === "CSV" ? "CSV_PARSER" : "XLSX_PARSER",
      extractedRoutes: [],
      extractionWarnings: [],
      extractionErrors: ["Spreadsheet contains no sheets."],
      overallConfidence: 0,
    };
  }

  const routeMap = new Map();
  const extractionWarnings = [];
  let totalRows = 0;

  for (const sheetName of sheetNames) {
    const sheet = workbook.Sheets[sheetName];
    const rawRows = XLSX.utils.sheet_to_json(sheet, { defval: "" });
    if (!Array.isArray(rawRows) || rawRows.length === 0) {
      extractionWarnings.push(`Sheet '${sheetName}' has no data rows.`);
      continue;
    }
    totalRows += rawRows.length;

    rawRows.forEach((row, idx) => {
      const normRow = {};
      for (const [k, v] of Object.entries(row || {})) {
        normRow[normalizeHeaderKey(k)] = v;
      }

    const routeName = pickField(normRow, [
      "route",
      "route_name",
      "routename",
      "route_no",
      "route_number",
      "route_id",
    ]);
    const rawBusRef = pickField(normRow, [
      "bus",
      "bus_no",
      "bus_number",
      "bus_id",
      "vehicle",
      "vehicle_no",
      "registration",
    ]);
    const rawDriverName = pickField(normRow, [
      "driver",
      "driver_name",
      "drivername",
    ]);
    const rawDriverPhone = pickField(normRow, [
      "phone",
      "mobile",
      "driver_phone",
      "driver_mobile",
      "contact",
    ]);
    const rawDriverId = pickField(normRow, [
      "driver_id",
      "permanent_driver_id",
      "emp_id",
    ]);
    const stopsCell = pickField(normRow, [
      "stops",
      "stop_list",
      "stop_names",
      "route_stops",
    ]);
    const singleStopCell = pickField(normRow, ["stop", "stop_name"]);
    const morningStartTime = pickField(normRow, [
      "morning",
      "morning_time",
      "morning_start",
      "start_time",
    ]);
    const eveningStartTime = pickField(normRow, [
      "evening",
      "evening_time",
      "evening_start",
    ]);
    const specialInstructions = pickField(normRow, [
      "notes",
      "instructions",
      "special_instructions",
      "remarks",
    ]);

    if (!routeName && !rawBusRef && !stopsCell && !singleStopCell) {
      extractionWarnings.push(`Row ${idx + 2}: skipped empty/unrecognized row.`);
      return;
    }

    const groupKey = (routeName || rawBusRef || `ROW-${idx + 1}`).toLowerCase();
    if (!routeMap.has(groupKey)) {
      routeMap.set(groupKey, {
        proposedRouteId: `PROUTE-${routeMap.size + 1}`,
        routeName: routeName || `Route ${routeMap.size + 1}`,
        rawBusRef: rawBusRef || null,
        rawDriverName: rawDriverName || null,
        rawDriverPhone: rawDriverPhone || null,
        rawDriverId: rawDriverId || null,
        morningStartTime: morningStartTime || null,
        eveningStartTime: eveningStartTime || null,
        specialInstructions: specialInstructions || null,
        rawStops: [],
      });
    }

    const entry = routeMap.get(groupKey);
    if (!entry.rawBusRef && rawBusRef) entry.rawBusRef = rawBusRef;
    if (!entry.rawDriverName && rawDriverName) entry.rawDriverName = rawDriverName;
    if (!entry.rawDriverPhone && rawDriverPhone) entry.rawDriverPhone = rawDriverPhone;
    if (!entry.rawDriverId && rawDriverId) entry.rawDriverId = rawDriverId;

    const parsedStops = stopsCell
      ? splitStopsList(stopsCell)
      : singleStopCell
        ? [singleStopCell]
        : [];
      for (const sName of parsedStops) {
        entry.rawStops.push({
          stopName: sName,
          order: entry.rawStops.length + 1,
          morningTime: null,
          eveningTime: null,
        });
      }
    });
  }

  if (totalRows === 0) {
    return {
      extractionMethod: docType === "CSV" ? "CSV_PARSER" : "XLSX_PARSER",
      extractedRoutes: [],
      extractionWarnings,
      extractionErrors: ["Spreadsheet has no data rows."],
      overallConfidence: 0,
    };
  }

  const extractedRoutes = [...routeMap.values()].map((r) => {
    const scored = scoreExtractedRoute(r);
    return {
      ...r,
      confidence: scored.confidence,
      warnings: scored.warnings,
    };
  });

  const overallConfidence =
    extractedRoutes.length > 0
      ? Number(
          (
            extractedRoutes.reduce((sum, r) => sum + r.confidence, 0) /
            extractedRoutes.length
          ).toFixed(2)
        )
      : 0;

  return {
    extractionMethod: docType === "CSV" ? "CSV_PARSER" : "XLSX_PARSER",
    extractedRoutes,
    extractionWarnings,
    extractionErrors:
      extractedRoutes.length === 0 ? ["No valid route allocation rows found in spreadsheet."] : [],
    overallConfidence,
  };
}

/**
 * Deterministic parser for text extracted from PDFs.
 * Supports pipe-delimited single-line records and multi-line route blocks.
 */
function parseAllocationText(rawText) {
  const lines = String(rawText || "")
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter(Boolean);

  const routes = [];
  let current = null;

  const flushCurrent = () => {
    if (!current) return;
    const scored = scoreExtractedRoute(current);
    routes.push({
      ...current,
      confidence: scored.confidence,
      warnings: scored.warnings,
    });
    current = null;
  };

  for (const line of lines) {
    // Pattern 1: Pipe-delimited line e.g. "Route 1 | Bus: BUS-01 | Driver: Ramesh (9876543210) | Stops: A, B"
    if (line.includes("|") && /route/i.test(line)) {
      flushCurrent();
      const parts = line.split("|").map((p) => p.trim());
      const item = {
        proposedRouteId: `PROUTE-${routes.length + 1}`,
        routeName: parts[0].replace(/^route\s*[:\-]?\s*/i, "").trim() || `Route ${routes.length + 1}`,
        rawBusRef: null,
        rawDriverName: null,
        rawDriverPhone: null,
        rawDriverId: null,
        morningStartTime: null,
        eveningStartTime: null,
        specialInstructions: null,
        rawStops: [],
      };
      for (const part of parts.slice(1)) {
        if (/^bus\s*[:\-]/i.test(part)) {
          item.rawBusRef = part.replace(/^bus\s*[:\-]\s*/i, "").trim();
        } else if (/^driver\s*[:\-]/i.test(part)) {
          const drv = part.replace(/^driver\s*[:\-]\s*/i, "").trim();
          const phoneMatch = drv.match(/(\+?\d[\d\s\-]{8,14}\d)/);
          if (phoneMatch) {
            item.rawDriverPhone = phoneMatch[1].replace(/\s+/g, "");
            item.rawDriverName = drv.replace(phoneMatch[0], "").replace(/[()]/g, "").trim() || null;
          } else {
            item.rawDriverName = drv;
          }
        } else if (/^morning\s*[:\-]/i.test(part)) {
          item.morningStartTime = part.replace(/^morning\s*[:\-]\s*/i, "").trim();
        } else if (/^evening\s*[:\-]/i.test(part)) {
          item.eveningStartTime = part.replace(/^evening\s*[:\-]\s*/i, "").trim();
        } else if (/^stops?\s*[:\-]/i.test(part)) {
          const stopNames = splitStopsList(part.replace(/^stops?\s*[:\-]\s*/i, ""));
          item.rawStops = stopNames.map((sName, idx) => ({
            stopName: sName,
            order: idx + 1,
            morningTime: null,
            eveningTime: null,
          }));
        } else if (/^(notes?|instructions?)\s*[:\-]/i.test(part)) {
          item.specialInstructions = part.replace(/^(notes?|instructions?)\s*[:\-]\s*/i, "").trim();
        }
      }
      const scored = scoreExtractedRoute(item);
      routes.push({ ...item, confidence: scored.confidence, warnings: scored.warnings });
      continue;
    }

    // Pattern 2: Multi-line route block
    if (/^route\s*[:\-]/i.test(line)) {
      flushCurrent();
      current = {
        proposedRouteId: `PROUTE-${routes.length + 1}`,
        routeName: line.replace(/^route\s*[:\-]\s*/i, "").trim() || `Route ${routes.length + 1}`,
        rawBusRef: null,
        rawDriverName: null,
        rawDriverPhone: null,
        rawDriverId: null,
        morningStartTime: null,
        eveningStartTime: null,
        specialInstructions: null,
        rawStops: [],
      };
      continue;
    }

    if (current) {
      if (/^bus\s*[:\-]/i.test(line)) {
        current.rawBusRef = line.replace(/^bus\s*[:\-]\s*/i, "").trim();
      } else if (/^driver\s*[:\-]/i.test(line)) {
        const drv = line.replace(/^driver\s*[:\-]\s*/i, "").trim();
        const phoneMatch = drv.match(/(\+?\d[\d\s\-]{8,14}\d)/);
        if (phoneMatch) {
          current.rawDriverPhone = phoneMatch[1].replace(/\s+/g, "");
          current.rawDriverName = drv.replace(phoneMatch[0], "").replace(/[()]/g, "").trim() || null;
        } else {
          current.rawDriverName = drv;
        }
      } else if (/^morning\s*[:\-]/i.test(line)) {
        current.morningStartTime = line.replace(/^morning\s*[:\-]\s*/i, "").trim();
      } else if (/^evening\s*[:\-]/i.test(line)) {
        current.eveningStartTime = line.replace(/^evening\s*[:\-]\s*/i, "").trim();
      } else if (/^stops?\s*[:\-]/i.test(line)) {
        const stopNames = splitStopsList(line.replace(/^stops?\s*[:\-]\s*/i, ""));
        for (const sName of stopNames) {
          current.rawStops.push({
            stopName: sName,
            order: current.rawStops.length + 1,
            morningTime: null,
            eveningTime: null,
          });
        }
      } else if (/^(notes?|instructions?)\s*[:\-]/i.test(line)) {
        current.specialInstructions = line.replace(/^(notes?|instructions?)\s*[:\-]\s*/i, "").trim();
      }
    }
  }

  flushCurrent();
  if (routes.length > 0) {
    return routes;
  }

  // Pattern 3: Tabular Bus Route Sheets (e.g., "REGULAR BUS ROUTE FOR THE YEAR ..." with "BUS NO." & "Driver Name:")
  if (/REGULAR\s+BUS\s+ROUTE/i.test(rawText) && /Driver\s+Name\s*:/i.test(rawText)) {
    const pageBlocks = String(rawText)
      .split(/--\s*\d+\s+of\s+\d+\s*--/i)
      .map((b) => b.trim())
      .filter((b) => /Driver\s+Name\s*:/i.test(b));

    for (const block of pageBlocks) {
      const busMatch =
        block.match(/BUS\s*NO\.?\s*[\r\n]+\s*(\d{1,2})\b/i) ||
        block.match(/\b(\d{1,2})\s*[\r\n]+\s*BUS\s*NO\.?/i);
      const busNum = busMatch ? String(busMatch[1] || busMatch[2]).padStart(2, "0") : null;

      const drvMatch = block.match(/Driver\s+Name\s*:\s*([^\r\n,]+?)\s*[,\-]\s*Mobile\s*No\s*:\s*(\+?\d{8,14})/i);
      const rawDriverName = drvMatch ? drvMatch[1].trim() : null;
      const rawDriverPhone = drvMatch ? drvMatch[2].trim() : null;

      // Isolate the schedule table between "From Time" header and footer
      const tableStart = block.search(/From\s+Time\s+From\s+Time/i);
      const tableSlice = tableStart >= 0 ? block.slice(tableStart) : block;
      const tableEnd = tableSlice.search(/(?:Return\s+to|Parking\s*[@a]|Signature\s+of\s+the\s+Director)/i);
      const rawTable = (tableEnd >= 0 ? tableSlice.slice(tableStart >= 0 ? 0 : 0, tableEnd) : tableSlice)
        .replace(/^From\s+Time\s+From\s+Time/i, "")
        .trim();

      // Normalize multiline cells into single spaces, then split at each row index + morning stop + morning time
      const compact = rawTable.replace(/\r?\n+/g, " ").replace(/\s{2,}/g, " ").trim();
      const rowRegex = /(?:^|\s)(\d{1,2})\s+(.+?)\s+(\d{1,2}[:.]\d{2}\s*(?:AM|PM))\b/gi;
      const matches = [];
      let m;
      while ((m = rowRegex.exec(compact)) !== null) {
        matches.push({
          sl: Number(m[1]),
          rawStop: m[2].trim(),
          morningTime: m[3].replace(/\s+/g, "").replace(".", ":"),
          matchStart: m.index,
          matchEnd: m.index + m[0].length,
        });
      }

      const normParserStop = (s) =>
        String(s || "")
          .trim()
          .toLowerCase()
          .replace(/[^a-z0-9]+/g, " ")
          .trim();

      // Extract right-hand evening column cells from the slices between consecutive morning row matches
      const eveningEntries = [];
      for (let i = 0; i < matches.length; i++) {
        const nextStart = i + 1 < matches.length ? matches[i + 1].matchStart : compact.length;
        const rightCell = compact.slice(matches[i].matchEnd, nextStart).trim();
        if (!rightCell) continue;
        const evMatch = rightCell.match(/^(.+?)\s+(\d{1,2}[:.]\d{2}\s*(?:AM|PM))\b/i);
        if (evMatch) {
          const evStop = evMatch[1].replace(/\s+/g, " ").trim();
          const evTime = evMatch[2].replace(/\s+/g, "").replace(".", ":");
          eveningEntries.push({
            stopName: evStop,
            norm: normParserStop(evStop),
            eveningTime: evTime,
            used: false,
          });
        }
      }

      const rawStops = [];
      for (let i = 0; i < matches.length; i++) {
        const stopName = matches[i].rawStop.replace(/\s+/g, " ").trim();
        if (!stopName || /^departure/i.test(stopName)) continue;
        const mNorm = normParserStop(stopName);
        const mTight = mNorm.replace(/\s+/g, "");
        let evEntry = eveningEntries.find((ev) => !ev.used && ev.norm === mNorm);
        if (!evEntry) {
          evEntry = eveningEntries.find((ev) => !ev.used && ev.norm.replace(/\s+/g, "") === mTight);
        }
        if (!evEntry && /^(?:arrival to )?bitm$/i.test(stopName)) {
          evEntry = eveningEntries.find((ev) => !ev.used && /^departure\s+(?:from\s+)?bitm$/i.test(ev.stopName));
        }
        if (evEntry) evEntry.used = true;
        rawStops.push({
          stopName,
          order: rawStops.length + 1,
          morningTime: matches[i].morningTime,
          eveningTime: evEntry ? evEntry.eveningTime : null,
        });
      }

      const depMatch = compact.match(/Departure\s+(?:from\s+)?BITM\s+(\d{1,2}[:.]\d{2}\s*(?:AM|PM))/i);
      const eveningStartTime = depMatch ? depMatch[1].replace(/\s+/g, "").replace(".", ":") : null;
      const morningStartTime = rawStops.length > 0 ? rawStops[0].morningTime : null;

      const noteMatch = block.match(/(?:Note\s*:[^\r\n]+|(?:Return\s+to|Parking\s*[@a])[^\r\n]+)/i);
      const firstStopName = rawStops.length > 0 ? rawStops[0].stopName : `Route ${busNum || routes.length + 1}`;
      const routeName = busNum ? `Route ${busNum}: ${firstStopName} -> BITM` : `${firstStopName} -> BITM`;

      const item = {
        proposedRouteId: busNum ? `PROUTE-${busNum}` : `PROUTE-${routes.length + 1}`,
        routeName,
        rawBusRef: busNum ? `BUS-${busNum}` : null,
        rawDriverName,
        rawDriverPhone,
        rawDriverId: null,
        morningStartTime,
        eveningStartTime,
        specialInstructions: noteMatch ? noteMatch[0].trim() : null,
        rawStops,
      };
      const scored = scoreExtractedRoute(item);
      routes.push({ ...item, confidence: scored.confidence, warnings: scored.warnings });
    }
  }

  return routes;
}

/**
 * Calls Gemini 2.5 Flash for OCR (scanned PDF) and/or AI structured extraction
 * when GEMINI_API_KEY is configured.
 */
async function callGeminiExtraction({ buffer, mimeType, extractedText, apiKey, timeoutMs = 30000 }) {
  const key = apiKey || process.env.GEMINI_API_KEY;
  if (!key) {
    return null;
  }

  const prompt =
    "Extract college bus annual allocation routes from this document into JSON with shape: " +
    "{ routes: [{ routeName, rawBusRef, rawDriverName, rawDriverPhone, rawDriverId, morningStartTime, eveningStartTime, specialInstructions, rawStops: [{ stopName, order, morningTime, eveningTime }] }], warnings: string[] }. " +
    "Preserve exact names and numbers; return empty array if none found.";

  const parts = [{ text: prompt }];
  if (extractedText && extractedText.trim().length >= 40) {
    parts.push({ text: `Document text:\n${extractedText.slice(0, 30000)}` });
  } else if (buffer && mimeType === "application/pdf") {
    parts.push({
      inlineData: {
        mimeType: "application/pdf",
        data: buffer.toString("base64"),
      },
    });
  }

  const endpoint = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${encodeURIComponent(key)}`;
  const res = await fetch(endpoint, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    signal: AbortSignal.timeout(timeoutMs),
    body: JSON.stringify({
      contents: [{ role: "user", parts }],
      generationConfig: {
        responseMimeType: "application/json",
        temperature: 0.1,
      },
    }),
  });

  if (!res.ok) {
    const errText = await res.text().catch(() => "");
    throw new Error(`Gemini extraction failed (${res.status}): ${errText.slice(0, 200)}`);
  }

  const body = await res.json();
  const rawJsonText =
    body &&
    body.candidates &&
    body.candidates[0] &&
    body.candidates[0].content &&
    body.candidates[0].content.parts &&
    body.candidates[0].content.parts[0] &&
    body.candidates[0].content.parts[0].text;

  if (!rawJsonText) {
    throw new Error("Gemini returned empty extraction payload.");
  }

  let parsed;
  try {
    parsed = JSON.parse(rawJsonText);
  } catch {
    throw new Error("Gemini returned invalid JSON payload.");
  }
  const rawRoutes = Array.isArray(parsed.routes) ? parsed.routes : [];
  const extractedRoutes = rawRoutes.map((r, idx) => {
    const item = {
      proposedRouteId: `PROUTE-${idx + 1}`,
      routeName: String(r.routeName || `Route ${idx + 1}`).trim(),
      rawBusRef: r.rawBusRef ? String(r.rawBusRef).trim() : null,
      rawDriverName: r.rawDriverName ? String(r.rawDriverName).trim() : null,
      rawDriverPhone: r.rawDriverPhone ? String(r.rawDriverPhone).trim() : null,
      rawDriverId: r.rawDriverId ? String(r.rawDriverId).trim() : null,
      morningStartTime: r.morningStartTime ? String(r.morningStartTime).trim() : null,
      eveningStartTime: r.eveningStartTime ? String(r.eveningStartTime).trim() : null,
      specialInstructions: r.specialInstructions ? String(r.specialInstructions).trim() : null,
      rawStops: Array.isArray(r.rawStops)
        ? r.rawStops.map((s, sIdx) => ({
            stopName: String((s && s.stopName) || s || "").trim(),
            order: Number.isFinite(Number(s && s.order)) ? Number(s.order) : sIdx + 1,
            morningTime: s && s.morningTime ? String(s.morningTime).trim() : null,
            eveningTime: s && s.eveningTime ? String(s.eveningTime).trim() : null,
          })).filter((s) => s.stopName)
        : [],
    };
    const scored = scoreExtractedRoute(item);
    return { ...item, confidence: scored.confidence, warnings: scored.warnings };
  });

  return {
    extractedRoutes,
    warnings: Array.isArray(parsed.warnings) ? parsed.warnings.map(String) : [],
  };
}

async function extractPdfText(buffer) {
  if (typeof pdfParse === "function") {
    const res = await pdfParse(buffer);
    return String((res && res.text) || "").trim();
  }
  if (pdfParse && typeof pdfParse.PDFParse === "function") {
    const parser = new pdfParse.PDFParse({ data: buffer });
    try {
      const res = await parser.getText();
      return String((res && res.text) || "").trim();
    } finally {
      if (typeof parser.destroy === "function") {
        await parser.destroy().catch(() => {});
      }
    }
  }
  throw new Error("Unsupported pdf-parse module interface.");
}

async function extractFromPdfBuffer(buffer, { aiExtractor } = {}) {
  const text = await extractPdfText(buffer);
  const isScannedPdf = text.length < 40;

  if (!isScannedPdf) {
    const routes = parseAllocationText(text);
    if (routes.length > 0) {
      const overallConfidence = Number(
        (routes.reduce((sum, r) => sum + r.confidence, 0) / routes.length).toFixed(2)
      );
      return {
        extractionMethod: "PDF_TEXT_PARSER",
        ocrUsed: false,
        aiUsed: false,
        extractedRoutes: routes,
        extractionWarnings: [],
        extractionErrors: [],
        overallConfidence,
      };
    }
  }

  // Fallback to OCR / AI extraction for scanned PDFs or unstructured text PDFs
  const extractor = aiExtractor || callGeminiExtraction;
  let aiRes = null;
  let aiError = null;
  try {
    aiRes = await extractor({
      buffer,
      mimeType: "application/pdf",
      extractedText: text,
    });
  } catch (err) {
    aiError = err && err.message ? err.message : "AI/OCR extraction failed.";
  }

  if (aiError) {
    return {
      extractionMethod: isScannedPdf ? "PDF_OCR_AI_ERROR" : "PDF_TEXT_AI_ERROR",
      ocrUsed: isScannedPdf,
      aiUsed: true,
      extractedRoutes: [],
      extractionWarnings: [],
      extractionErrors: [aiError],
      overallConfidence: 0,
    };
  }

  if (aiRes && Array.isArray(aiRes.extractedRoutes)) {
    const routes = aiRes.extractedRoutes;
    const overallConfidence =
      routes.length > 0
        ? Number((routes.reduce((sum, r) => sum + r.confidence, 0) / routes.length).toFixed(2))
        : 0;
    return {
      extractionMethod: isScannedPdf ? "PDF_OCR_AI" : "PDF_TEXT_AI",
      ocrUsed: isScannedPdf,
      aiUsed: true,
      extractedRoutes: routes,
      extractionWarnings: aiRes.warnings || [],
      extractionErrors:
        routes.length === 0 ? ["AI/OCR extraction returned no route records."] : [],
      overallConfidence,
    };
  }

  return {
    extractionMethod: isScannedPdf ? "PDF_SCANNED_OCR_REQUIRED" : "PDF_TEXT_PARSER",
    ocrUsed: false,
    aiUsed: false,
    extractedRoutes: [],
    extractionWarnings: [],
    extractionErrors: [
      isScannedPdf
        ? "Scanned PDF detected with minimal selectable text. Configure GEMINI_API_KEY for cloud OCR/AI extraction or upload a text-based PDF/Excel/CSV."
        : "Could not extract structured routes from PDF text.",
    ],
    overallConfidence: 0,
  };
}

function validateAllocationStoragePath(allocationId, storagePath) {
  const cleanAllocId = String(allocationId || "").trim();
  if (!/^[A-Za-z0-9_-]{3,80}$/.test(cleanAllocId)) {
    throw new Error("Invalid allocationId format.");
  }
  if (typeof storagePath !== "string" || !storagePath.trim()) {
    throw new Error("storagePath is required.");
  }
  const raw = storagePath.trim();
  if (raw !== storagePath || /[\\?%#\x00]/.test(raw) || raw.includes("..")) {
    throw new Error("Invalid storagePath: traversal or illegal characters are not permitted.");
  }
  const segments = raw.split("/");
  if (segments.length !== 3 || segments.some((s) => !s)) {
    throw new Error("Invalid storagePath: expected 'annual_allocations/{allocationId}/{fileName}'.");
  }
  if (segments[0] !== "annual_allocations" || segments[1] !== cleanAllocId) {
    const err = new Error(
      `Storage path does not belong to allocation '${cleanAllocId}'.`
    );
    err.code = "permission-denied";
    throw err;
  }
  const pathFileName = segments[2];
  if (pathFileName === "." || pathFileName === ".." || !/\.(pdf|xlsx|xls|csv)$/i.test(pathFileName)) {
    throw new Error("Invalid storagePath filename or unsupported extension.");
  }
  return raw;
}

/**
 * Parses an uploaded allocation document and stages the extracted draft inside
 * `annual_allocations/{allocationId}` without touching live collections.
 */
async function processParseAllocationDocument(db, data, adminContext, options = {}) {
  const allocationId = data && data.allocationId ? String(data.allocationId).trim() : "";
  const fileName = data && data.fileName ? String(data.fileName).trim() : "";
  const mimeType = data && data.mimeType ? String(data.mimeType).trim() : "";
  const hasStoragePath = Boolean(data && data.storagePath !== undefined && data.storagePath !== null);
  const storagePath = hasStoragePath ? String(data.storagePath) : null;

  if (!allocationId) throw new Error("allocationId is required.");
  if (!/^[A-Za-z0-9_-]{3,80}$/.test(allocationId)) {
    throw new Error("Invalid allocationId format.");
  }
  if (!fileName) throw new Error("fileName is required.");

  const docType = detectDocumentType(fileName, mimeType);
  if (!docType) {
    throw new Error("Unsupported file format. Only PDF (.pdf), Excel (.xlsx/.xls), and CSV (.csv) are supported.");
  }

  let validatedStoragePath = null;
  if (hasStoragePath) {
    validatedStoragePath = validateAllocationStoragePath(allocationId, storagePath);
  } else if (!(data && data.fileBase64)) {
    throw new Error("fileBase64 or storagePath is required.");
  }

  // Verify allocation exists and is editable BEFORE downloading from Storage
  const ref = db.collection("annual_allocations").doc(allocationId);
  const snap = await ref.get();
  if (!snap.exists) {
    const err = new Error(`Allocation '${allocationId}' not found.`);
    err.code = "not-found";
    throw err;
  }
  const cur = snap.data() || {};
  if (IMMUTABLE_STATUSES.includes(cur.status) || !EDITABLE_STATUSES.includes(cur.status)) {
    const err = new Error(
      `Allocation '${allocationId}' has status '${cur.status}' and cannot be modified.`
    );
    err.code = "failed-precondition";
    throw err;
  }

  let buffer;
  if (data && data.fileBase64) {
    buffer = Buffer.from(String(data.fileBase64), "base64");
  } else if (validatedStoragePath && options.downloadFromStorage) {
    buffer = await options.downloadFromStorage(validatedStoragePath);
  } else {
    throw new Error("fileBase64 or storagePath is required.");
  }

  if (!buffer || buffer.length === 0) {
    throw new Error("Uploaded document is empty.");
  }
  if (buffer.length > MAX_DOCUMENT_BYTES) {
    throw new Error("Uploaded document exceeds 15 MB limit.");
  }

  const result =
    docType === "PDF"
      ? await extractFromPdfBuffer(buffer, { aiExtractor: options.aiExtractor })
      : extractFromSpreadsheetBuffer(buffer, docType);

  const now = Date.now();
  const parsedBy = (adminContext && adminContext.uid) || "admin";

  const prevHistory = Array.isArray(cur.sourceDocumentsHistory) ? cur.sourceDocumentsHistory : [];
  const nextHistory = cur.sourceDocument ? [...prevHistory, cur.sourceDocument] : prevHistory;

  const sourceDocument = {
    documentVersion: nextHistory.length + 1,
    fileName,
    mimeType: mimeType || docType,
    docType,
    sizeBytes: buffer.length,
    storagePath,
    extractionMethod: result.extractionMethod,
    ocrUsed: Boolean(result.ocrUsed),
    aiUsed: Boolean(result.aiUsed),
    overallConfidence: result.overallConfidence,
    extractedRouteCount: result.extractedRoutes.length,
    extractionWarnings: result.extractionWarnings,
    extractionErrors: result.extractionErrors,
    parsedAt: now,
    parsedBy,
  };

  const patch = {
    status: "REVIEW_REQUIRED",
    sourceDocument,
    sourceDocumentsHistory: nextHistory,
    extractedRoutes: result.extractedRoutes,
    updatedAt: now,
    updatedBy: parsedBy,
  };
  if (cur.validationReport) {
    patch.validationReport = {
      ...cur.validationReport,
      isStale: true,
      staleReason: "Source document version changed; re-validation required.",
    };
  }

  await ref.update(patch);

  return {
    success: true,
    allocationId,
    sourceDocument,
    extractedRoutes: result.extractedRoutes,
  };
}

module.exports = {
  MAX_DOCUMENT_BYTES,
  detectDocumentType,
  splitStopsList,
  scoreExtractedRoute,
  validateAllocationStoragePath,
  extractFromSpreadsheetBuffer,
  parseAllocationText,
  extractFromPdfBuffer,
  callGeminiExtraction,
  processParseAllocationDocument,
};
