# Web dashboard verification

Run browser checks from the [separate site checkout](PLAN.md#folder-structure). Run [database checks](../TESTING.md#choose-the-smallest-relevant-check) from Rabi. These procedures describe expected outcomes.

## Existing local integration test

The companion test needs Node, Playwright with Chromium, a migrated disposable `supabase_db_Rabi` Docker stack on port 54321, empty local Auth and `RABI_LOCAL_PUBLISHABLE_KEY` set to the local publishable key. It creates temporary identities. Confirm isolation first. Never aim it at a shared database.

Run `node test/clinic-portal.local.cjs`. Inspect the result for listing conversion, verification, publication, staff assignment, public supply update, revocation and sign-out. A successful public API read does not prove Android rendered it. Compare with [clinic SQL tests](../../supabase/tests/database/clinic_portal.test.sql).

## Manual and future regression cases

| Scenario | Expected result |
| --- | --- |
| Login and reload | A confirmed, assigned user enters the right workspace. An unassigned user is denied. Reload and sign-out leave no reusable private view. |
| Role separation | Admin can change assignment. Health Office cannot. One clinic cannot read or update another clinic through direct RPCs. Repeat after revocation. |
| Publish and withdraw | Draft is absent from public reads. Published values refresh. An active assignment or open referral blocks withdrawal. |
| Guides | Change one locale, attempt a stale second save, withdraw the approved revision and refresh the reader. No draft or withdrawn revision leaks. |
| Hours and phone | Cancel, save and edit from two sessions. A stale write must reload. Check the public response and Android view independently. |
| Arrival and queue | Use a synthetic guardian case. Mismatch prevents arrival. Confirm once, replay, attempt a stale action, change day and close. Compare the owner receipt after each change. |
| Failure and privacy | Disconnect during save, revoke access mid-read and use browser Back after sign-out. No duplicate mutation, private cache or prior case on screen. |

Tab through every control. Check focus after dialogs, visible errors at high zoom, narrow tables and non-color status labels. Record the route, role, site revision, migration, browser, actual result and untested paths. Exclude credentials and patient fields.
