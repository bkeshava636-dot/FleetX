const assert = require("assert");
const admin = require("firebase-admin");
const XLSX = require("xlsx");
const http = require("http");
const {
  extractFromSpreadsheetBuffer,
  extractFromPdfBuffer,
  callGeminiExtraction,
  processParseAllocationDocument,
} = require("./documentParser");
const { processCreateAnnualAllocationDraft } = require("./annualAllocation");

if (!admin.apps.length) {
  admin.initializeApp({ projectId: "demo-fleetx-test" });
}

const db = admin.firestore();

function buildMinimalTextPdf(lines) {
  const escaped = lines
    .map((l, idx) => `${idx === 0 ? "" : "0 -16 Td "}(${l.replace(/[()\\]/g, "\\$&")}) Tj`)
    .join(" ");
  const streamContent = `BT /F1 10 Tf 40 750 Td ${escaped} ET`;
  const objs = [
    "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n",
    "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n",
    "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n",
    `4 0 obj << /Length ${Buffer.byteLength(streamContent, "utf8")} >> stream\n${streamContent}\nendstream\nendobj\n`,
    "5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n",
  ];
  let pdf = "%PDF-1.4\n";
  const offsets = [0];
  for (const o of objs) {
    offsets.push(Buffer.byteLength(pdf, "utf8"));
    pdf += o;
  }
  const xrefOffset = Buffer.byteLength(pdf, "utf8");
  pdf += `xref\n0 ${objs.length + 1}\n0000000000 65535 f \n`;
  for (let i = 1; i <= objs.length; i++) {
    pdf += `${String(offsets[i]).padStart(10, "0")} 00000 n \n`;
  }
  pdf += `trailer << /Size ${objs.length + 1} /Root 1 0 R >>\nstartxref\n${xrefOffset}\n%%EOF\n`;
  return Buffer.from(pdf, "utf8");
}

