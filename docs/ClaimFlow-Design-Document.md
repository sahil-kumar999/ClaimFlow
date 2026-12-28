# ClaimFlow Design Document

- Project: ClaimFlow (Claims Core) - Motor Claims Management System
- Client context: Sahyadri General Insurance (SGI) motor OD claims (as per BRD and current implementation)
- Version: 1.0 (Draft for mentor review)
- Date: 2026-12-11
- Owner: Sahil / ClaimFlow delivery team
- Status: DRAFT - Pending mentor approval (Day 7 gate)

## Purpose
This document records the agreed design for the ClaimFlow core claims module so implementation, testing, and BRD walkthroughs follow the same rules. It covers organization, branch, user roles, claim numbering, and claim stage sequence. Open items are recorded as assumptions until confirmed.

---

## 1. Organisation

### Design
- `company` is the top-level tenant/organisation (insurance company).
- Every business record is scoped to a company: branches, users, approval limits, policies, import batches/rows, claims, and claim documents/events/assessments.
- Users belong to exactly one company (`app_user.company_id`). A user must not access another company's data.
- Policy and claim records store `company_id` and are validated against the logged-in user's company.
- Approval limits are configured per company and role.

### Seeded organisations (V2 seed)
| Code | Name |
|---|---|
| SGI | Sahyadri General Insurance Company Limited |
| WCG | Western Coast General Insurance |

### Data model (relevant)
- `company(id, code UNIQUE, name)`
- Child tables carry `company_id` FK to `company`.

### Assumptions / open questions
- A1: Multi-company support is retained for platform capability, but Release 1.0 primary operating company is SGI. (Assumption; confirm with mentor/client.)
- A2: No cross-company user access or company-switching in Release 1.0. (Confirmed by current security design.)

---

## 2. Branch

### Design
- A branch belongs to one company (`branch.company_id`).
- Branch code is unique within a company (`UNIQUE(company_id, code)`).
- Policies are linked to a branch; claims inherit/store the policy's branch (`claim.branch_id`) at registration time.
- Claim numbering is scoped by company + branch + financial year (see section 4).
- Users can be mapped to branches via `user_branch` (many-to-many) for branch-level access control.

### Seeded branches (V2 seed)
| Company | Branch code | Branch name |
|---|---|---|
| SGI | PNQ | Pune |
| SGI | KOP | Kolhapur |
| WCG | PAN | Panaji |

### Data model (relevant)
- `branch(id, company_id, code, name, UNIQUE(company_id, code))`
- `user_branch(user_id, branch_id)` mapping table
- `policy.branch_id`, `claim.branch_id` reference `branch`

### Assumptions / open questions
- A3: Branch-level restriction for non-admin users will be enforced using `user_branch` mappings (design intent). Current implementation enforces company isolation and surveyor-assigned visibility; strict branch scoping for all roles is a hardening item.
- A4: SGI Pune (PNQ) and Kolhapur (KOP) are the operational branches for the provided 22,132-row policy file; PAN is seeded for WCG.

---

## 3. User roles

### Roles (system)
| Role | Designation | Primary responsibilities |
|---|---|---|
| ADMIN | Administrator | System/admin operations; override access where explicitly allowed |
| HEAD_OF_MOTOR_CLAIMS | Head of Motor Claims | Highest motor-claims authority; approvals/overrides |
| CLAIMS_MANAGER | Claims Manager | Manage claims, assign surveyor, approve/reject, handle late-report note, cancellation |
| CLAIMS_OFFICER | Claims Officer | Register/manage claims, assign support actions per rules |
| SURVEYOR | Surveyor | Inspect assigned claims, create assessment; sees only assigned claims |
| FINANCE | Finance | Settlement/payment-stage actions (post-approval workflow) |
| VIEWER | Viewer | Read-only access (intended) |

### Access/control rules (implemented design)
- All APIs require JWT except login and health endpoints.
- Company isolation: a user can access only their own company's records.
- Surveyor visibility: surveyor can list/get/act only on claims assigned to them (others hidden).
- Role-based action rules (current):
  - Policy import: ADMIN / HEAD_OF_MOTOR_CLAIMS / CLAIMS_MANAGER
  - Claim register: ADMIN / HEAD_OF_MOTOR_CLAIMS / CLAIMS_MANAGER / CLAIMS_OFFICER
  - Assign surveyor: ADMIN / HEAD_OF_MOTOR_CLAIMS / CLAIMS_MANAGER
  - Transition to SURVEY_ASSIGNED: CLAIMS_MANAGER / CLAIMS_OFFICER (or higher)
  - Transition to INSPECTED: assigned SURVEYOR only
  - Transition to ASSESSED: SURVEYOR / CLAIMS_MANAGER / CLAIMS_OFFICER (or higher); assessment creation also moves INSPECTED -> ASSESSED
  - Approve: via approval endpoint only; CLAIMS_MANAGER / HEAD_OF_MOTOR_CLAIMS / ADMIN
  - Reject: CLAIMS_MANAGER (or higher)
  - Repaired/Settled/Closed: CLAIMS_MANAGER / CLAIMS_OFFICER / FINANCE (or higher)
  - Cancelled: CLAIMS_MANAGER / CLAIMS_OFFICER (or higher)
