# FleetX — Production Deployment Planning & Final Go-Live Readiness

**Status**: `STAGING VERIFIED — READY FOR PRODUCTION APPROVAL`  
**Staging URL**: `https://college-bus-tracker-staging.web.app/` (`college-bus-tracker-staging`)  
**Production Target (NOT DEPLOYED)**: `college-bus-tracker-prod` / `https://fleetx-bk.vercel.app/`

---

## 1. Executive Summary

FleetX (Milestones M0–M11) is implemented, regression-tested locally and on Firebase emulators, and verified end-to-end on the live staging environment (`college-bus-tracker-staging`). All 35 privileged `onCall` Cloud Functions passed 179 emulator authorization checks across unauthenticated, `USER`, `STUDENT`, `DRIVER`, inactive `ADMIN`, and active `ADMIN` callers. **No production deployment, production database write, or production migration has been executed.**

---

## 2. Security Audit

### 2.1 Function Inventory (`backend/functions/index.js` — Exact 49 Deployed Cloud Functions in `asia-south1`)
- **41 `onCall` functions** + **7 Firestore/RTDB `onWrite` triggers** + **1 scheduled `pubsub` function** (`reconcileOperationalRtdb`, every 5 minutes) = **49 Cloud Functions** (remaining 48 exports in `index.js` are internal helpers/test exports).

| Category | Functions | Type | Auth | Authorization | App Check | Data Accessed / Modified |
|---|---|---|---|---|---|---|
| **Admin — Annual Allocation (M3–M8, M10)** | `createAnnualAllocationDraft`, `updateAnnualAllocationDraft`, `duplicateAnnualAllocationVersion`, `archiveAnnualAllocation`, `parseAllocationDocument`, `runAllocationMatching`, `confirmAllocationMatch`, `runAllocationValidation`, `resolveValidationIssue`, `saveAnnualRouteDraftReview`, `checkAllocationReadiness`, `approveAnnualAllocation`, `publishAnnualAllocation`, `comparePublicationSnapshots`, `createRollbackDraft`, `runOperationalReconciliation`, `repairOperationalMismatch` (17) | `onCall` | Firebase Auth required | `verifyActiveAdmin` (`users/{uid}` `role === 'ADMIN'` & `active !== false`) | `NONE` (staged plan below) | `annual_allocations`, `allocation_publications`, `allocation_snapshots`, `publication_locks`, `reconciliation_reports`, `reconciliation_repairs`, `routes`, `buses`, `users`, `stops`, RTDB `operational_state` / `bus_operators` |
| **Admin — Stop Master (M2)** | `createMasterStop`, `updateMasterStop`, `matchStopCandidate`, `migrateStopsToMaster` (4) | `onCall` | Firebase Auth required | `verifyActiveAdmin` | `NONE` (staged plan below) | `stops`, `routes` (read-only during dry-run/migration) |
| **Admin — Fleet, Driver & Submissions** | `createDriverAccount`, `deleteDriverAccount`, `updateDriverEmail`, `resetDriverPassword`, `updateDriverStaffProfile`, `toggleDriverActiveStatus`, `setBusDriverAssignment`, `registerBusAccount`, `updateBusDetails`, `deleteBusAccount`, `toggleBusActiveStatus`, `reconcileBusRtdb`, `reviewStopCoordinateSubmission` (13) | `onCall` | Firebase Auth required | `verifyActiveAdmin` / `requireAdmin` | `ENFORCE_APP_CHECK` | `users`, `buses`, `routes`, `stop_coordinate_submissions`, `public_driver_directory`, RTDB `bus_operators`, Firebase Auth |
| **Driver / Admin — Temp Assignments** | `createTemporaryAssignment`, `cancelTemporaryAssignment` (2) | `onCall` | Firebase Auth required | Active `DRIVER` (own bus) or active `ADMIN` | `ENFORCE_APP_CHECK` | `temporary_assignments`, `buses`, `users`, RTDB `bus_operators` |
| **Driver — Auth & Effective Driver** | `loginDriverWithIdentifier`, `getEffectiveDriver` (2) | `onCall` | Pre-login (`loginDriverWithIdentifier`), Auth/AppCheck (`getEffectiveDriver`) | Phone/ID uniqueness & active driver check | `NONE` (pre-login), `ENFORCE_APP_CHECK` (`getEffectiveDriver`) | `users`, `buses`, `temporary_assignments`, `public_driver_directory` |
| **Student / Public** | `submitStopCoordinates`, `resolveAdminLogin`, `requestAdminPasswordReset` (3) | `onCall` | Public / Student | Rate-limited + generic responses + coordinate/duplicate checks | `ENFORCE_APP_CHECK` (`submitStopCoordinates`), `NONE` (login/reset) | `stop_coordinate_submissions`, `routes`, `rate_limits` |
| **Internal Triggers & Scheduled** | `onUserWritten`, `onBusAssignmentWritten`, `onTemporaryAssignmentWritten`, `onBusSwapWritten`, `onAnnouncementWritten`, `onLiveLocationWritten`, `onLocationSourceWritten` (7 `onWrite`) + `reconcileOperationalRtdb` (1 `pubsub` every 5m) | Triggers / Scheduled | Event-driven (not HTTP-invokable) | Admin SDK internal sync | N/A | RTDB `bus_operators`, `operational_state`, `public_driver_directory`, FCM topics |

### 2.2 Emulator Authorization Verification
- Executed `test_all_callables_security.js` against Auth, Firestore, and RTDB emulators: **179 / 179 checks passed** across all 35 privileged `onCall` functions (`unauthenticated`, `USER`, `STUDENT`, `DRIVER`, `inactive ADMIN`, `active ADMIN`).
- Client-provided role fields are never trusted; all admin checks read `users/{callerUid}` server-side.
- `allUsers` `roles/cloudfunctions.invoker` IAM binding on staging is required for browser CORS `OPTIONS` preflight; Firebase Auth + server-side role verification enforce access inside every `onCall` handler.
- Minor observation: `cancelTemporaryAssignment` checks `assignmentSnap.exists` before verifying caller role/ownership (returns `not-found` rather than `permission-denied` for nonexistent IDs).

### 2.3 Staged App Check Enforcement Plan
- **Web (`website/src/lib/firebase.ts`)**: Initializes `ReCaptchaEnterpriseProvider` when `VITE_FIREBASE_APP_CHECK_KEY` is set (configured in `website/.env` for production).
- **Android (`CollegeBusApp.kt` / `app/build.gradle.kts`)**: Uses `firebase-appcheck-playintegrity` in release/`prod` and `firebase-appcheck-debug` in `staging`/`debug`.
- **Staged Rollout**:
  1. Keep `ENFORCE_APP_CHECK=true` on the 17 existing callables already wired with `.runWith({ enforceAppCheck: ENFORCE_APP_CHECK })`.
  2. In a post-go-live hardening release, add `.runWith({ enforceAppCheck: ENFORCE_APP_CHECK })` to the 21 M2–M10 admin callables (`createMasterStop`..`repairOperationalMismatch`) and verify on `college-bus-tracker-staging` with `VITE_FIREBASE_APP_CHECK_KEY` + debug token before enabling in production.

---

## 3. Android Verification

- **Unit Tests**: `gradlew.bat testStagingDebugUnitTest` **PASSED** (`BUILD SUCCESSFUL`).
- **Staging Build**: `gradlew.bat assembleStagingDebug` **PASSED** (`BUILD SUCCESSFUL`).
- **Physical / Emulator Device Runtime**: **UNVERIFIED** (`adb devices` returned no attached devices and Android Emulator AVD is not installed on this machine). Driver and student live device smoke checks remain pending until a physical device or AVD is connected.

---

## 4. Gemini OCR

- **Result**: **UNVERIFIED** (`GEMINI_API_KEY` is not set in local environment, `backend/functions/.env`, or Secret Manager on staging/prod).
- **Verified locally**: M4 deterministic parsers (XLSX, XLS, multi-sheet, CSV, text PDF) and Gemini OCR error/timeout/invalid-JSON/low-confidence fallback paths passed in `test_m4_document_parser.js` (`7/7`).

---

## 5. Environment Comparison

| Setting | Staging (`college-bus-tracker-staging`) | Production (`college-bus-tracker-prod`) |
|---|---|---|
| Firebase Project ID | `college-bus-tracker-staging` | `college-bus-tracker-prod` |
| Auth Domain | `college-bus-tracker-staging.firebaseapp.com` | `college-bus-tracker-prod.firebaseapp.com` |
| RTDB URL | `https://college-bus-tracker-staging-default-rtdb.asia-southeast1.firebasedatabase.app` | `https://college-bus-tracker-prod-default-rtdb.firebaseio.com` |
| Storage Bucket | `college-bus-tracker-staging.firebasestorage.app` | `college-bus-tracker-prod.firebasestorage.app` |
| Functions Region | `asia-south1` | `asia-south1` |
| Website Hosting | `https://college-bus-tracker-staging.web.app/` (Firebase Hosting) | `https://fleetx-bk.vercel.app/` (Vercel) |
| App Check (Web) | Debug token (`VITE_FIREBASE_APP_CHECK_DEBUG_TOKEN`) | reCAPTCHA Enterprise (`VITE_FIREBASE_APP_CHECK_KEY`) |
| Maps Browser Key | `FleetX-Staging-Maps-Browser-Key` (`college-bus-tracker-staging.web.app/*`, `firebaseapp.com/*`, `localhost:*/*`) | `FleetX Prod Maps Browser Key` (`https://fleetx-bk.vercel.app/*`) |
| Android App ID | `com.college.bustracker.staging` | `com.college.bustracker` |
| Android Maps Key | `src/staging/google-services.json` | `src/prod/google-services.json` (SHA-1 restricted) |
| Secret Manager | No secrets configured | No secrets configured |

