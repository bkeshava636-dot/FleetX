# FleetX – Complete Annual Bus Allocation, Driver Accounts & Stop Management Plan

> Primary source of truth for FleetX development. Do not rebuild completed modules; extend existing services, collections, and UI cleanly.

## Central Objective
Build an annual allocation management system where the college admin uploads the official annual bus allocation document (PDF/Excel), FleetX extracts and validates the information, matches existing permanent drivers and stops, allows admin review and approval, and safely publishes the updated annual allocation without breaking existing live tracking or operations.

## Fundamental Principles
1. **Permanent Master Data**: Driver identities (`Firebase Auth UID`, `permanentDriverId`, `customId`, `phoneNumber`) and canonical bus stops (`stops/{masterStopId}`) are permanent master data.
2. **Annual Allocation Data**: Bus, route, stop-sequence, timing, and driver assignments change per academic year.
3. **Reuse & Minimal New Stops**: Existing stop records and coordinates should be reused; new stops are added only when genuinely required.
4. **Draft-First Workflow**: Uploaded PDF/Excel documents must be converted into staged drafts before touching live collections.
5. **Mandatory Admin Approval**: Admin review and explicit approval are required before publication.
6. **Preserved History & Safe Operations**: Previous academic-year allocation history must be preserved; existing FleetX features (live GPS, bus swaps, temporary assignments, student tracking, public stop portal) must remain intact.
7. **No Insecure Password Storage**: Never store driver passwords in Firestore or logs; use Firebase Auth + server-side Identity Toolkit verification (`loginDriverWithIdentifier`).

---

## M0–M11 Roadmap

| Phase | Title | Core Scope |
|---|---|---|
| **M0** | Existing Architecture & Data Model | Baseline Firebase Auth, Firestore (`users`, `buses`, `routes`, `bus_swaps`, `temporary_assignments`, `public_driver_directory`, `public_bus_contacts`, `stop_location_submissions`, `stop_requests`), RTDB (`live_locations`, `location_sources`, `bus_travel_paths`, `bus_beacons`), Admin Console (15 modules), Android Driver/Student apps. |
| **M1** | Permanent Driver Identity & Authentication | Permanent Auth UID + `permanentDriverId` + `customId` + unique `phoneNumber`; login via mobile number OR permanent Driver ID + password (`loginDriverWithIdentifier` -> custom token); admin-managed password reset; multi-year driver assignment history. |
| **M2** | Permanent Stop Master & Coordinate Matching | Canonical `stops/{masterStopId}` collection & rules; backfill from `routes/{routeId}.stops`; duplicate/ambiguous stop detection; map-based coordinate editing; preserve `masterStopId` in `saveRouteStops`. |
| **M3** | Annual Allocation Database & Admin UI | Academic year records, staged `annual_allocations` / `allocation_publications` drafts, and Admin UI shell. |
| **M4** | PDF/Excel Extraction, OCR & AI Parsing | PDF/Excel upload, OCR for scanned PDFs, AI structured extraction (bus, driver, stops, timings, notes), confidence scoring, error reporting. |
| **M5** | Driver, Bus & Stop Matching | Match extracted entities against permanent drivers (`M1`), buses, and canonical stops (`M2`); flag new/unmatched/ambiguous entries. |
| **M6** | Validation & Document-to-Configuration Comparison | Cross-check extracted draft vs current live configuration (1:1 driver/bus conflicts, missing coordinates, stop sequence diffs). |
| **M7** | Map-Based Route Review | Reuse `RouteStopsMapEditor` and `GoogleMapPicker` to inspect and adjust staged annual draft routes before approval. |
| **M8** | Admin Approval & Publication Workflow | Operational-readiness pre-checks, distributed `publication_lock` + monotonic `fencingToken`, atomic/fenced cutover to live Firestore & RTDB (`/operational_state`). |
| **M9** | Driver & Student App Integration | Android mobile/Driver ID login (`loginDriverWithIdentifier`), `permanentDriverId` & annual assignment awareness, live fleet/stop cache invalidation, `operatorEpoch` & `PAUSED_REVOKED` hardening. |
| **M10** | History, Rollback & Reconciliation | Academic-year allocation archive, forward-versioned rollback (`fencingToken + 1`), and RTDB/Firestore reconciliation. |
| **M11** | Complete Staging & Regression Testing | End-to-end staging & emulator regression suite across M1–M10 before any production rollout. |

---

## Supporting Infrastructure Policy
- **GPS & RTDB Security Hardening** (`/operational_state`, `operatorEpoch`, student fallback auth/rate-limiting, beacon leases) is **SUPPORTING** infrastructure and must be sequenced alongside M1/M8/M9 without derailing M0–M11 deliverables.
- **Authorization Gates**: Local/Dev, Staging, and Production deployments require separate explicit user approvals.
