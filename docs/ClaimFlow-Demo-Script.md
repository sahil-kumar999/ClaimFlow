# ClaimFlow — 60–90 second demo script

**Target duration:** 75 seconds (safe range 60–90 s)
**Environment:** local `http://localhost:5173` (or live Render URL once deployed)
**Login:** `admin` / `Admin@123`
**Recording tip:** browser at 1280×720, hide tabs/bookmarks bar (F11), keep cursor movement deliberate, do not show secrets or `.env`.

| Time | Action on screen | Point to highlight |
|---:|---|---|
| 0–8 s | Open `http://localhost:5173`, log in as `admin / Admin@123` | JWT auth, role-based access |
| 8–18 s | Claims Dashboard: show 4 summary cards, search/filter, claim list with claim numbers like `PNQ/2026-27/000002` | Company-scoped dashboard, `{BRANCH}/{FY}/{seq}` numbering |
| 18–30 s | **Documents tab** → select claim 2 → show required-doc badges → upload `damage.png` (`DAMAGE_PHOTO`) and `bill.pdf` (`GARAGE_BILL`) → click **View** on PDF | Week 4: photos/bills/PDFs, detected MIME, authenticated viewing, live badge update |
| 30–40 s | Try uploading `fake.pdf` (plain text renamed `.pdf`) → show `422: File content is not a valid JPG, PNG or PDF file`; try 11 MB file → `413 FILE_TOO_LARGE` | Real content validation, not just extension; size cap |
| 40–52 s | **Policy Imports** → upload CSV → show `PENDING → RUNNING → COMPLETE` polling and row counts (Loaded/Corrected/Unchanged/Left out) → re-upload same file and show same batch returned | Async 202 import, status polling, identical-file idempotency |
| 52–65 s | Back to **Claims list** → click **Manage** on a claim → assign surveyor or move stage → show dashboard cards recompute | Stage rules, audit trail, live stats |
| 65–75 s | Show `docs/ClaimFlow-Design-Document.md` approval section + `mvn test` result `34 tests, 0 failures` (or a still frame) | Design coverage, tested build, submission readiness |

## Pre-recording checklist
- [ ] Docker Desktop running; `claimflow-postgres`, `claimflow-redis`, `claimflow-rabbitmq` up.
- [ ] Backend `/actuator/health` = `UP`, frontend HTTP `200`.
- [ ] Fixtures ready in a temp folder: `damage.png`, `bill.pdf`, `fake.pdf` (text), `oversize.jpg` (11 MB).
- [ ] Browser zoom 100%, notifications/password manager popups dismissed.
- [ ] No `401`/`Forbidden` on screen; if a `403` appears, explain it is expected for `SURVEYOR`/wrong company or avoid it in the main take.

## Mentor's 3 checks (verify during demo)
1. Register claim as `admin` → succeeds with company-scoped claim number.
2. Upload CSV → `PENDING → RUNNING → COMPLETE` visible via polling; re-upload returns same batch.
3. Dashboard cards update after registration/stage change.

## Feedback video
Format and questions have not been supplied yet. Once the mentor sends them, record a separate short video answering each question in order; do not combine it with the 60–90 s feature demo.
