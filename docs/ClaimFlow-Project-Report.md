# ClaimFlow — Project Report

**Submission window:** 31 December 2026 – 5 January 2027
**Working branch:** `feature/sahil-security` (head `f6d5566` at time of report; pending promotion to `main`)
**Repository:** https://github.com/sahil-kumar999/ClaimFlow.git

---

## 1. Executive summary
ClaimFlow is a multi-tenant motor insurance claims processing system built for Sahyadri General Insurance Company Limited (SGI) with support for additional companies. It covers policy CSV ingestion, claim registration with concurrency-safe numbering, surveyor assignment, inspection/assessment with depreciation rules, approval limits, stage transitions with audit history, and claim document management with server-side content validation.

The React 18 dashboard is served alongside a Java 21 / Spring Boot 3 REST API backed by PostgreSQL, with Flyway migrations and JWT authentication. Local infrastructure runs via Docker Compose; deployment to Render is prepared with a multi-stage `Dockerfile` and `render.yaml`.

## 2. Technology stack
| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Security, Spring Data JPA, Flyway, Hibernate, JUnit 5, Mockito |
| Database | PostgreSQL 16 |
| Async / cache | Spring `@Async` in-process worker; RabbitMQ and Redis provided in local Compose |
| Frontend | React 18, TypeScript, Vite 5, Lucide icons |
| Local run | Docker Compose, VS Code tasks/launch configs, Maven wrapper |
| Deployment | Render Blueprint (`render.yaml`) + multi-stage `Dockerfile` (single web service) |

## 3. Modules delivered

### Week 1 — Core claims foundation
- Company / branch / user / role / approval-limit / policy / claim / assessment / event / document schema (`V1__schema.sql`, `V2__seed.sql`).
- JWT login (`POST /api/auth/login`), stateless security filter, role-based endpoint rules.
- Claim stage rules (`StageRules`), assessment line depreciation explanations (`MoneyRules`), approval limits and self-approval restriction.

### Week 2 — Tenant isolation, concurrency and async import
- `V4__company_scope.sql` adds `company_id` FK + composite index to every business table; APIs resolve company from the authenticated user via `CurrentUserService`, never from a trusted client `companyId` (client value is compared and rejected with `403` on mismatch). Surveyors see and act only on claims assigned to them.
- Claim numbering `{BRANCH_CODE}/{FINANCIAL_YEAR}/{000001}` using Indian FY (Apr–Mar) from `reportedOn`, allocated atomically per company + branch + FY with `INSERT ... ON CONFLICT ... DO UPDATE ... RETURNING last_number` (`ClaimNumbers`) inside the registration transaction. Verified by `ClaimNumberConcurrencyIntegrationTest` (20 parallel registrations → 20 consecutive numbers, no duplicates/gaps).
- CSV policy import: `POST /api/v1/policy-imports` returns `202 PENDING`, transitions `PENDING → RUNNING → COMPLETE/FAILED` via post-commit `@Async` `PolicyImportWorker`, persists batch and per-row results (`LOADED`, `CORRECTED`, `UNCHANGED`, `LEFT_OUT`) and failure messages. Same company + SHA-256 identical file re-upload returns the existing batch with no duplicate policies (`PolicyImportServiceIntegrationTest`).

### Week 3 — Coverage validation and dashboard redesign
- Policy coverage validation (`CoverRules.inForce`): date of loss must fall within policy start/end dates inclusive; TP-only policies cannot be used for own-damage claims; late reports (> 7 days) require manager note.
- Redesigned login, sidebar shell, claims dashboard with live stats/search/stage filter/badges, register/actions/assessment tabs, policy import and status polling. API errors display status + message; `401` clears the token and redirects to login. Dashboard cards recompute after register/assign/transition/assessment/approve. Keep-new-design mentor feedback followed (no further colour/layout churn).

### Week 4 — Claim document management
- Endpoints under `/api/v1/claims/{claimId}/documents`: multipart upload (`docType` + `file`), list, `/missing` requirements, and authenticated `/{docId}/download`.
- Accepted categories: driving licence, registration certificate, accident/damage photos (`DAMAGE_PHOTO`), repair bills / PDFs (`GARAGE_BILL`).
- Server-side validation (`DocumentContentValidator`): 10 MB cap (`413 FILE_TOO_LARGE`), allowed JPG/JPEG/PNG/PDF, images-only for damage photos, and **magic-byte content inspection** (`FF D8 FF`, PNG signature, `%PDF-` + `%%EOF`). Extension must match detected content; client `Content-Type` is ignored for trust decisions. Spoofed, mismatched, unsupported, empty or oversized files are rejected before any file or DB write. `detected_type` records the sniffed MIME and is used for download `Content-Type`.
- Required documents by claim settlement type (`RequiredDocuments.forClaim`), enforced before approval and displayed in the dashboard: `REIMBURSEMENT` requires DL + RC + damage photo + garage bill; `CASHLESS` requires DL + RC + damage photo (garage bill optional).
- Dashboard `Documents` tab and per-claim `Docs` action show required/missing badges, upload form, document table and authenticated View/download (`apiDownload`).

## 4. Security and data isolation
- Stateless JWT (`CLAIMFLOW_JWT_SECRET`), BCrypt password hashes.
- Every business table carries `company_id` with FK; every service method enforces `CurrentUserService.requireCompany(...)` and role checks.
- Surveyor visibility enforced on claims, events, assessments and documents; unauthorized claims are hidden as `404` to prevent existence disclosure.
- Uploaded files are stored under `claimflow.storage.documents/<companyId>/<claimId>/<storageKey>` with sanitized names and path-traversal checks; downloads require authentication and company/claim scope.

