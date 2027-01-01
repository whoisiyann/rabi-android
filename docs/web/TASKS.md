# Web dashboard work list

Use the [portal checkout](PLAN.md#folder-structure), [screen table](SCREENS.md) and [web checks](TESTING.md). These tasks describe work to do. Existing coverage is in [W01 and W02](../PRD.md#web-dashboard). S-prefixed dependencies live in [shared tasks](../TASKS.md).

## Health Office and Admin · W01

| Task | Dependency and scope | Acceptance |
| --- | --- | --- |
| WA1 · Recheck access | Ready locally. Exercise `my_portal` and `manage_staff` with distinct roles. Resolve S03 before extending permissions. | Only Admin can assign or disable staff. A disabled account loses access on the next authorized operation. A late response cannot restore its view. |
| WA2 · Clinic verification | S02 for production rules. Check registry reference, address, phone and optional pin before publication. | A listing can become a reviewed draft. Published details appear on public refresh. Active staff or open referrals prevent withdrawal. |
| WA3 · Guide editor | Ready with fixtures. Wire an authenticated bilingual editor to versioned content. S01 gates publication. | A draft stays private. A reviewed revision appears in the intended language. Archiving removes it from new reads. A stale save cannot overwrite newer text. |
| WA4 · Intake controls | S02–S04 and WA2. Define who may change participation and acceptance within existing grants. | Publication alone leaves intake closed. Missing verification, contact or staffing prevents submission. Verify again at send. |

## Assigned staff · W02

| Task | Dependency and scope | Acceptance |
| --- | --- | --- |
| WC1 · Clinic profile | Ready for local fixtures. Extend existing phone review to validated operating hours. | Cancel sends nothing. Save updates only the assigned clinic. A conflicting edit requires refresh. Android reads the new values. |
| WQ1 · Queue and case | S04 for patient use. Build a minimal list and fetch case details only on selection. | Show only the assigned clinic. Distinguish empty, denied and offline. Another clinic’s case ID returns no details. |
| WQ2 · Arrival and service | WQ1 and local test referrals. Record identity and guardian checks, then submit permitted actions. | A mismatch leaves the case open. Two staff actions cannot both advance one version. The owner receipt reflects a confirmed change. |
| WQ3 · Recovery | WQ2. Handle stale versions, lost replies, day boundaries and revocation. | Reconcile the prior action before retry. Active prior-day tickets remain visible. Terminal cases leave the active queue. |

Run the [joint intake check](../TASKS.md) with the mobile team after WQ2. Record the portal revision and database migration used. Keep sample and authenticated results separate.