Confirmed: No production URLs in staging config, no staging URLs in production config, and no secrets embedded in source code.

---

## 6. Data Migration Plan & Backward Compatibility

### 6.1 Read-Only Production Stop Master Dry-Run Preview (`college-bus-tracker-prod`)
Executed `stopMaster.buildStopMigrationPlan` in-memory against a strictly read-only `GET` of production `routes` and `stops`:
- **Total Routes**: `21` (all `21` will receive `masterStopId` linkage while preserving legacy `stopId`, `stopName`, `order`, `lat`, `lng`, `pickupTime`)
- **Total Embedded Stops**: `146`
- **Existing Canonical Stop Master Records**: `0`
- **Proposed New Canonical Master Stops**: `126` (`20` exact normalized duplicate merges)
- **Coordinate-Bearing Canonical Stops**: `9`
- **Missing-Coordinate Canonical Stops**: `117` (`137` embedded stops; flagged `needsReview: true`, coordinates left at `0, 0` without guessing)
- **Ambiguous Coordinate Conflicts / Different Names Sharing Coords**: `0`
- **Potential Fuzzy Duplicate Suggestions (NOT auto-merged)**: `7` pairs (e.g. `Kuvempu Nagar 5th Cross` vs `4th cross` [0.91], `Kappagal Road, 7th cross` vs `5th cross` [0.91], `Benki Maremma Temple` vs `Maremma Temple` [0.81])
- **Untouched Production Collections**: `users` (`24`), `buses` (`22`), `temporary_assignments` (`4`), `bus_swaps` (`46`), RTDB `bus_operators`

### 6.2 Production Backward Compatibility Matrix (Verified via `git diff` of Rules & Schemas)

| Existing Feature | Current Production Behaviour | Proposed Change Impact | Risk |
|---|---|---|---|
| Android Student Route/Stop Read | Reads `routes/{routeId}` embedded `stops[]` | Legacy `stops[]` fields preserved; `stops/{masterStopId}` & `operational_state` are strictly additive | **Low** |
| Android Driver Login & Live GPS | Reads `users/{uid}`, `buses/{busId}`, writes RTDB live location | `loginDriverWithIdentifier` & `operatorEpoch` additive; existing `bus_operators` & auth preserved | **Low** |
| Temporary Assignments & Bus Swaps | `temporary_assignments` (`4`) & `bus_swaps` (`46`) | Existing rules untouched; M8/M10 explicitly preserve active temp assignments & swaps | **Low** |
| Website Public & Admin Queries | Reads `routes`, `buses`, `users`, `stop_coordinate_submissions` | All new Firestore rules (`stops`, `annual_allocations`, `allocation_*`, `reconciliation_*`) and Storage rule (`annual_allocations/*`) are strictly additive | **Low** |

**Migration Procedure (DO NOT RUN WITHOUT APPROVAL)**:
1. **Pre-migration backup**: Export Firestore (`gcloud firestore export gs://<prod-backup-bucket>/pre-m2-<date>`) and RTDB JSON snapshot.
2. **Dry-run**: Call `migrateStopsToMaster({ dryRun: true })` as active production admin; inspect candidate count, merged duplicates, ambiguous pairs, and missing coordinates.
3. **Duplicate & coordinate review**: Never auto-merge distinct stops or guess coordinates; manually resolve ambiguous/unmapped stops via `/admin/routes` -> Stop Master.
4. **Execute migration**: Run `migrateStopsToMaster({ dryRun: false })` (preserves all existing embedded route stop fields and assignments).
5. **Verify**: Confirm `stops` count, zero broken `routes` / `buses` / `temporary_assignments` / `bus_swaps`, and run `reconcileOperationalRtdb`.
6. **Rollback**: Restore Firestore from pre-migration export if structural corruption occurs.

---

## 7. Deployment Plan (NOT EXECUTED)

### Pre-Deployment Checklist
- [ ] Explicit operator approval for `college-bus-tracker-prod`.
- [ ] Export Firestore (`gcloud firestore export`) and RTDB backup from `college-bus-tracker-prod`.
- [ ] Confirm `firebase use prod` (`college-bus-tracker-prod`) before every Firebase CLI command.
- [ ] Verify `backend/functions/.env.college-bus-tracker-prod` and optional `GEMINI_API_KEY` secret in Secret Manager.
- [ ] Verify `website/.env` production variables and Vercel project env vars.
- [ ] Verify Android release keystore & `src/prod/google-services.json`.

### Ordered Deployment Runbook (DO NOT EXECUTE WITHOUT APPROVAL)
*(Commands in **bold** below modify production; read-only verification commands are marked `[READ-ONLY]`.)*

1. **Pre-deployment backup** **[PROD-MODIFYING]**: `gcloud firestore export gs://<prod-backup-bucket>/pre-go-live-<YYYYMMDD>` + RTDB JSON export. *Precondition*: GCS bucket & operator permissions. *Verify*: Export `DONE` status. *Rollback*: `gcloud firestore import`.
2. **Production environment verification** **[READ-ONLY]**: `firebase use prod` (`college-bus-tracker-prod`) + verify `website/.env` & `backend/functions/.env.college-bus-tracker-prod`. *Precondition*: CLI auth. *Failure*: Abort before any deploy.
3. **Backend dependencies** **[LOCAL]**: `npm ci --prefix backend/functions`. *Expected*: Clean exit 0.
4. **Cloud Functions (`asia-south1`)** **[PROD-MODIFYING]**: `firebase deploy --only functions --project college-bus-tracker-prod --config backend/firebase.json`. *Verify*: All 49 functions active + confirm `roles/cloudfunctions.invoker` (`allUsers`) on `onCall` endpoints for CORS `OPTIONS`. *Rollback*: Re-deploy previous Git tag.
5. **Firestore rules** **[PROD-MODIFYING]**: `firebase deploy --only firestore:rules --project college-bus-tracker-prod --config backend/firebase.json`. *Verify*: Rules released cleanly. *Rollback*: Re-deploy prior `firestore.rules`.
6. **RTDB rules** **[PROD-MODIFYING]**: `firebase deploy --only database --project college-bus-tracker-prod --config backend/firebase.json`. *Verify*: `operational_state` read-only rule active. *Rollback*: Re-deploy prior `database.rules.json`.
7. **Storage rules** **[PROD-MODIFYING]**: `firebase deploy --only storage --project college-bus-tracker-prod --config backend/firebase.json`. *Verify*: `annual_allocations/*` admin-only rule active. *Rollback*: Re-deploy prior `storage.rules`.
8. **Stop Master migration** **[PROD-MODIFYING, OPTIONAL GATE]**: Run `migrateStopsToMaster({ dryRun: true })` `[READ-ONLY]` first, review `126` proposed master stops & `7` fuzzy pairs, then run `migrateStopsToMaster({ dryRun: false })`. *Rollback*: Restore Firestore from Step 1 export.
9. **Website (Vercel)** **[PROD-MODIFYING]**: `npm run build` in `website/` -> deploy to `https://fleetx-bk.vercel.app/`. *Verify*: HTTP 200 & zero console errors. *Rollback*: Instant promote previous deployment in Vercel Dashboard.
10. **Android release distribution** **[PROD-MODIFYING]**: `gradlew.bat assembleProdRelease` -> sign & publish APK/AAB -> execute Section 9 post-deployment smoke tests.

*Expected downtime*: Zero-downtime rolling updates for Functions, rules, and Vercel hosting.

---

## 8. Backup and Recovery

- **Backups**: Daily automated Firestore export to GCS (30-day retention), daily RTDB JSON export, Storage object versioning, Git-tagged release builds (`website` Vercel deployments + Android APK/AAB artifacts).
- **Recovery Runbook**:
  - *Failed Cloud Functions deploy*: Re-deploy previous known-good Git commit or roll back individual function revision in GCP Console.
  - *Incorrect security rules*: Re-deploy previous `firestore.rules` / `database.rules.json` / `storage.rules` from Git.
  - *Website failure*: Instant rollback to previous deployment in Vercel Dashboard.
  - *Partial Firestore/RTDB publication*: Use M8 `publishAnnualAllocation` recovery retry with the active `publicationId` and monotonic `fencingToken`.
  - *Incorrect annual allocation*: Use M10 `createRollbackDraft` from a prior immutable `allocation_snapshots` record -> validate -> approve -> publish forward version.
  - *Accidental driver/route drift*: Run M10 `runOperationalReconciliation` + `repairOperationalMismatch` (preserves `temporary_assignments` and `bus_swaps`).
  - *Failed database migration*: Restore Firestore from pre-migration GCS export (`gcloud firestore import`).

---

## 9. Post-Deployment Smoke Tests