- Approval controls: cannot approve own assessment (except ADMIN override); approval amount must be within configured role limit (HOM/ADMIN treated as highest authority).
- Required documents (DL, RC, damage photo, garage bill) must be present before approval.

### Approval limits (seeded)
| Role | Max amount (per company seed) |
|---|---:|
| CLAIMS_OFFICER | 50,000.00 |
| CLAIMS_MANAGER | 200,000.00 |

### Assumptions / open questions
- A5: HEAD_OF_MOTOR_CLAIMS and ADMIN are treated as top-approval authorities (no numeric cap in seed). Confirm numeric cap/policy with mentor.
- A6: VIEWER is read-only by design; explicit read-only endpoint guards are a hardening item.
- A7: Finance role is included for settlement-stage actions; detailed finance posting/integration is out of current scope.

---

## 4. Claim numbering

### Format
`{BRANCH_CODE}/{FINANCIAL_YEAR}/{SEQUENCE}`

Example: `PNQ/2026-27/000001`

- `BRANCH_CODE`: branch code (e.g., `PNQ`, `KOP`)
- `FINANCIAL_YEAR`: Indian FY `YYYY-YY` (e.g., `2026-27`)
- `SEQUENCE`: 6-digit zero-padded number (e.g., `000001`)

### Rules
- Sequence is generated per **company + branch + financial year**.
- Financial year is Indian FY (April-March) derived from claim `reportedOn` date:
  - If month >= April: FY starts current year
  - Else: FY starts previous year
  - Format: `YYYY-YY` (e.g., `2026-27`)
- Sequence starts at 1 and increments by 1 (`000001`, `000002`, ... zero-padded to 6 digits).
- Claim stores `claim_number`, `financial_year`, `sequence_number`, `branch_id`, `company_id`.

### Generation decision (sequence vs locked counter)
**Chosen:** DB-backed locked counter table (`claim_number_seq`) with an atomic upsert:
`INSERT ... ON CONFLICT (company_id, branch_id, financial_year) DO UPDATE SET last_number = claim_number_seq.last_number + 1 RETURNING last_number`.

Why this over a database sequence object:
- Numbering must restart at 1 for every **company + branch + financial year** combination. A Postgres sequence object would require creating/managing one sequence per combination (dynamic DDL) or one shared sequence (cannot reset per branch/FY).
- The counter table naturally keys by `(company_id, branch_id, financial_year)` and gives a single atomic increment point per key.
- `ON CONFLICT ... DO UPDATE ... RETURNING` takes a row-level lock for the counter row, so concurrent registrations serialize on that key and cannot get duplicates.
- Allocation runs inside the registration transaction (`@Transactional`), so successful registrations produce consecutive numbers with no gaps.

**Not chosen:** global/per-entity database sequence - does not model per-branch/per-FY reset cleanly and is harder to audit/operate.

### Data model (relevant)
- `claim_number_seq(company_id, branch_id, financial_year, last_number, PRIMARY KEY(company_id, branch_id, financial_year))`
- `claim(... claim_number UNIQUE(company_id, claim_number), sequence_number, financial_year, UNIQUE(company_id, branch_id, financial_year, sequence_number))`

### Verification
- Automated integration test: `ClaimNumberConcurrencyIntegrationTest` starts 20 parallel registrations for one company+branch+FY and asserts 20 unique claim numbers, no gaps, and consecutive sequence values `000001`..`000020` with prefix `PNQ/2026-27/`.

### Assumptions / open questions
- A8: Number is issued at registration time using `reportedOn` date (current implementation). Confirm if business expects loss-date or registration-date basis.
- A9: Successful parallel registrations produce consecutive numbers with no gaps (verified by concurrency test). If a registration transaction rolls back after allocation in a future flow, gap-handling policy should be confirmed with business (current implementation allocates inside the same DB transaction).

---

## 5. Claim stage sequence

### Stage sequence (canonical)
`REGISTERED -> SURVEY_ASSIGNED -> INSPECTED -> ASSESSED -> APPROVED/REJECTED -> (REPAIRED for approved) -> SETTLED -> CLOSED`

Allowed transitions (implemented):
| From | Allowed to | Notes |
|---|---|---|
| REGISTERED | SURVEY_ASSIGNED, CANCELLED | Survey assignment required before SURVEY_ASSIGNED |
| SURVEY_ASSIGNED | INSPECTED, CANCELLED | INSPECTED by assigned surveyor |
| INSPECTED | ASSESSED, CANCELLED | Assessment creation can auto-move INSPECTED to ASSESSED |
| ASSESSED | APPROVED, REJECTED, CANCELLED | APPROVED only via approval endpoint (limits/checks) |
| APPROVED | REPAIRED |  |
| REJECTED | CLOSED | Rejection requires fixed reason + mandatory note |
| REPAIRED | SETTLED |  |
| SETTLED | CLOSED |  |
| CLOSED | SETTLED | Reopen path (controlled) |
| CANCELLED | (none) | Terminal; requires reason + note |