async function runTests() {
  console.log("Running M4 Final Document Processing Verification Suite...");

  // 1. XLSX + multi-stop cells + missing fields (no hallucination)
  const wbXlsx = XLSX.utils.book_new();
  const ws1 = XLSX.utils.json_to_sheet([
    {
      Route: "Route 1 - M.G. Point",
      "Bus No": "BUS-01",
      "Driver Name": "Ramesh Kumar",
      "Driver Phone": "9876543210",
      "Morning Time": "07:30",
      "Evening Time": "16:45",
      Stops: "M.G. Point -> Select Talkies -> Arrival to BITM",
      Notes: "Gate 2 entry",
    },
    {
      Route: "Route 2 - Cantonment",
      "Bus No": "",
      "Driver Name": "",
      "Driver Phone": "",
      Stops: "Kendriya Vidyalaya, Azad Nagar Ground",
    },
  ]);
  XLSX.utils.book_append_sheet(wbXlsx, ws1, "MorningShift");
  const xlsxBuf = XLSX.write(wbXlsx, { type: "buffer", bookType: "xlsx" });
  const xlsxRes = extractFromSpreadsheetBuffer(xlsxBuf, "EXCEL");
  assert.strictEqual(xlsxRes.extractionMethod, "XLSX_PARSER");
  assert.strictEqual(xlsxRes.extractedRoutes.length, 2);
  assert.strictEqual(xlsxRes.extractedRoutes[0].rawBusRef, "BUS-01");
  assert.strictEqual(xlsxRes.extractedRoutes[0].rawStops.length, 3);
  assert.strictEqual(xlsxRes.extractedRoutes[0].confidence, 1);
  // Ensure missing fields stay null and are NOT invented
  assert.strictEqual(xlsxRes.extractedRoutes[1].rawBusRef, null);
  assert.strictEqual(xlsxRes.extractedRoutes[1].rawDriverName, null);
  assert.strictEqual(xlsxRes.extractedRoutes[1].rawDriverPhone, null);
  assert.ok(xlsxRes.extractedRoutes[1].warnings.some((w) => w.includes("Missing bus")));
  assert.ok(xlsxRes.extractedRoutes[1].warnings.some((w) => w.includes("Missing driver")));
  console.log("  ✅ 1. XLSX multi-stop + no-hallucination missing-field warnings verified");

  // 2. XLS (BIFF8) workbook
  const xlsBuf = XLSX.write(wbXlsx, { type: "buffer", bookType: "biff8" });
  const xlsRes = extractFromSpreadsheetBuffer(xlsBuf, "EXCEL");
  assert.strictEqual(xlsRes.extractedRoutes.length, 2);
  assert.strictEqual(xlsRes.extractedRoutes[0].rawBusRef, "BUS-01");
  console.log("  ✅ 2. XLS (BIFF8) workbook extraction verified");

  // 3. Multi-sheet Excel workbook + empty sheet warning
  const wbMulti = XLSX.utils.book_new();
  XLSX.utils.book_append_sheet(
    wbMulti,
    XLSX.utils.json_to_sheet([
      { Route: "Route A", "Bus No": "BUS-10", "Driver Name": "Arun", Stops: "Stop 1 | Stop 2" },
    ]),
    "Zone1"
  );
  XLSX.utils.book_append_sheet(
    wbMulti,
    XLSX.utils.json_to_sheet([
      { Route: "Route B", "Bus No": "BUS-11", "Driver Name": "Vijay", Stops: "Stop 3; Stop 4" },
    ]),
    "Zone2"
  );
  XLSX.utils.book_append_sheet(wbMulti, XLSX.utils.json_to_sheet([]), "EmptySheet");
  const multiBuf = XLSX.write(wbMulti, { type: "buffer", bookType: "xlsx" });
  const multiRes = extractFromSpreadsheetBuffer(multiBuf, "EXCEL");
  assert.strictEqual(multiRes.extractedRoutes.length, 2);
  assert.ok(multiRes.extractionWarnings.some((w) => w.includes("EmptySheet")));
  console.log("  ✅ 3. Multi-sheet Excel workbook extraction verified");

  // 4. One-stop-per-row format + CSV
  const csvOneStopPerRow = Buffer.from(
    [
      "Route,Bus,Driver,Phone,Stop",
      "Route 4,BUS-04,Mahesh,9988776655,Patel Nagar",
      "Route 4,BUS-04,Mahesh,9988776655,Mothi",
      "Route 4,BUS-04,Mahesh,9988776655,BITM",
    ].join("\n"),
    "utf8"
  );
  const csvRes = extractFromSpreadsheetBuffer(csvOneStopPerRow, "CSV");
  assert.strictEqual(csvRes.extractionMethod, "CSV_PARSER");
  assert.strictEqual(csvRes.extractedRoutes.length, 1);
  assert.deepStrictEqual(
    csvRes.extractedRoutes[0].rawStops.map((s) => s.stopName),
    ["Patel Nagar", "Mothi", "BITM"]
  );
  console.log("  ✅ 4. CSV + one-stop-per-row grouping verified");

  // 5. Text-based PDF (pipe-delimited & multi-line)
  const textPdfBuf = buildMinimalTextPdf([
    "Route 1 - M.G. Point | Bus: BUS-01 | Driver: Ramesh Kumar (9876543210) | Morning: 07:30 | Stops: M.G. Point, BITM",
    "Route: Route 2 - Patel Nagar",
    "Bus: BUS-02",
    "Driver: Suresh (9123456789)",
    "Stops: Patel Nagar, BITM",
  ]);
  const pdfRes = await extractFromPdfBuffer(textPdfBuf);
  assert.strictEqual(pdfRes.extractionMethod, "PDF_TEXT_PARSER");
  assert.strictEqual(pdfRes.extractedRoutes.length, 2);
  console.log("  ✅ 5. Text-based PDF (pipe + multi-line) extraction verified");

  // 6. Scanned PDF edge cases (missing key, invalid key/HTTP error, timeout, invalid JSON, omitted fields)
  const scannedPdfBuf = buildMinimalTextPdf(["Scan"]);
  const noKey = await extractFromPdfBuffer(scannedPdfBuf, { aiExtractor: async () => null });
  assert.strictEqual(noKey.extractionMethod, "PDF_SCANNED_OCR_REQUIRED");

  const apiErr = await extractFromPdfBuffer(scannedPdfBuf, {
    aiExtractor: async () => {
      throw new Error("Gemini extraction failed (401): API key not valid.");
    },
  });
  assert.strictEqual(apiErr.extractionMethod, "PDF_OCR_AI_ERROR");
  assert.ok(apiErr.extractionErrors[0].includes("401"));

  const timeoutErr = await extractFromPdfBuffer(scannedPdfBuf, {
    aiExtractor: async () => {
      throw new Error("The operation was aborted due to timeout");
    },
  });
  assert.strictEqual(timeoutErr.extractionMethod, "PDF_OCR_AI_ERROR");
  assert.ok(timeoutErr.extractionErrors[0].includes("timeout"));

  const invalidJsonErr = await extractFromPdfBuffer(scannedPdfBuf, {
    aiExtractor: async () => {
      JSON.parse("{not-valid-json");
    },
  });
  assert.strictEqual(invalidJsonErr.extractionMethod, "PDF_OCR_AI_ERROR");

  // Verify real callGeminiExtraction handles missing key safely
  assert.strictEqual(
    await callGeminiExtraction({ buffer: scannedPdfBuf, mimeType: "application/pdf", apiKey: "" }),
    null
  );

  // Verify low-confidence AI output omitting required fields
  const lowConfAi = await extractFromPdfBuffer(scannedPdfBuf, {
    aiExtractor: async () => ({
      extractedRoutes: [
        {
          proposedRouteId: "PROUTE-1",
          routeName: "Route X",
          rawBusRef: null,
          rawDriverName: null,
          rawDriverPhone: null,
          rawDriverId: null,
          rawStops: [],
          confidence: 0.45,
          warnings: ["Missing bus number/ID.", "Missing driver name, phone, or ID.", "No stops extracted for this route."],
        },
      ],
      warnings: ["Low scan quality"],
    }),
  });
  assert.strictEqual(lowConfAi.extractionMethod, "PDF_OCR_AI");
  assert.strictEqual(lowConfAi.overallConfidence, 0.45);
  console.log("  ✅ 6. Scanned PDF OCR error, timeout, invalid JSON & low-confidence handling verified");

  // 7. Original document preservation (sourceDocumentsHistory) & operational isolation
  for (const col of ["annual_allocations", "routes", "buses", "users", "stops"]) {
    const snap = await db.collection(col).get();
    if (!snap.empty) {
      const b = db.batch();
      snap.docs.forEach((d) => b.delete(d.ref));
      await b.commit();
    }
  }
  const liveRouteInit = { routeId: "ROUTE-01", name: "Live Route 1", stops: [] };
  await db.collection("routes").doc("ROUTE-01").set(liveRouteInit);
  await db.collection("buses").doc("BUS-01").set({ busId: "BUS-01", busNumber: "1", active: true });

  await processCreateAnnualAllocationDraft(
    db,
    { academicYear: "2028-2029", effectiveFrom: "2028-08-01" },
    { uid: "admin-uid", name: "Admin" }
  );

  // First upload
  await processParseAllocationDocument(
    db,
    {
      allocationId: "ALLOC-2028-2029-V1",
      fileName: "v1_allocation.xlsx",
      storagePath: "annual_allocations/ALLOC-2028-2029-V1/1000_v1_allocation.xlsx",
      fileBase64: xlsxBuf.toString("base64"),
    },
    { uid: "admin-uid" }
  );

  // Second upload (re-upload) preserves v1 in sourceDocumentsHistory
  await processParseAllocationDocument(
    db,
    {
      allocationId: "ALLOC-2028-2029-V1",
      fileName: "v2_allocation.csv",
      storagePath: "annual_allocations/ALLOC-2028-2029-V1/2000_v2_allocation.csv",
      fileBase64: csvOneStopPerRow.toString("base64"),
    },
    { uid: "admin-uid" }
  );

  const allocDoc = (await db.collection("annual_allocations").doc("ALLOC-2028-2029-V1").get()).data();
  assert.strictEqual(allocDoc.sourceDocument.documentVersion, 2);
  assert.strictEqual(allocDoc.sourceDocument.fileName, "v2_allocation.csv");
  assert.strictEqual(allocDoc.sourceDocumentsHistory.length, 1);
  assert.strictEqual(allocDoc.sourceDocumentsHistory[0].fileName, "v1_allocation.xlsx");
  assert.strictEqual(
    allocDoc.sourceDocumentsHistory[0].storagePath,
    "annual_allocations/ALLOC-2028-2029-V1/1000_v1_allocation.xlsx"
  );

  // Live collections untouched
  assert.deepStrictEqual(
    (await db.collection("routes").doc("ROUTE-01").get()).data(),
    liveRouteInit
  );
  assert.strictEqual((await db.collection("buses").doc("BUS-01").get()).data().busNumber, "1");
  console.log("  ✅ 7. Source document version history & operational isolation verified");

  console.log("ALL 7 M4 FINAL VERIFICATION TESTS PASSED!");
}

runTests().catch((err) => {
  console.error("M4 Final Verification failed:", err);
  process.exit(1);
});