Run non-destructive checks first on `https://fleetx-bk.vercel.app/`:
1. Admin login (`resolveAdminLogin` + Auth + `users` role check) and `/admin` dashboard metrics.
2. Student `/submit-stop` route/stop loading and public read isolation.
3. Unauthenticated redirect on `/admin/allocations` -> `/admin/login`.
4. Read-only `runOperationalReconciliation` (confirm no errors).
5. Driver & bus read views (`/admin/fleet`, `/admin/drivers`, `/admin/routes`).
6. Controlled synthetic draft creation -> CSV upload -> extract -> match -> validate -> map review -> archive (do **not** publish a real annual allocation without explicit authorization).
7. Android `prodRelease` smoke test on physical device (driver login, assignment banner, tracking start/stop, student live bus view).

---

## 10. Known Risks

| Risk | Severity | Mitigation |
|---|---|---|
| Physical/emulator Android device runtime not verified locally | **Medium** | Run Android device smoke checklist immediately on target hardware before full driver/student rollout. |
| Live Gemini 2.5 Flash OCR not verified (`GEMINI_API_KEY` absent) | **Low** | Deterministic CSV/XLSX/XLS/text-PDF extraction works without Gemini; configure `GEMINI_API_KEY` in Secret Manager and test with a synthetic scanned PDF before relying on OCR. |
| M2–M10 admin callables lack `enforceAppCheck` | **Low** | All 21 callables enforce Firebase Auth + server-side `verifyActiveAdmin`; roll out `ENFORCE_APP_CHECK` on staging first per Section 2.3. |
| `cancelTemporaryAssignment` checks document existence before caller role | **Low** | Still blocks unauthorized cancellation when document exists; reorder check in a future cleanup. |

---

## 11. Final Classification

**READY FOR PRODUCTION APPROVAL.**

*(Staging is deployed and verified end-to-end; all M1–M10, website, Android unit, and 179-check Cloud Functions authorization suites pass. Awaiting explicit user approval to begin production deployment and M2 Stop Master migration.)*

---

## FINAL PRODUCTION DEPLOYMENT PREFLIGHT

*(Prepared — **NOT EXECUTED**. No production deployment, backup, migration, or database write has been run.)*

### 1. Verified Project & Working-Tree State
- **Git Branch & Working Tree**: `main` with `67` uncommitted modified/untracked entries (all preserved; no commits, pushes, or branch switches).
- **Firebase Aliases (`backend/.firebaserc`)**: `default` / `prod` -> `college-bus-tracker-prod`, `staging` -> `college-bus-tracker-staging`. Current CLI active project: `college-bus-tracker-staging`.
- **Cloud Functions Runtime & Region**: Node.js `22` (1st Gen), region `asia-south1` (`49` functions total: `41` `onCall` + `7` triggers + `1` scheduled). Local CLI Node: `v24.19.0`.
- **Website Production Target**: Vercel (`https://fleetx-bk.vercel.app/`), `website/.env` targets `college-bus-tracker-prod` (`VITE_USE_FIREBASE_EMULATOR=false`, `VITE_FIREBASE_APP_CHECK_KEY` set).
- **Android Production Build**: `applicationId = "com.college.bustracker"`, `versionCode = 10047`, `versionName = "1.0.47"`, release signing via `keystore/fleetx_release.jks` + `keystore.properties` / `~/.secrets/keystore.properties`.

### 2. Classified Deployment & Backup Commands

- **DR Bucket Check (Read-Only)**: `gs://college-bus-tracker-prod-dr-backups` returned `404 Not Found` (available, not yet created).
- **Operator & Service Agent IAM Check (Read-Only)**: `bkeshava636@gmail.com` holds `roles/owner` on `college-bus-tracker-prod`; Firestore Service Agent `service-1060047769100@gcp-sa-firestore.iam.gserviceaccount.com` holds `roles/firestore.serviceAgent` and will be granted `roles/storage.objectAdmin` on `gs://college-bus-tracker-prod-dr-backups` immediately after bucket creation so `gcloud firestore export` can write to the independent bucket.
- **Retention Policy (Unlocked vs Locked)**: `--retention-period=30d` creates an **unlocked (removable/modifiable)** 30-day retention policy (`isLocked = false`); it will **not** be locked automatically (`--lock-retention-period` is omitted). Unlocked retention blocks accidental `rm` of <30d objects while allowing an owner to adjust/remove the policy if cleanup is required.
- **Local Source Snapshot Dry-Run & Secret Scan**: Verified `456` included files covering `66 / 67` uncommitted entries (the sole excluded uncommitted entry is `.github/scripts/__pycache__/`); `17` excluded items (`.git/`, `node_modules/`, `dist/`, `build/`, `.gradle/`, `__pycache__/`, `.env*`, `google-services.json`, `*.jks`, `keystore.properties`). For clean-machine recovery, operators must securely recreate `website/.env`, `backend/functions/.env.college-bus-tracker-prod`, `app/google-services.json`, and `app/keystore/fleetx_release.jks` + `keystore.properties` from secure vaults. Secret scan across all `456` included files found `0` actual secrets (only validator pattern definitions in `envValidator.ts` / `test_env_validator.mjs`).

| Step | Command / Action | Classification | Status |
|---|---|---|---|
| 0a | `firebase use --config backend/firebase.json` / `gcloud storage buckets describe gs://college-bus-tracker-prod-dr-backups` | `READ-ONLY` | **EXECUTED** |
| 0b | `gcloud projects get-iam-policy college-bus-tracker-prod` / `gcloud storage objects describe ...` | `READ-ONLY` | **EXECUTED** |
| 1a | Create `gs://college-bus-tracker-prod-dr-backups` (`asia-south1`, `--uniform-bucket-level-access`, `--public-access-prevention`, `--retention-period=30d`) + verify via `buckets describe` | `BACKUP` | **PREPARED** |
| 1b | `gcloud firestore export gs://college-bus-tracker-prod-dr-backups/firestore-$ts --project=college-bus-tracker-prod` | `BACKUP` | **PREPARED** |
| 1c | `curl.exe --fail-with-body -sS -H "Authorization: Bearer <token>" -w "\nHTTP_STATUS:%{http_code}\nSIZE_DOWNLOAD:%{size_download}\n" "https://college-bus-tracker-prod-default-rtdb.firebaseio.com/.json" -o "$backupDir\rtdb-prod-$ts.json"` | `BACKUP` | **PREPARED** |
| 1d | `gcloud storage cp -r "gs://college-bus-tracker-prod.firebasestorage.app/route_schedules" "gs://college-bus-tracker-prod-dr-backups/storage-$ts/"` + local copy + `crc32c_hash` verification | `BACKUP` | **PREPARED** |
| 1e | Local source snapshot (`robocopy` / `Copy-Item` of tracked & untracked `app/`, `backend/`, `website/`, `FLEETX_*.md` excluding `.env*`, `*.jks`, `keystore*`, `google-services.json`, `node_modules`, `dist`, `build`) + `git rev-parse HEAD` & `git status --short` | `BACKUP` | **PREPARED** |
| 2 | `firebase use default --config backend/firebase.json` (confirm `college-bus-tracker-prod`) | `READ-ONLY` | **PREPARED** |
| 3 | `npm ci --prefix backend/functions` | `LOCAL BUILD` | **PREPARED** |
| 4 | `firebase deploy --only functions --project college-bus-tracker-prod --config backend/firebase.json` + bind `roles/cloudfunctions.invoker` (`allUsers`) on `onCall` endpoints | `PRODUCTION DEPLOYMENT` | **PREPARED** |
| 5 | `firebase deploy --only firestore:rules --project college-bus-tracker-prod --config backend/firebase.json` | `PRODUCTION DEPLOYMENT` | **PREPARED** |
| 6 | `firebase deploy --only database --project college-bus-tracker-prod --config backend/firebase.json` | `PRODUCTION DEPLOYMENT` | **PREPARED** |
| 7 | `firebase deploy --only storage --project college-bus-tracker-prod --config backend/firebase.json` | `PRODUCTION DEPLOYMENT` | **PREPARED** |
| 8a | `migrateStopsToMaster({ dryRun: true })` (as active prod admin) | `READ-ONLY` | **PREPARED** (simulated via read-only GET: `21` routes, `146` -> `126` master stops) |
| 8b | `migrateStopsToMaster({ dryRun: false })` (after dry-run review & approval) | `DATA MIGRATION` | **PREPARED** |
| 9 | `npm run build --prefix website` -> deploy to Vercel (`https://fleetx-bk.vercel.app/`) | `PRODUCTION DEPLOYMENT` | **PREPARED** |
| 10 | `gradlew.bat assembleProdRelease` -> distribute signed APK/AAB | `LOCAL BUILD` / `PRODUCTION DEPLOYMENT` | **PREPARED** |

