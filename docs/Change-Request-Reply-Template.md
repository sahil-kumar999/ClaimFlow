# Change-request reply template

> Fill the bracketed fields and paste the mentor's exact change request at the top before sending.
> Target response time: within **2 working days** of receipt.

---

**To:** [Mentor name]
**From:** Sahil Kumar — ClaimFlow team lead
**Date:** [DD Mon 2026]
**Subject:** Re: Change request — [short title / reference]

Dear [Mentor name],

Thank you for the change request dated [date]. We have reviewed it with the team and confirm receipt. Below is our acknowledgement, impact assessment and delivery plan.

## 1. Change request (as received)
> [Paste the exact change request text here, verbatim.]

## 2. Understanding & scope
- **Requested change:** [one-sentence restatement]
- **Affected modules:** [e.g. backend document validation / dashboard / numbering / CSV import / deployment]
- **Out of scope / assumptions:** [anything that needs confirmation before implementation]

## 3. Impact assessment
| Area | Impact | Action |
|---|---|---|
| Data / schema | [None / migration needed: describe] | [..] |
| API / contracts | [None / endpoint or field change: describe] | [..] |
| Frontend | [None / screen change: describe] | [..] |
| Tests | [Tests to add/update] | [..] |
| Timeline | [Fits before 5 Jan 2027 / risk] | [..] |

## 4. Delivery plan
1. **[Owner, date]** — [Implementation step]
2. **[Owner, date]** — [Unit + live API smoke test]
3. **[Owner, date]** — [Update design doc / project report]
4. **[Owner, date]** — [Push to `feature/sahil-security` and update PR]

**Target completion:** [date, before 5 Jan 2027 final deadline]

## 5. Confirmation requested
- [ ] [Specific clarification, e.g. whether cashless claims must also provide a garage bill (A13)]
- [ ] [Final submission branch / mentor approval of design document]

## 6. Status after implementation (fill before sending final reply)
- Commit / PR: [hash or PR link]
- Verification: `mvn test` — [N tests, 0 failures]; `npm run build` — [pass]; live smoke — [pass]
- Demo / deployed URL: [local or Render URL]

Regards,
Sahil Kumar
ClaimFlow team

---

## Quick acknowledgement (if a short immediate reply is needed)

> Dear [Mentor name], acknowledged your change request dated [date]. We have assigned [owner] and will implement and test it by [date], well before the 5 Jan 2027 deadline. We will share the commit/PR and verification evidence once done. Kindly confirm [clarification, if any]. Regards, Sahil Kumar.
