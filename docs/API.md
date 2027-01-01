# API contracts

The [migrations](../supabase/migrations/) define PostgREST contracts. A function in SQL does not prove a deployed client. Earlier REST route sketches are historical.

## Android calls today

Base path `/rest/v1`. RPC rows below use POST to `rpc/<name>` with JSON arguments. The app uses the publishable key for public reads. See [sources](../app/src/main/java/com/rabicheck/app/data/remote/).

| Call | Inputs | Result |
| --- | --- | --- |
| GET `towns` | `select=id,display_name&order=display_name.asc` | Array of town IDs and names |
| `list_centers` | Android sends `p_cursor` starting at 0. Server also supports `p_town_id`, `p_type`, `p_search`, `p_eligible_only`. | `{items,nextCursor}`, up to 50 per page. Null ends paging. Reject stalled or inconsistent cursors. |
| `list_posts` | `p_locale`, `p_cursor` | Published post array, up to 50 rows |
| `list_guides` | `p_locale`, `p_cursor`, `p_topic` | Published guide array by language and topic, up to 50 rows |

For a directory read, start with `{"p_cursor":0}`. Use the returned `nextCursor` for the next request. An empty terminal page has the shape `{"items":[],"nextCursor":null}`. The [center DTO](../app/src/main/java/com/rabicheck/app/data/remote/SupabaseCenterSource.kt) accepts optional coordinates, contact, hours, listing evidence and vaccine reports. Validate each before exposing an action.

Treat invalid responses separately from empty results. Count raw rows when advancing offsets. Show missing hours, phone and location honestly. OSRM and tile requests are [separate services](SECURITY.md#location-and-external-apps).

## SQL available for future clients

Public helpers include `get_center`, `get_checker` and `get_notice`. Keep the same anonymous Auth patient session for submission, lookup and receipts. A public API key alone is insufficient.

1. Confirm the reviewed summary, patient, chosen eligible ABTC and latest notice. On any change, reopen review and obtain new consent. Freeze the exact attempt and protect a new UUID before dispatch.
2. Call `submit_referral(p_payload)` with `Idempotency-Key` equal to `requestId`. Version 1 accepts at most 32 KiB. Required groups follow the [submission migration](../supabase/migrations/20261227101500_clarify_clinic_and_referral_schema.sql).

| Group | Fields |
| --- | --- |
| Envelope | `payloadVersion`, `requestId`, `incidentId`, `centerId`, `centerNameAtSend` |
| summary | `summaryId`, `revision`, `locale`, `confirmedAt`, `confirmedFacts`, `reviewedText`. Only include a reviewed, consented educational result if approved. |
| patient | `fullName`, `ageYears` (0–120), `mobile` (11 digits starting with 09 after formatting is removed), `barangay`, `townId`. For minors add a top-level `guardian` with `fullName` and `relationship`. |
| consent | `action=SHARE_WITH_CENTER`, `noticeVersion`, `actorRole` (SELF or GUARDIAN), `language`, `acceptedAt` after confirmation |

3. Success returns `{created,receipt}`. Identical replay returns the same referral with `created=false`. Changed content under that key conflicts. After timeout, process loss or ambiguous server failure, call `lookup_referral(p_request_id)`. FOUND restores the receipt. On NOT_FOUND retry only the identical request and key. Never silently create another ticket.
4. Refresh with `get_receipt(p_referral_id)` as the owner. Show the confirmed clinic, ticket, clinic date, position, status and update time. Position can change independently. NEW displays as SENT. CALLED and SERVING display as ARRIVED. See [state rules](DATABASE.md#queue-invariants). Never infer success from a local tap.

## Web contracts

The [companion portal](web/PLAN.md) sends an authenticated bearer token with the publishable key. Resolve the active role on the server. Use the current record version for edits.

| Caller | Portal calls in source | Boundary |
| --- | --- | --- |
| Signed-in work account | `my_portal` | No active verified role means no workspace. |
| Admin and Health Office | `directory_admin`, `staff_accounts`, `list_centers`, `save_center`, `verify_center`, `set_center_access` | Create a draft, verify, then publish or withdraw. The portal sends `p_hours=null` on creation and `p_accepting=false` on publication. |
| Admin only | `manage_staff` | Assign a confirmed account to a clinic, disable or restore access. |
| Assigned staff | `get_center`, `staff_update_center`, `staff_report_vaccine` | Current UI sends phone and supply updates. Hours editing is still pending. |

### SQL awaiting portal controls

- Content editors need `save_content`, `publish_content` and `archive_content`. Verify role, source review and language before exposing publication.
- Assigned staff need `staff_queue` and `staff_case` before acting on a referral. Submit `staff_event` with `p_referral_id`, `p_action_id`, `p_expected_version`, `p_action` and `p_evidence`. Actions are RECEIVE, ARRIVE, CALL, START_SERVICE, CLOSE and DECLINE. Reuse the action ID only for an identical retry. Check the [state rules](DATABASE.md#queue-invariants).

## Error handling for clients

| Response | Expected behavior |
| --- | --- |
| 401 or 403 | Stop private work, clear inaccessible data and recheck the session or assignment. |
| 409 or 412 | Reconcile a conflict or reload a stale version. Require another review before a changed write. |
| 422 | Show the affected field and preserve other permitted inputs. |
| 429 | Stop repeat submissions. Explain the limit without blocking immediate help. |
| Timeout after dispatch | Treat the result as unknown. Use receipt lookup for referrals or refresh confirmed state for portal changes. |

Never expose raw database errors. [Ask Rabi](ASK_RABI.md) defines a proposed Edge Function. No incident summary generator is implemented here.