### Business rules enforced
- No stage skipping (only configured transitions allowed).
- Claim must be assigned a surveyor before moving to SURVEY_ASSIGNED.
- Surveyor can act only on assigned claims.
- Rejection requires reason from fixed list and mandatory note.
- Cancellation requires reason and mandatory note.
- Late report (> 7 days after loss) requires claims manager note at registration.
- Policy must be in force on loss date; TP-only policy cannot be registered as own-damage claim.
- Assessment allowed only in INSPECTED/ASSESSED; approval allowed only in ASSESSED.
- Approval blocked when assessment is stopped (repair > 75% of IDV or payable > IDV), required docs missing, approver lacks limit, or approver is same as assessor (except ADMIN override).

### Policy Coverage Validation (Week 3)

**Business Rule:**
A policy is considered in force on the date of loss when the date of loss falls on or between the policy start date and policy end date, inclusive of both dates.

**Validation Requirements:**
- Claim registration must validate the policy coverage against the date of loss.
- If the date of loss is within the policy coverage period, claim registration is allowed.
- If the date of loss is before the policy start date or after the policy end date, claim registration must be refused with a validation error.

**Expected Test Scenarios:**
1. Valid coverage: Register a claim when the date of loss falls within the policy period. The claim should be registered successfully.
2. Invalid coverage: Attempt registration when the date of loss is outside the policy period. The system should reject the request with a validation error.

**Implementation:** Validation is enforced in `ClaimService` using `CoverRules.inForce()`.

**Testing:** Covered by JUnit tests in `ClaimServiceTest`.

### Audit/history
- Claim stage/assignment/assessment/approval actions are recorded in `claim_event` (event type, from/to stage, summary, actor, timestamp).

## 6. Claim document management (Week 4)
- Endpoints under `/api/v1/claims/{claimId}/documents`: `POST` (multipart `docType` + `file`), `GET` (list), `GET /missing` (requirements), `GET /{docId}/download` (authenticated view/download).
- Accepted document categories (`DocType`): `DRIVING_LICENCE`, `REGISTRATION_CERTIFICATE`, `DAMAGE_PHOTO` (accident/damage photos), `GARAGE_BILL` (repair bills / PDF documents).
- Server-side validation (`DocumentContentValidator`):
  - Maximum file size: 10 MB (`claimflow.documents.max-file-size`, `spring.servlet.multipart.max-file-size`); oversized requests return `413 FILE_TOO_LARGE`.
  - Allowed formats: JPG/JPEG, PNG, PDF. `DAMAGE_PHOTO` accepts images only (JPG/PNG).
  - Actual file content is inspected via magic bytes (`FF D8 FF` JPEG, PNG signature, `%PDF-` + `%%EOF`), never the client `Content-Type` or extension alone. Extension must match sniffed content; spoofed, unsupported, empty or oversized files are rejected with `422 VALIDATION` (or `413`) and no file/DB record is written.
  - `detected_type` stores the server-detected MIME type and is used for download `Content-Type`.
- Required documents by claim type (`RequiredDocuments.forClaim` / claim settlement mode), enforced before approval and displayed in the dashboard:
  - `REIMBURSEMENT` (own damage): driving licence, registration certificate, damage photo, garage bill.
  - `CASHLESS`: driving licence, registration certificate, damage photo (garage bill accepted as optional supporting document).
- Storage: local disk under `claimflow.storage.documents/<companyId>/<claimId>/<storageKey>`; access is company-scoped and surveyor-visibility enforced.

### Assumptions / open questions
- A10: REOPEN is modeled as `CLOSED -> SETTLED` (existing code path). Confirm if a distinct REOPEN status is required by business.
- A11: Cancellation is terminal in current design. Confirm if any reopen-from-cancelled is needed.
- A12: Assessment creation is the operational step that produces ASSESSED state; manual ASSESSED transition is not required in normal flow.
- A13: Claim type for required-document rules is derived from settlement mode (`REIMBURSEMENT` vs `CASHLESS`); garage bill is mandatory only for reimbursement claims. Confirm with mentor if cashless claims must also always provide a garage bill.

---

## Compliance mapping (BRD/assignment)
- Organisation/Branch/User roles/Claim numbering/Stage sequence: covered in sections 1-5.
- Company isolation + surveyor-only-assigned visibility: covered in sections 1 and 3.
- Stage no-skip rule and audit trail: covered in section 5.
- Claim number format and FY/branch scoping: covered in section 4.

## Approval
- Mentor review: __________________________
- Decision: APPROVED / CHANGES REQUESTED
- Date: __________________________
- Comments: __________________________

## Change log
| Version | Date | Author | Change |
|---|---|---|---|
| 1.0 (Draft) | 2026-12-11 | Sahil / Codex assist | Initial design document covering required 5 sections |
| 1.1 | 2026-12-28 | Sahil | Added Week 4 claim document management rules and assumption A13 |
