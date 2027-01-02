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

### Audit/history
- Claim stage/assignment/assessment/approval actions are recorded in `claim_event` (event type, from/to stage, summary, actor, timestamp).

### Assumptions / open questions
- A10: REOPEN is modeled as `CLOSED -> SETTLED` (existing code path). Confirm if a distinct REOPEN status is required by business.
- A11: Cancellation is terminal in current design. Confirm if any reopen-from-cancelled is needed.
- A12: Assessment creation is the operational step that produces ASSESSED state; manual ASSESSED transition is not required in normal flow.

---

## 6. Assessment calculation and rounding

### Rules in plain words
- The surveyor enters the estimate line by line. A line is a part (with a material), a labour line, or a painting line.
- Depreciation is worked out for each part from its material. Rubber, nylon, plastic and batteries are 50 percent, fibre is 30 percent, and glass is nil.
- Metal depends on the age of the vehicle: up to 6 months nil, up to 1 year 5 percent, up to 2 years 10, up to 3 years 15, up to 4 years 25, up to 5 years 35, up to 10 years 40, and above 10 years 50.
- The age is counted from 1 January of the year of manufacture to the date of loss. The day a vehicle completes a year still belongs to the band that ends on that day.
- Labour is never depreciated.
- Painting: if the bill does not show a split, 25 percent is taken as material and the rest as labour. The material is depreciated at 50 percent and the labour is not.
- If the policy has the zero depreciation add-on, no line is depreciated.
- The compulsory excess is Rs 1,000 for cars up to 1500 cc, Rs 2,000 for bigger cars, and Rs 100 for two-wheelers. The voluntary excess is added to it. The total excess is deducted once, from the total, not from each line.
- If the excess is more than the admissible total, the payable amount is zero.
- The claim is stopped and flagged if the repair estimate is more than 75 percent of the IDV, or if the amount payable is more than the IDV.

### Rounding rule
- Each line is worked out to six decimal places. No line is rounded to a rupee.
- The excess is deducted once from the total of the lines.
- Only the final net amount is rounded, to the nearest rupee, half up. A remainder of exactly 50 paise rounds up.
- All money is stored as BigDecimal, never as floating point.

### Review cases

#### Case 1: Car without zero depreciation

- Front bumper (plastic): 6,400 × 50% depreciation = 3,200 admissible.
- Bonnet (metal): 11,800 × 15% depreciation = 10,030 admissible.
- Windscreen (glass): 7,250 × 0% depreciation = 7,250 admissible.
- Labour: 4,500 × 0% depreciation = 4,500 admissible.
- Admissible total = 24,980.
- Compulsory excess = 1,000.
- Net payable before rounding = 24,980 − 1,000 = 23,980.
- Final payable = Rs 23,980.
- Stop flag = No.

#### Case 2: Two-wheeler with painting and half-up rounding

- Fuel tank (metal): 5,250 × 40% depreciation = 3,150 admissible.
- Headlamp (plastic): 1,899 × 50% depreciation = 949.50 admissible.
- Painting: 25% material = 750; after 50% depreciation = 375 admissible.
- Painting labour: 75% = 2,250 admissible.
- Other labour: 1,200 admissible.
- Admissible total = 7,924.50.
- Compulsory excess = 100.
- Net before rounding = 7,924.50 − 100 = 7,824.50.
- Final payable (HALF_UP) = Rs 7,825.
- Stop flag = No.

#### Case 3: Zero depreciation and 75% IDV stop

- Door (metal): 50,000; zero depreciation applies = 50,000 admissible.
- Rear bumper (plastic): 20,000; zero depreciation applies = 20,000 admissible.
- Labour: 10,000 admissible.
- Admissible total = 80,000.
- Compulsory excess = 2,000.
- Net payable = 80,000 − 2,000 = 78,000.
- 75% of IDV = 75,000.
- Repair estimate (80,000) exceeds 75% of IDV (75,000).
- Final payable = Rs 78,000.
- Stop flag = Yes.

| Case | Admissible total | Net after excess | Payable | Stopped? |
|---|---:|---:|---:|---|
| 1 | 24,980.00 | 23,980.00 | 23,980 | No |
| 2 | 7,924.50 | 7,824.50 | 7,825 | No |
| 3 | 80,000.00 | 78,000.00 | 78,000 | Yes |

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