## 5. Testing and verification evidence
**Automated test suite:** `mvn test` → **34 tests, 0 failures, 0 errors, 0 skipped** (with Docker/Testcontainers available). Frontend `npm run build` (`tsc -b && vite build`) passes.

Key tests:
- `ClaimNumberConcurrencyIntegrationTest` — 20 parallel registrations, consecutive numbers, no duplicates/gaps.
- `ClaimCompanySecurityIntegrationTest` — cross-company and surveyor visibility enforcement.
- `PolicyImportServiceIntegrationTest` — identical-file re-import idempotency.
- `ClaimServiceTest`, `ClaimServiceTransitionTest`, `StageRulesTest`, `StageRulesAllMovesTest` — coverage validation, stage rules, role gates.
- `DocumentContentValidatorTest` (8), `DocumentServiceTest` (3), `RequiredDocumentsTest` (2) — valid formats, spoofed files, extension mismatch, unsupported types, oversized files, claim-type requirements, no-write-on-rejection.

**Live API smoke evidence (local, admin/Admin@123):**
- SGI file `SGI_MOTOR_POLICIES_18NOV.csv`: Batch `#6 COMPLETE`, `totalRows=22132` (Loaded 0, Corrected 864, Unchanged 18010, Left out 3258); identical re-upload returned the same batch `#6`; policy count before/after remained `18220`.
- Claim registration produced `PNQ/2026-27/000002`; dashboard cards updated on reload.
- Document upload on claim 2: PNG (damage photo) and PDF (garage bill) accepted with detected MIME `image/png` and `application/pdf`; `/missing` updated accordingly; download returned `200 application/pdf`.
- Invalid uploads rejected: spoofed `.pdf` with plain text `422`, PNG named `.pdf` `422`, `.exe` `422`, PDF as damage photo `422`, 11 MB file `413 FILE_TOO_LARGE`; wrong company `403`.

## 6. Team contributions (from git history)
| Contributor | Commits | Contribution |
|---|---:|---|
| Sahil Kumar | 16 | Project lead; security/tenant isolation, async CSV import + idempotency, concurrency-safe numbering, design document, frontend redesign, Week 4 document validation + UI, tests, deployment configs |
| Rahul Joshi | 3 | Policy import/loader and CSV coverage work |
| Rahul Mangesh Joshi | 2 | Coverage validation test and related doc note |
| RavinaMisal123 | 2 | Frontend/UI contributions |
| chanakshi | 1 | Early module contributions |

Safe teammate test additions were cherry-picked/salvaged onto `feature/sahil-security` (`1b20baf`, `955c6ff`) rather than merging divergent branches directly.

## 7. Assumptions pending mentor confirmation
A1–A12 are recorded in `docs/ClaimFlow-Design-Document.md`; notable ones: branch-level restriction for non-admin users (A3), approval caps for ADMIN/HOM (A5), FY basis from `reportedOn` (A8), REOPEN as `CLOSED -> SETTLED` (A10), and no manual `ASSESSED` transition (A12).
**A13 (Week 4):** claim type derived from settlement mode, garage bill mandatory only for `REIMBURSEMENT` claims — awaiting mentor approval.

## 8. Run and deployment

### Local (VS Code)
1. Open workspace root; ensure Docker Desktop is running (`docker compose up -d` starts Postgres/Redis/RabbitMQ).
2. `Ctrl+Shift+B` → `Run ClaimFlow (Fresh)` starts backend + Vite dev via `.vscode/tasks.json` (env vars inlined to match `.env`).
3. `http://localhost:5173`, login `admin` / `Admin@123`.

### Render (Blueprint)
1. Push final branch to `main`, then in Render choose **New → Blueprint** pointing at the GitHub repo.
2. `render.yaml` provisions managed PostgreSQL (`claimflow-db`) and the `claimflow` Docker web service; `CLAIMFLOW_JWT_SECRET` is generated automatically.
3. Health check: `/actuator/health`. Serve the built React SPA and REST API from the same origin (`Dockerfile` copies `frontend/dist` into Spring static resources; `SpaWebConfig` provides client-side route fallback).
4. **Storage caveat:** Render's local filesystem is ephemeral on free plans; uploaded documents under `/app/storage` persist across restarts only if a Render Disk or object storage is attached. Attach a disk/volume before production use.

## 9. Risks and next steps before 5 Jan 2027
1. Promote `feature/sahil-security` → `main` after mentor confirmation of the final branch/team contributions.
2. Deploy via Render Blueprint and smoke-test live URL (login, claim list, register, CSV import status, document upload/rejection).
3. Obtain and answer the actual change request (within two working days of receipt).
4. Confirm A13 (and remaining A1–A12) with mentor; update rules if required.
5. Record 60–90 s demo video, mentor-format feedback video, and complete final rehearsal.

## 10. Supporting documents
- `docs/ClaimFlow-Design-Document.md` — organisation, branch, roles, numbering, stage sequence, document rules, assumptions A1–A13, approval sign-off section.
- `docs/ClaimFlow-Demo-Script.md` — 60–90 second demo walkthrough and acceptance checks.
- `docs/Change-Request-Reply-Template.md` — editable acknowledgement/action-plan template (2-working-day response).
- `docs/Feedback-Video-Outline.md` — fill-in outline for the mentor's feedback video.

## 11. Render image verification
The production `Dockerfile` image was built locally (`claimflow-render-check`) and run with the `staging` profile against local PostgreSQL (no Redis/RabbitMQ): `/actuator/health` = `UP`, SPA `/` and `/claims` = `200`, `POST /api/auth/login` = `200`, `GET /api/v1/claims?companyId=1` returned 2 claims. Health indicators for Redis and RabbitMQ are disabled in the staging profile so a PostgreSQL-only Render deployment reports `UP`.