### 3. Backup Verification & Restoration
- **Verification before proceeding**:
  - **DR Bucket Controls**: `gcloud storage buckets describe gs://college-bus-tracker-prod-dr-backups --format="json(location,iamConfiguration,retentionPolicy)"` confirms `ASIA-SOUTH1`, `uniformBucketLevelAccess.enabled = true`, `publicAccessPrevention = enforced`, `retentionPeriod = 2592000`.
  - **Firestore export**: `gcloud firestore operations list --project=college-bus-tracker-prod` shows `done: true` and `gs://college-bus-tracker-prod-dr-backups/firestore-$ts/*.overall_export_metadata` + `output-*` exist with non-zero sizes.
  - **RTDB export completeness**: `curl.exe --fail-with-body` verifies `HTTP_STATUS:200`, compares `SIZE_DOWNLOAD` against actual file size (`fs.statSync().size > 0`) to detect truncation, and runs `JSON.parse()` + top-level key inspection (`node -e ...`).
  - **Storage CRC32C integrity**: Compare `crc32c_hash` and `size` between `gs://college-bus-tracker-prod.firebasestorage.app/route_schedules/master_all_routes_1791979329097.pdf` and `gs://college-bus-tracker-prod-dr-backups/storage-$ts/route_schedules/master_all_routes_1791979329097.pdf` via `gcloud storage objects describe --format="default(name,size,crc32c_hash,md5_hash)"`.
- **Separate, Approval-Gated Recovery Commands** *(NEVER run without separate explicit approval)*:
  - **Firestore Restore**: `gcloud firestore import gs://college-bus-tracker-prod-dr-backups/firestore-$ts --project=college-bus-tracker-prod` (`RECOVERY` — merges/overwrites exported doc IDs; does not delete newer docs).
  - **RTDB Restore (HIGH RISK — overwrites entire RTDB root & live GPS telemetry)**: `curl.exe --fail-with-body -X PUT -H "Authorization: Bearer <token>" -H "Content-Type: application/json" --data-binary "@<backupDir>\rtdb-prod-$ts.json" "https://college-bus-tracker-prod-default-rtdb.firebaseio.com/.json"` (`RECOVERY`).
  - **Storage Restore**: `gcloud storage cp -r "gs://college-bus-tracker-prod-dr-backups/storage-$ts/route_schedules" "gs://college-bus-tracker-prod.firebasestorage.app/"` (`RECOVERY`).
  - **Rules / Functions / Website**: Re-deploy prior Git commit/rules or instant Promote in Vercel Dashboard (`RECOVERY`).

### 4. Stop Master Migration Safety Verification
- **Idempotency & Interruption Safety**: Confirmed in `backend/functions/stopMaster.js` (`executeStopMigration`): loads existing `stops` before computing `plan.newMasterStops`, writes in chunks `<= 400` per `WriteBatch` (`126 + 21 = 147` ops -> fits in a single `WriteBatch`), and preserves all legacy embedded fields (`stopId`, `stopName`, `order`, `lat`, `lng`, `pickupTime`).
- **Invariants**: `117` missing-coordinate stops remain `0, 0` with `needsReview: true` (never guessed); `7` fuzzy pairs require manual review (never auto-merged); drivers, buses, `temporary_assignments`, and `bus_swaps` are untouched.

### 5. Deployment Order & App Check Rollout
- **Order Safety**: Deploying Cloud Functions before additive security rules (`firestore.rules`, `database.rules.json`, `storage.rules`), followed by optional M2 migration, then Website and Android release ensures backward compatibility with existing production clients at every step.
- **App Check Staged Rollout**: Keep `ENFORCE_APP_CHECK=true` on the 17 existing enforced callables. For the 21 M2–M10 admin callables currently relying on `verifyActiveAdmin`: (1) add `.runWith({ enforceAppCheck: ENFORCE_APP_CHECK })` on staging first, (2) verify Web (`ReCaptchaEnterpriseProvider`) and Android (`PlayIntegrity`) tokens with monitoring, (3) promote to production; rollback by setting `ENFORCE_APP_CHECK=false` in `.env.college-bus-tracker-prod` if legitimate clients are blocked.

### 6. Required Manual Approvals
1. Explicit operator approval to execute Step 1 Backups + Steps 4–7 Firebase Production Deployment (`college-bus-tracker-prod`).
2. Explicit approval for Step 8b (`migrateStopsToMaster({ dryRun: false })`) after reviewing the dry-run output.
3. Explicit approval for Step 9 (Vercel production website deployment) and Step 10 (Android `prodRelease` distribution).

### 7. Final Preflight Status
**`PREFLIGHT COMPLETE — AWAITING PRODUCTION DEPLOYMENT APPROVAL.`**

---

## PHASE 2 — EXECUTED PRODUCTION BACKUP RECORD (`20261128-1922`)

- **Production Project**: `college-bus-tracker-prod` (Git branch `main`, HEAD `a7e26f64d67b77de59ddd20387d421f76846837c`, `67` uncommitted entries preserved).
- **DR Bucket**: `gs://college-bus-tracker-prod-dr-backups` created in `ASIA-SOUTH1` with Uniform Bucket-Level Access enabled, Public Access Prevention enforced, unlocked 30-day retention (`retentionPeriod: 2592000`), and `roles/storage.objectAdmin` bound exclusively on the DR bucket for `serviceAccount:service-1060047769100@gcp-sa-firestore.iam.gserviceaccount.com`.
- **Firestore Export**: `gs://college-bus-tracker-prod-dr-backups/firestore-20261128-1922/` — operation `ASBhZjIyMjc5MmE4NDItYjkwOC02YzE0LWQwNGItYjNlM2YwZjEkGnNlbmlsZXBpcAkKMxI` completed (`3` objects, `148,136` bytes total, metadata & `output-0` verified).
- **RTDB Export**: `C:\Users\bhrao\.gemini\antigravity\brain\3f86995d-8d3c-43b8-bff2-670763546c76\prod_backup_20261128-1922\rtdb-prod-20261128-1922.json` — `HTTP_STATUS:200` (`Authorization: Bearer` header), `9,698` bytes, valid JSON, keys: `["bus_notifications","bus_operators","bus_swap_mappings","live_locations","location_sources","users"]`.
- **Cloud Storage Backup**: `gs://college-bus-tracker-prod-dr-backups/storage-20261128-1922/route_schedules/master_all_routes_1791979329097.pdf` and local copy — `774,568` bytes, `crc32c_hash: zPpHuA==`, `md5_hash: 5klCumdn9DKfT5QnayY+Iw==` (source and destination match 100%).
- **Local Source Snapshot**: `C:\Users\bhrao\.gemini\antigravity\brain\3f86995d-8d3c-43b8-bff2-670763546c76\prod_backup_20261128-1922\source\` — `456` files (excluding `.git`, `node_modules`, build caches, `.env*`, keystores, `google-services.json`, and secrets), plus `git_head.txt`, `git_branch.txt`, `git_status.txt`.
- **Failures / Warnings**: None. Live production data untouched.

---

## PHASE 3 — CLOUD FUNCTIONS FINAL SAFETY REVIEW (`PREPARED — NOT DEPLOYED`)

### 1. Deployment Scope (`college-bus-tracker-prod`, `asia-south1`, `nodejs22`)
- **Currently Deployed (`27` functions, all `nodejs22` in `asia-south1`)**: `19` `onCall` + `7` Firestore/RTDB `onWrite` triggers + `1` scheduled `pubsub` (`reconcileOperationalRtdb`).
- **To Be Updated (`27`)**: All `27` existing functions (same names, `nodejs22` runtime, `asia-south1` region, and trigger types).
- **To Be Created (`22`)**:
  - **M1 (`1`)**: `loginDriverWithIdentifier` (`onCall`)
  - **M2 (`4`)**: `createMasterStop`, `updateMasterStop`, `matchStopCandidate`, `migrateStopsToMaster` (`onCall`)
  - **M3–M10 (`17`)**: `createAnnualAllocationDraft`, `updateAnnualAllocationDraft`, `duplicateAnnualAllocationVersion`, `archiveAnnualAllocation`, `parseAllocationDocument`, `runAllocationMatching`, `confirmAllocationMatch`, `runAllocationValidation`, `resolveValidationIssue`, `saveAnnualRouteDraftReview`, `checkAllocationReadiness`, `approveAnnualAllocation`, `publishAnnualAllocation`, `comparePublicationSnapshots`, `createRollbackDraft`, `runOperationalReconciliation`, `repairOperationalMismatch` (`onCall`)
- **To Be Deleted (`0`)**: None (`--force` will **not** be used).

### 2. Dependencies, Environment & Secrets
- **Dependencies**: Verified `Push-Location backend/functions; npm.cmd ci` succeeds cleanly (`253` packages, exit `0`, Node `22` target).
- **Environment (`backend/functions/.env.college-bus-tracker-prod`)**: Contains `WEB_API_KEY` and `ENFORCE_APP_CHECK=false`. No `GEMINI_API_KEY` secret is configured in Secret Manager (OCR remains disabled/unverified; deterministic CSV/XLSX/XLS/text-PDF parsing works without it).

### 3. IAM & Authorization
- Verified `resolveAdminLogin` on `college-bus-tracker-prod` has `roles/cloudfunctions.invoker` for `allUsers` (required for Firebase `onCall` CORS `OPTIONS` preflight & client transport).
- After deployment, `roles/cloudfunctions.invoker` (`allUsers`) will be verified/applied **only** on the `22` newly created `onCall` functions (if not automatically bound by `firebase deploy`), while Firebase Auth + `verifyActiveAdmin` / driver ownership checks enforce authorization inside every function.

### 4. Exact Phase 3 Deployment Command (NO `--force`)
```powershell
firebase.cmd deploy --only functions --project college-bus-tracker-prod --config C:\Users\bhrao\college_bus_tracker\backend\firebase.json
```

### 5. Rollback Source, Confidence & Command
- **Rollback Readiness Classification**: **`PARTIALLY VERIFIED`**
  - Verified that Git `HEAD` (`a7e26f64d67b77de59ddd20387d421f76846837c`) exports all `27` currently deployed production Cloud Functions and includes `backend/firebase.json`, `backend/functions/package.json`, and `backend/functions/package-lock.json` (`hasPkg: true`), enabling independent `npm ci` in a clean temp directory.
  - Verified `gs://gcf-sources-1060047769100-asia-south1/` is accessible and contains Google-managed source archives for deployed functions (e.g. `resolveAdminLogin` `versionId: 2`, `updateTime: 2026-11-25T17:03:46.802Z`).
  - *Reason for `PARTIALLY VERIFIED`*: Byte-for-byte archive equivalence between `gcf-sources` and Git `HEAD` was not downloaded/diffed.
- **Rollback Command** *(from a clean temp folder preserving local uncommitted work)*:
  ```powershell
  $rb = "C:\Users\bhrao\.gemini\antigravity\brain\3f86995d-8d3c-43b8-bff2-670763546c76\prod_rollback_head"
  New-Item -ItemType Directory -Force -Path $rb | Out-Null
  git -C C:\Users\bhrao\college_bus_tracker archive HEAD backend/ | tar -x -C $rb
  Push-Location "$rb\backend\functions"; npm.cmd ci; Pop-Location
  firebase.cmd deploy --only functions --project college-bus-tracker-prod --config "$rb\backend\firebase.json"
  ```

### 6. Post-Deployment Verification Plan (Non-Destructive — NO Real Publication)
- **Inventory & Transport**: `gcloud.cmd functions list --project=college-bus-tracker-prod --regions=asia-south1` (`49` `ACTIVE` `nodejs22` functions); verify `OPTIONS` preflight & callable transport on `resolveAdminLogin`, `loginDriverWithIdentifier`, and `createAnnualAllocationDraft` (unauthenticated rejected).
- **Existing Flows**: Admin login (`resolveAdminLogin`), driver login & ownership checks, live GPS tracking triggers (`onLiveLocationWritten`, `onLocationSourceWritten`), `createTemporaryAssignment` / `cancelTemporaryAssignment`, and `onBusSwapWritten`.
- **New M1–M10 Flows**: `loginDriverWithIdentifier` (permanent ID/phone), Stop Master (`migrateStopsToMaster({ dryRun: true })` read-only), and read-only M10 `runOperationalReconciliation` (do **not** publish a real allocation).
- **Rollout Impact & Partial Failure**: Rolling per-function updates (zero downtime); if deployment partially fails, inspect failed function list, fix or re-deploy `HEAD` rollback package.
- **Risks & Mitigations**: Missing `allUsers` invoker on any of the `22` new `onCall` functions (mitigated by binding `roles/cloudfunctions.invoker` on the `22` new `onCall` endpoints only); `ENFORCE_APP_CHECK=false` in prod env (all privileged callables still enforce Firebase Auth + server-side role verification).

---

## PHASE 3 — FINAL CLOUD FUNCTIONS PRODUCTION DIFF AUDIT (`PREPARED — NOT DEPLOYED`)

### 1. Diff of 27 Existing Production Functions vs Git `HEAD` (`a7e26f64d67b77de59ddd20387d421f76846837c`)
- **25 / 27 existing functions are functionally unchanged**:
  - `cancelTemporaryAssignment`, `createTemporaryAssignment`, `deleteBusAccount`, `deleteDriverAccount`, `getEffectiveDriver`, `onAnnouncementWritten`, `onBusAssignmentWritten`, `onBusSwapWritten`, `onLiveLocationWritten`, `onLocationSourceWritten`, `onTemporaryAssignmentWritten`, `onUserWritten`, `reconcileBusRtdb`, `reconcileOperationalRtdb`, `registerBusAccount`, `requestAdminPasswordReset`, `resetDriverPassword`, `resolveAdminLogin`, `reviewStopCoordinateSubmission`, `setBusDriverAssignment`, `submitStopCoordinates`, `toggleBusActiveStatus`, `toggleDriverActiveStatus`, `updateBusDetails`, `updateDriverEmail`.
  - *(Note: `onUserWritten` and `resolveAdminLogin` show zero logic changes; only adjacent M1/M2 code was inserted after their blocks.)*
- **2 / 27 existing functions have additive M1 changes** (`createDriverAccount` via `processCreateDriverAccount`, `updateDriverStaffProfile` via `processUpdateDriverStaffProfile`):
  - Enforce driver phone-number uniqueness (prevents ambiguous M1 mobile login).
  - Write additive `permanentDriverId: cleanId.toUpperCase()` on driver creation.
  - **Backward-compatibility impact**: None on existing drivers/students/GPS/swaps/temp assignments; only rejects creating/updating a driver with a duplicate phone number.

### 2. Review of 22 New Functions
- **M1 (`1`)**: `loginDriverWithIdentifier` (`backend/functions/index.js`, `onCall`, rate-limited, server-side Identity Toolkit password check, returns custom token without exposing internal email/password).
- **M2 (`4`)**: `createMasterStop`, `updateMasterStop`, `matchStopCandidate`, `migrateStopsToMaster` (`index.js` + `stopMaster.js`, `onCall`, `verifyActiveAdmin`).
- **M3–M10 (`17`)**: `createAnnualAllocationDraft`, `updateAnnualAllocationDraft`, `duplicateAnnualAllocationVersion`, `archiveAnnualAllocation` (`annualAllocation.js`); `parseAllocationDocument` (`documentParser.js`); `runAllocationMatching`, `confirmAllocationMatch` (`matchingEngine.js`); `runAllocationValidation`, `resolveValidationIssue` (`validationEngine.js`); `saveAnnualRouteDraftReview` (`mapReview.js`); `checkAllocationReadiness`, `approveAnnualAllocation`, `publishAnnualAllocation` (`publicationEngine.js`); `comparePublicationSnapshots`, `createRollbackDraft`, `runOperationalReconciliation`, `repairOperationalMismatch` (`historyRollbackReconcile.js`).
- All `21` M2–M10 callables enforce `verifyActiveAdmin`, validate inputs, map errors safely without exposing secrets, and **never** bypass explicit admin approval or auto-publish allocations.

### 3. Deployment Manifest (`49` Functions — `nodejs22`, `asia-south1`)
- **Triggers (`7` `onWrite`)**: `onUserWritten`, `onBusAssignmentWritten`, `onTemporaryAssignmentWritten`, `onBusSwapWritten`, `onAnnouncementWritten`, `onLiveLocationWritten`, `onLocationSourceWritten` (`index.js`, no public IAM invoker).
- **Scheduled (`1` `pubsub` every 5m)**: `reconcileOperationalRtdb` (`index.js`, no public IAM invoker).
- **Callables (`41` `onCall`)**: `19` existing + `22` new (`index.js` + `annualAllocation.js`, `documentParser.js`, `matchingEngine.js`, `validationEngine.js`, `mapReview.js`, `publicationEngine.js`, `historyRollbackReconcile.js`, `stopMaster.js`). Env: `WEB_API_KEY`, `ENFORCE_APP_CHECK=false`. IAM: `roles/cloudfunctions.invoker` for `allUsers` on `onCall` endpoints only for Firebase CORS `OPTIONS` & callable transport.

### 4. Rollback Confidence & Final Regression
- **Rollback Confidence**: **`PARTIALLY VERIFIED`** (`git archive HEAD` contains all `27` prior functions + configs; `gs://gcf-sources-1060047769100-asia-south1/` is accessible; byte-for-byte archive diff not executed).
- **Final Pre-Deploy Regression**: `M1` (`8/8`), `test_fleet_driver_lifecycle.js` (`54/54`), `test_all_callables_security.js` (`179/179` across 35 privileged callables), `M2` (`12/12`), `M3` (`13/13`), `M4` (`7/7`), `M5` (`26/26`), `M6` (`34/34`), `M7` (`5/5`), `M8` (`40/40`), `M9` (`5/5`), `M10` (`4/4`), and `website` production build (`10.36s`) all passed.
- **Final Recommendation**: Ready for **Phase 3** Cloud Functions deployment (`firebase.cmd deploy --only functions --project college-bus-tracker-prod --config backend/firebase.json`, without `--force`) upon explicit operator approval.

---

## PHASE 3 — EXECUTED CLOUD FUNCTIONS DEPLOYMENT RECORD (`2026-11-28 20:03 IST`)

- **Classification**: **`CLOUD FUNCTIONS DEPLOYMENT VERIFIED`**
- **Production Project**: `college-bus-tracker-prod` · **Region**: `asia-south1` · **Runtime**: `nodejs22` (1st Gen)
- **Command Executed**: `firebase.cmd deploy --only functions --project college-bus-tracker-prod --config backend/firebase.json` (without `--force`; exit code `0`)
- **Inventory Verified**: `49 / 49` `ACTIVE` `nodejs22` functions (`41` `onCall` + `7` Firestore/RTDB `onWrite` triggers + `1` scheduled `pubsub` `reconcileOperationalRtdb`); `27` updated, `22` created, `0` deleted.
- **IAM Verified**: `loginDriverWithIdentifier` and `createAnnualAllocationDraft` confirmed `roles/cloudfunctions.invoker` -> `allUsers` automatically bound on creation (no broad project IAM changes).
- **Live Verification & Logs**:
  - `16 / 16` `OPTIONS` CORS preflight probes (`Origin: https://fleetx-bk.vercel.app`) returned HTTP `204`.
  - `14 / 14` unauthenticated `POST` probes to privileged M2–M10 callables returned HTTP `401` (`UNAUTHENTICATED`).
  - `gcloud functions logs read` (`asia-south1`, `limit=25`) showed clean execution (`204` / `401` unauth rejections), zero crashes, and zero secret exposure.
- **Recovery Status**: Phase 2 backups (`20261128-1922`) intact; Git `HEAD` (`a7e26f64d67b77de59ddd20387d421f76846837c`) + `gcf-sources` available for rollback (`PARTIALLY VERIFIED`).


---

## PHASE 4 — FIREBASE SECURITY RULES FINAL AUDIT

- **Status**: **AUDITED — AWAITING SEPARATE EXPLICIT DEPLOYMENT APPROVAL** (no rules deployed yet).
- **Target Project**: `college-bus-tracker-prod`
- **Rules Files Audited**:
  - `backend/firestore.rules`
  - `backend/database.rules.json`
  - `backend/storage.rules`

### 1. Firestore Rules Audit (`backend/firestore.rules`)
All changes relative to Git `HEAD` (`a7e26f64d67b77de59ddd20387d421f76846837c`) are **strictly additive**:
- `stops/{masterStopId}` (M2 Stop Master): `allow read: if true; allow write: if isAdmin();` — matches `routes/{routeId}` public read for student transit maps while restricting writes to active `ADMIN`.
- `annual_allocations/{allocationId}` (M3): `allow read: if isAdmin(); allow write: if false;`
- `allocation_publications/{publicationId}` (M3/M8): `allow read: if isAdmin(); allow write: if false;`
- `publication_locks/{lockId}` (M8): `allow read: if isAdmin(); allow write: if false;`
- `allocation_snapshots/{snapshotId}` (M8): `allow read: if isAdmin(); allow write: if false;`
- `reconciliation_reports/{reportId}` (M10): `allow read: if isAdmin(); allow write: if false;`
- `reconciliation_repairs/{repairId}` (M10): `allow read: if isAdmin(); allow write: if false;`
- **Existing collections**: `users`, `public_driver_directory`, `public_bus_contacts`, `buses`, `bus_number_index`, `bus_registration_index`, `routes`, `bus_swaps`, `calendar_exceptions`, `operating_schedule`, `stop_requests`, `temporary_assignments`, `announcements`, `student_feedback`, `bus_swap_history`, `driver_replacement_history`, `history_audit_logs`, `student_installations`, `student_analytics_daily`, `stop_location_submissions`, `security_rate_limits` are **100% unchanged**; zero existing restrictions weakened.

### 2. Realtime Database Rules Audit (`backend/database.rules.json`)
Only one node was added relative to Git `HEAD`:
- `operational_state`: `{ ".read": true, ".write": false }`
  - Verified writers in `backend/functions/publicationEngine.js` (`L542–552`) and `backend/functions/historyRollbackReconcile.js` (`L843–850`): writes ONLY `{ academicYear, allocationId, allocationVersion, publicationId, fencingToken, publishedAt }` under `operational_state/annual_publication`.
  - Contains **zero PII, zero driver credentials, zero private IDs, and zero secrets**.
  - Client writes (`PUT`/`PATCH`/`DELETE`) are blocked for all callers including active `ADMIN` (Admin SDK Cloud Functions only).
- **Existing RTDB paths** (`users/$uid`, `bus_operators/$busId`, `live_locations/$busId`, `location_sources/$busId/$sourceId`, `bus_beacons/$busId`, `bus_travel_paths/$busId`): **100% unchanged**.

### 3. Storage Rules Audit (`backend/storage.rules`)
- Added `match /annual_allocations/{allocationId}/{fileName}`:
  - `allow read: if isActiveAdmin();`
  - `allow create, update: if isActiveAdmin() && fileName.matches('^.+\\.(pdf|xlsx|xls|csv)$') && request.resource != null && request.resource.size > 0 && request.resource.size <= 15 * 1024 * 1024;`
  - `allow delete: if isActiveAdmin();`
- Existing `match /route_schedules/{fileName}` (`allow read: if true;`, active `ADMIN` PDF `<= 15 MB` upload/delete) is **100% unchanged**.

### 4. Backward Compatibility Matrix (Changed / Added Paths)
| Store | Path / Collection | Git `HEAD` | Proposed Rule | Impact |
|---|---|---|---|---|
| Firestore | `stops/{masterStopId}` | Not defined | Public read; active `ADMIN` write | Additive; matches `routes/{routeId}` |
| Firestore | `annual_allocations/{allocationId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| Firestore | `allocation_publications/{publicationId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| Firestore | `publication_locks/{lockId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| Firestore | `allocation_snapshots/{snapshotId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| Firestore | `reconciliation_reports/{reportId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| Firestore | `reconciliation_repairs/{repairId}` | Not defined | Active `ADMIN` read; client write denied | Additive; backend Admin SDK only |
| RTDB | `operational_state` | Not defined | Public read; client write denied | Additive; metadata-only (`annual_publication`) |
| Storage | `annual_allocations/{allocationId}/{fileName}` | Not defined | Active `ADMIN` R/W/D; `<= 15 MB`; `pdf\|xlsx\|xls\|csv` | Additive; `route_schedules/` unchanged |

### 5. Emulator Rules Test Verification (6 Caller Contexts)
Executed `firebase emulators:exec --config backend/firebase.json --project demo-fleetx-test --only auth,firestore,database,storage` against `test_phase4_rules_audit.js`:
- **Callers tested**: Unauthenticated, `USER`, `STUDENT`, `DRIVER`, `inactive ADMIN` (`active: false`), `active ADMIN` (`active: true`).
- **Result**: **92 passed, 0 failed**.
  - `routes/ROUTE-01` & `stops/MSTOP-01`: all 6 callers read (`200`); only `active ADMIN` writes (`200`), all other 5 denied (`403`).
  - `annual_allocations/A1`, `allocation_snapshots/S1`, `reconciliation_reports/R1`: only `active ADMIN` reads (`200`), all other 5 denied (`403`); all 6 callers denied on write (`403`).
  - RTDB `operational_state/annual_publication` & `live_locations/BUS-01`: all 6 callers read (`200`); all 6 callers denied on `PUT` to `operational_state/annual_publication` (`401`/`403`).
  - Storage `route_schedules/test.pdf`: all 6 callers read (`200`); `active ADMIN` PDF upload succeeds (`200`).
  - Storage `annual_allocations/A1/test.csv`: only `active ADMIN` reads & uploads (`200`); all other 5 denied on both read & upload (`403`); `.exe` upload by `active ADMIN` denied (`403`).

### 6. Prepared Phase 4 Deployment Commands & Rollback (NOT EXECUTED)
1. **Firestore Rules**:
   - Command: `npx firebase-tools deploy --only firestore:rules --project=college-bus-tracker-prod --config backend/firebase.json`
   - Impact: Activates rules for `stops` and M3–M10 admin/backend-only collections; zero changes to existing collections.
   - Rollback: Restore `backend/firestore.rules` from `a7e26f64d67b77de59ddd20387d421f76846837c` (or Phase 2 backup `20261128-1922`) and re-run `deploy --only firestore:rules --project=college-bus-tracker-prod`.
2. **Realtime Database Rules**:
   - Command: `npx firebase-tools deploy --only database --project=college-bus-tracker-prod --config backend/firebase.json`
   - Impact: Adds read-only `operational_state` rule; zero changes to `users`, `bus_operators`, `live_locations`, `location_sources`, `bus_beacons`, `bus_travel_paths`.
   - Rollback: Restore `backend/database.rules.json` from `a7e26f64d67b77de59ddd20387d421f76846837c` and re-run `deploy --only database --project=college-bus-tracker-prod`.
3. **Storage Rules**:
   - Command: `npx firebase-tools deploy --only storage --project=college-bus-tracker-prod --config backend/firebase.json`
   - Impact: Adds `annual_allocations/{allocationId}/{fileName}` active-ADMIN-only rules; `route_schedules/{fileName}` unchanged.
   - Rollback: Restore `backend/storage.rules` from `a7e26f64d67b77de59ddd20387d421f76846837c` and re-run `deploy --only storage --project=college-bus-tracker-prod`.

### 7. Phase 4 Production Deployment Execution — **PHASE 4 DEPLOYMENT VERIFIED**
- **Targeted Storage Negative & Positive Emulator Tests**: **36 passed, 0 failed** (`>15MB` denied, bad MIME type denied, unsupported `.sh`/`.txt` denied, non-active-admin denied, active-ADMIN CRUD verified, `route_schedules` public read & PDF upload intact).
- **Firestore Rules Deployment**: `.\backend\node_modules\.bin\firebase.cmd deploy --only firestore:rules --project=college-bus-tracker-prod --config backend/firebase.json` (`2026-11-28 20:20:00 +05:30` → `20:20:11 +05:30`) — **PASS**.
- **RTDB Rules Deployment**: `.\backend\node_modules\.bin\firebase.cmd deploy --only database --project=college-bus-tracker-prod --config backend/firebase.json` (`2026-11-28 20:21:04 +05:30` → `20:21:12 +05:30`) — **PASS**.
- **Storage Rules Deployment**: `.\backend\node_modules\.bin\firebase.cmd deploy --only storage --project=college-bus-tracker-prod --config backend/firebase.json` (`2026-11-28 20:22:02 +05:30` → `20:22:15 +05:30`) — **PASS**.
- **Production Read-Only Verification**:
  - Firestore: `routes` (`200`), `buses` (`200`), `stops` (`200`), `annual_allocations` unauth (`403`).
  - RTDB: `operational_state/annual_publication` read (`200`), client `PUT` (`401`), `live_locations` (`200`), `bus_operators` (`200`), `bus_beacons` (`200`), `bus_travel_paths` (`200`), `users` unauth (`401`).
  - Storage: `route_schedules/master_all_routes_1791979329097.pdf` (`200`), `annual_allocations` unauth read (`403`) & write (`403`).
- **Logs, Functions, Backups**: `0` `severity>=ERROR` entries in last 30m; `49` functions intact in `asia-south1`; Phase 2 backups (`20261128-1922`) intact; zero production data modified.


---

## PHASE 5 — PRODUCTION STOP MASTER MIGRATION FINAL AUDIT

- **Status**: **`BLOCKED — FIXES REQUIRED`** (Audit & Dry-Run ONLY; zero production writes performed).
- **Target Project**: `college-bus-tracker-prod`

### A. Production Baseline (Read-Only Verified `2026-11-28`)
| Metric | Expected | Actual (`college-bus-tracker-prod`) |
|---|---:|---:|
| Routes | 21 | **21** |
| Embedded stops | 146 | **146** |
| Existing Stop Master records (`stops`) | 0 | **0** |
| Proposed canonical masters | 126 | **126** |
| Exact duplicate merges | 20 | **20** (`MSTOP-ARRIVAL-TO-BITM`: 19 merges across 20 routes; `MSTOP-MOTHI`: 1 merge across `ROUTE-04` & `ROUTE-16`) |
| Fuzzy duplicate suggestions (`>= 0.78` & `>= 0.80`) | 7 | **7** (never auto-merged) |
| Ambiguous duplicates | 0 | **0** |
| Stops without coordinates | 137 | **137** |
| Coordinate-bearing embedded stops | 9 | **9** |
| Invalid coordinates | 0 | **0** |
| Canonical stops requiring review (`needsReview: true`) | 117 | **117** |

### B. Coordinate Safety Audit — **MIGRATION BLOCKER IDENTIFIED**
- **Finding**: In `backend/functions/stopMaster.js` (`buildStopMigrationPlan`, lines `300–301`), stops without valid coordinates are written to `stops/{masterStopId}` with:
  - `latitude: hasCoords ? lat : 0`
  - `longitude: hasCoords ? lng : 0`
  - `needsReview: true`, `reviewReason: "MISSING_COORDINATES"`
- **Impact**: Although `needsReview: true` and `hasValidCoordinates()` (`lat === 0 && lng === 0` -> `false`) prevent map rendering, writing `0, 0` violates the Phase 5 coordinate safety requirement (*"Never interpret `0,0` as a valid replacement for missing coordinates. Preserve missing coordinates as `null` or omit the coordinate fields. If the implementation writes `0,0` for missing coordinates, classify this as a migration blocker."*).
- **Proposed Local Code Correction (NOT deployed)**:
  - In `backend/functions/stopMaster.js` lines `300–301`, change `0` fallback to `null` (`latitude: hasCoords ? lat : null`, `longitude: hasCoords ? lng : null`), and add an explicit `stop.latitude == null || stop.longitude == null` guard in `hasValidCoordinates(stop)`. Re-deploy `migrateStopsToMaster` (or run patched local migration script) before Phase 5 execution.

### C. Preservation, Idempotency & Batching
- `executeStopMigration` only creates `stops/{masterStopId}` docs and updates `routes/{routeId}.stops` arrays to append `masterStopId`, preserving all existing route IDs, route names, bus/driver assignments, legacy `stopId`, `order`, `name`, coordinates, `temporary_assignments`, `bus_swaps`, and RTDB `live_locations`.
- Writes are chunked at `400` operations per Firestore `WriteBatch` (`< 500` limit). Re-runs reuse existing `stops` and `masterStopId` links idempotently (`0` new masters, `0` route updates on second run).

### D. Automated Test Results (Emulator / Offline — Zero Prod Writes)
- `test_m2_stop_master.js`: **12 passed, 0 failed**
- `test_stop_master_edge_cases.js` (diff-name same-coord, >150m ambiguous, invalid coords, >400 batch limit & partial recovery): **5 passed, 0 failed**
- `test_m4_document_parser.js`: **7 passed, 0 failed**
- `test_m5_matching_engine.js`: **26 passed, 0 failed**
- `test_m6_validation_engine.js`: **34 passed, 0 failed**
- `test_m7_map_review.js`: **5 passed, 0 failed**
- `test_m8_publication_engine.js`: **40 passed, 0 failed**
- `test_m9_app_integration.js`: **5 passed, 0 failed**
- `test_m10_history_rollback_reconcile.js`: **4 passed, 0 failed**
- **Total**: **138 passed, 0 failed**.

### E. Backup & Recovery Verification
- Phase 2 Firestore backup confirmed intact: `gs://college-bus-tracker-prod-dr-backups/firestore-20261128-1922/firestore-20261128-1922.overall_export_metadata`.
- Recovery plan: partial migration is identified via routes missing `masterStopId` on stops and safely resumed by re-running `executeStopMigration`; original `routes` documents can be restored from the Phase 2 export without deleting valid `stops` master records.

### F. Coordinate Safety Fix & Re-Verification — **`COORDINATE FIX VERIFIED — READY FOR FINAL MIGRATION AUDIT`**
- **Root Cause**: `buildStopMigrationPlan()` in `backend/functions/stopMaster.js` previously defaulted missing coordinates to `latitude: 0, longitude: 0`, and `hasValidCoordinates()` used raw `Number(stop.latitude)` (converting `null`/`""`/`false` to `0`).
- **Local Fix Applied (NOT deployed)**:
  - Added `parseCoordinateValue()` in `backend/functions/stopMaster.js` to explicitly return `NaN` for `null`, `undefined`, booleans, empty/whitespace strings, and non-numeric values.
  - Updated `hasValidCoordinates()` to use `parseCoordinateValue()` and reject `(0, 0)`, `NaN`, `Infinity`, and out-of-range coordinates.
  - Updated `buildStopMigrationPlan()` to write `latitude: hasCoords ? lat : null` and `longitude: hasCoords ? lng : null` when `!hasCoords` (preserving exact decimal precision for valid coordinates).
- **Updated Tests (`138 passed, 0 failed` + `15` new edge-case assertions)**:
  - Added 15 coordinate safety & precision edge-case tests in `backend/functions/test_m2_stop_master.js` (missing lat/lng, single missing axis, `null`, `undefined`, empty string, non-numeric string, `NaN`, `Infinity`, out-of-range lat/lng, `(0, 0)`, high-precision decimals, numeric strings, existing master reuse).
  - Full M2–M10 emulator regression suite + batch/edge suite (`test_stop_master_edge_cases.js`): **100% PASS**.
  - Website `tsc && vite build`: **PASS** (`built in 12.13s`).
- **Updated Production Read-Only Dry-Run (`college-bus-tracker-prod`, zero writes)**:
  - `21` routes, `146` embedded stops → `126` proposed masters (`20` exact merges, `7` fuzzy review pairs).
  - `137` missing-coordinate embedded stops → **`117`** `needsReview: true` masters all with **`latitude: null, longitude: null`** (`0` masters with `0, 0`).
  - `9` valid-coordinate embedded stops → **`9`** valid masters preserving exact original coordinates.

### G. Corrected `migrateStopsToMaster` Deployment — **`CORRECTED MIGRATION FUNCTION DEPLOYED AND VERIFIED`**
- **Command**: `.\backend\node_modules\.bin\firebase.cmd deploy --only functions:migrateStopsToMaster --project=college-bus-tracker-prod --config backend/firebase.json`
- **Window**: `2026-11-28 20:45:46 +05:30` → `2026-11-28 20:47:32 +05:30` (`exit 0`, no `--force`).
- **Deployed Metadata**: `projects/college-bus-tracker-prod/locations/asia-south1/functions/migrateStopsToMaster`, `status: ACTIVE`, `runtime: nodejs22`, `versionId: "2"`, `updateTime: 2026-11-28T15:17:21.079Z`.
- **Verification**: All `49` functions remain in `asia-south1`; `0` `severity>=ERROR` logs in last 30m; Phase 2 backups (`20261128-1922`) intact; production `stops` collection remains `0` docs (zero production migration executed).


---

## STOP MASTER MIGRATION ADMIN UI — **`IMPLEMENTED AND LOCALLY VERIFIED (NOT DEPLOYED)`**

- **Location**: Admin Portal → **Routes & Stops** → **Stop Master** tab (`website/src/pages/admin/RoutesAndStops.tsx`, `website/src/components/admin/StopMasterMigrationPanel.tsx`, `website/src/services/stopMigrationService.ts`).
- **Callable Integration**: Reuses existing Firebase `functions` (`asia-south1`) and `httpsCallable('migrateStopsToMaster')` with existing `AdminAuthContext` (`ADMIN` + `active === true`) and backend `verifyActiveAdmin` enforcement.
- **Dry-Run & Coordinate Safety Gate**:
  - **Run Dry Run** invokes `migrateStopsToMaster({ dryRun: true })` (zero writes) and displays detailed tabs for Proposed Masters (`null` for unmapped coordinates, never `0,0`), Route Updates, Duplicates (Exact Merges, Fuzzy Suggestions kept separate, Ambiguous), and Coordinates.
  - `validateMigrationDryRunResponse()` blocks execution if any `(0,0)`, invalid coordinate, unflagged missing coordinate, or ambiguous match is detected.
- **Execute Safeguards**:
  - **Execute Stop Master Migration** remains disabled until a fresh, non-stale, safe dry-run passes for an active `ADMIN` with pending work.
  - Opens a confirmation modal (*"You are about to modify production Firestore data."*) showing exact impact counts and blocks concurrent duplicate clicks.
  - Route/Stop Master changes invalidate the preview (`STALE`), requiring a fresh dry-run.
- **Local Verification**:
  - `stopMigrationService` unit tests: **6 passed, 0 failed**
  - `migrateStopsToMaster` 6-role emulator tests (`unauth`, `USER`, `STUDENT`, `DRIVER`, `inactiveAdmin`, `activeAdmin` dry-run + execute + idempotency): **8 passed, 0 failed**
  - Website production build (`tsc && vite build`): **PASS** (`built in 9.65s`)
  - **Deployment Status**: **NOT deployed to production**; zero production writes performed.

### Production Website Deployment (`https://fleetx-bk.vercel.app/`) — **`PRODUCTION ADMIN UI DEPLOYMENT VERIFIED`**
- **Deployment**: `dpl_HFEwziW8FGtH6iu39rqGBcdPQs4U` (`https://fleetx-d5as1n532-bkeshava636-dots-projects.vercel.app` → aliased to `https://fleetx-bk.vercel.app`), `readyState: READY`, `2026-11-28 21:47:03 +05:30` → `2026-11-28 21:47:34 +05:30`.
- **Previous Prod Deployment (Rollback Target)**: `https://fleetx-qketkwy2q-bkeshava636-dots-projects.vercel.app`.
- **Post-Deployment UI Check**: Verified on `https://fleetx-bk.vercel.app/admin/routes` (**Stop Master** tab) with active `ADMIN` session: **Stop Master Migration** panel renders (`IDLE`, `Routes: 21`, `Embedded Stops: 146`, `Existing Masters: 0`), **Run Dry Run** visible, **Execute Stop Master Migration** disabled, zero console/page errors.
- **Production Data Protection**: `stops: 0`, `routes: 21`, `embeddedStops: 146`, zero dry-run or live migration invoked.

### Phase 5 Authenticated Production Dry-Run (`https://fleetx-bk.vercel.app/admin/routes`) — **`READY FOR ADMIN REVIEW`**
- **Execution**: Clicked **Run Dry Run** once as active `ADMIN` (`admin01@collegebus.internal`) on `college-bus-tracker-prod` (`asia-south1`). `OPTIONS` (`204`) + `POST` (`200`) to `migrateStopsToMaster({ dryRun: true })`. **Execute Stop Master Migration** was NOT clicked.
- **Actual Returned Proposal**:
  - `Routes`: **21** | `Embedded Stops`: **146** | `Existing Masters`: **0**
  - `Proposed Canonical Masters`: **126** | `Proposed Route Updates`: **21**
  - `Exact Duplicate Merges`: **20** (`MSTOP-ARRIVAL-TO-BITM`: 20 stops / 19 merges; `MSTOP-MOTHI`: 2 stops / 1 merge)
  - `Fuzzy Suggestions`: **7** (separate, never auto-merged) | `Ambiguous Matches`: **0**
  - `Valid Coordinates`: **10** (10 mapped stops vs 9 in earlier baseline; `136` embedded stops missing coordinates) | `Missing (null)` Masters Requiring Review: **116** | `Invalid`: **0** | `Forbidden (0,0)`: **0**
- **Post-Run Write Check**: `stops: 0`, `routes: 21`, `embeddedStops: 146`, `annual_allocations: 0`, `routesMaxUpdateTime: 2026-11-28T15:13:57.772236Z` (unchanged — **zero production writes**).

### Phase 5 Production Stop Master Migration Execution — **`PRODUCTION MIGRATION COMPLETE & VERIFIED`**
- **Timestamp**: `2026-11-28 ~23:22 +05:30` (`17:52:29Z`)
- **Project / Function**: `college-bus-tracker-prod` / `migrateStopsToMaster` (`asia-south1`, `nodejs22`, `versionId: "2"`, invoked **once** with `dryRun: false` via `https://fleetx-bk.vercel.app/admin/routes` as `ADMIN • Active`).
- **Response**: HTTP `200`, `newMasterStopsCount: 126`, `routesToUpdateCount: 21`, `ambiguousDuplicatesCount: 0`.
- **Independent Firestore/RTDB Verification**:
  - `stops`: **126** unique canonical documents (`10` valid coords, `116` `null` coords with `needsReview: true, reviewReason: "MISSING_COORDINATES"`, `0` `(0,0)`, `0` invalid).
  - `routes`: **21** routes, **146/146** embedded stops linked with valid `masterStopId` (`0` broken links, `0` missing `masterStopId`, all legacy `stopId`/`name`/`order`/coords preserved).
  - Duplicate handling: `MSTOP-ARRIVAL-TO-BITM` (`20` links), `MSTOP-MOTHI` (`2` links), all `7` fuzzy pairs remain distinct canonical docs.
  - Operational isolation: `buses: 22`, `temporary_assignments: 4`, `bus_swaps: 46`, `annual_allocations: 0` (unchanged); RTDB `live_locations` & `operational_state` `200`; `0` `severity>=ERROR` logs; Phase 2 backups (`20261128-1922`) intact.


---

## PHASE 6 — FIRST ANNUAL ALLOCATION PRODUCTION READINESS AUDIT (`READY AFTER SOURCE DOCUMENT CONFIRMATION`)

- **Audit Mode**: Strictly **READ-ONLY** (zero allocations created, zero uploads, zero publications, zero writes).
- **Migrated Data Verified**: `stops: 126` (`10` valid coords, `116` `null` coords with `needsReview: true`, `0` `(0,0)`, `0` invalid), `routes: 21`, `embeddedStops: 146` (`146/146` valid `masterStopId` links), `7` fuzzy pairs separate, `buses: 22`, `drivers: 22` (`22` active), `temporary_assignments: 4`, `bus_swaps: 46`, `annual_allocations: 0`.
- **Annual Allocations UI (`https://fleetx-bk.vercel.app/admin/allocations`)**: Connected to `college-bus-tracker-prod`, `0` console errors, `0` failed API calls; `Create Academic Year` modal (`ACADEMIC YEAR`, `EFFECTIVE FROM`, `EFFECTIVE TO`, `NOTES`), `Academic Years & Drafts (0)`, `Publication History (0)`, `Run Reconciliation` (M10), and draft-scoped M3–M8 stages verified.
- **Storage Source Document Assessment**:
  - `gs://college-bus-tracker-prod.firebasestorage.app/route_schedules/master_all_routes_1791979329097.pdf` (`774,568` B, `21` pages, uploaded `2026-10-14T12:02:10Z`): titled `REGULAR BUS ROUTE FOR THE YEAR 2026-27`, contains `21` bus routes, Bus No., Driver Name & Mobile No., and Morning/Evening stop sequences & timings — **lacks** GPS coordinates, permanent driver IDs, and bus registration numbers, and resides in `route_schedules/`. Owner confirmation is required on whether this PDF is the official source or if a newer allocation file (PDF/XLSX/CSV) should be used.
- **Required Owner Inputs**: Official annual allocation source document (or confirmation of `master_all_routes_1791979329097.pdf`), Academic Year (e.g. `2026-2027`), Effective Start Date, Effective End Date (optional), and confirmation of current driver/bus assignments.


---

## PHASE 6B — DEFER ANNUAL ALLOCATION UNTIL OFFICIAL 2027–2028 DOCUMENT (`READY — WAITING FOR OFFICIAL DOCUMENT`)

- **Decision**: Current **2026–2027** bus operations remain **100% unchanged**. The first FleetX-managed annual allocation cycle is deferred to **Academic Year 2027–2028** until the college releases its official 2027–2028 allocation document and effective dates.
- **Reference Document Only**: `route_schedules/master_all_routes_1791979329097.pdf` (2026–27 schedule) remains a reference artifact only and was NOT uploaded or used to create an allocation draft.
- **Verified Production State (Read-Only)**:
  - `annual_allocations: 0`, `allocation_publications: 0`, `allocation_snapshots: 0`, RTDB `operational_state/annual_publication: null`.
  - `stops: 126` (`10` valid coords, `116` `null` coords flagged `needsReview: true`, `0` `(0,0)`), `routes: 21`, `embeddedStops: 146` (`146/146` valid `masterStopId` links).
  - `buses: 22`, `temporary_assignments: 4`, `bus_swaps: 46`, RTDB `live_locations` (`200`).
