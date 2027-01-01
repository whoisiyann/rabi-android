> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# RabiCheck service contract

The hosted Supabase project uses versioned migrations. Towns use PostgREST. Patients submit through anonymous Auth sessions, and portal users need a verified work role. The database controls authorization, queue transitions and clinic eligibility. See [installation and scope](../database/README.md) and the [field definitions](database/DATA_DICTIONARY.md).

## Operation map

The first column keeps the original logical routes for traceability. Only the town URL is a literal GET path. Use `POST /rest/v1/rpc/` followed by the function name for every database RPC. Send JSON arguments in the body with the publishable key and appropriate session. The two AI operations remain future work. See [the client guide](database/CLIENT_GUIDE.md) for the complete parameters, responses, codes and examples.

| Logical operation | Physical implementation | Caller and purpose | Expected outcome |
| --- | --- | --- | --- |
| `GET /rest/v1/towns?select=id,display_name&order=display_name.asc` | `public.towns` | Mobile town picker | Stable text IDs and names of published Pangasinan towns. Use only the two granted columns. |
| `GET /centers` | `list_centers` | Public directory with optional town, type and address search | Dated LISTED or VERIFIED records and cursor. Only verified records may be eligible. |
| `GET /centers/{centerId}` | `get_center` | Mobile detail and registration | Current verified details and server eligibility |
| `GET /guides` | `list_guides` | Mobile by topic and locale | Published items, source, review date, locale, revision and optional expiry |
| `POST /summary-drafts` | `summary-drafts (later Edge Function)` | Optional drafting after disclosure | Reviewed-input draft candidate, missing fields and provenance. No clinic write. |
| `POST /questions` | `questions (later Edge Function)` | Ask Rabi | Answer, approved sources and safe actions or explicit fallback |
| `POST /referrals` | `submit_referral` | Authorized patient or guardian | Atomic creation and one receipt, or replay of the same accepted request |
| `POST /referral-lookups` | `lookup_referral` | Same authorized actor supplies requestId in body | `FOUND` with current receipt or `NOT_FOUND`. Retry the identical request with its original UUID. |
| `GET /referrals/{referralId}` | `get_receipt` | Authorized owner only | Patient receipt with current version and public milestones |
| `POST /staff/referrals/{referralId}/events` | `staff_event` | Authorized assigned Staff only | One validated transition using expected version and action ID. `NO_SHOW` is a prior-day pre-arrival decline reason only. |
| `PATCH /staff/centers/{centerId}` | `staff_update_center` | Assigned Staff | Only phone and operating hours, reject unexpected fields |

Assigned Staff report vaccine availability separately through `staff_report_vaccine`. Admin manages guides, verified centers and access from the web. Public reads never expose drafts, unapproved translations or internal notes. No mobile route for account administration or queue mutation.

## Additional implemented operations

| Caller | RPCs | Purpose |
| --- | --- | --- |
| Public | `list_posts`, `get_checker`, `get_notice` | Released posts and rules, active notice |
| Portal | `my_portal` | Active role, assignment and own display data |
| Assigned Staff | `staff_queue`, `staff_case`, `staff_activity`, `staff_handoff`, `staff_report_vaccine` | Clinic case operations and direct 24-hour supply updates |
| Admin | `manage_staff` | Verified dashboard accounts only |
| Admin and Health Office | `staff_accounts`, `directory_admin`, `save_center`, `verify_center`, `set_center_access` | Staff list, directory management and intake |
| Admin and Health Office | `content_admin`, `save_content`, `publish_content`, `archive_content` | Drafts, reviewed publication and withdrawal |
| Admin and Health Office | `town_coverage`, `referral_counts`, `admin_activity` | Coverage, exact aggregates and non-case changes |

## Referral example

This example uses the selected clinic, current notice, reviewed form and the immutable request ID saved for this attempt. Populate the values from the confirmed form. Use a single `Idempotency-Key` header equal to `requestId`. Send this object as `p_payload` through the authenticated patient session. Omit absent optional keys. Validate every value against [the payload contract](database/CLIENT_GUIDE.md#referral-payload).

```js
const isMinor = patient.ageYears < 18
const payload = {
  payloadVersion: 1,
  centerNameAtSend: center.name,
  requestId: submission.requestId,
  centerId: center.id,
  incidentId: incident.id,
  summary: {
    summaryId: summary.id,
    revision: summary.revision,
    locale: summary.locale,
    confirmedAt: summary.confirmedAt,
    confirmedFacts: summary.confirmedFacts,
    reviewedText: summary.reviewedText,
    ...(summary.educationalResult ? { educationalResult: summary.educationalResult } : {})
  },
  patient: {
    fullName: patient.fullName,
    ageYears: patient.ageYears,
    mobile: patient.mobile,
    barangay: patient.barangay,
    townId: patient.townId
  },
  ...(isMinor ? { guardian: { fullName: guardian.fullName, relationship: guardian.relationship } } : {}),
  consent: {
    action: "SHARE_WITH_CENTER",
    noticeVersion: notice.noticeVersion,
    actorRole: isMinor ? "GUARDIAN" : "SELF",
    language: notice.language,
    acceptedAt: consent.acceptedAt
  }
}
```

Include a checker result only when the user reviewed it and consented to its inclusion. The server binds consent to the confirmed details and destination at acceptance. Exclude chat, pet logs, GPS traces, AI prompts and older versions.

On success the response contains `created` and a `receipt`. A retry can return the same referral with `created` false. The public status starts at SENT. See the [receipt fields](database/CLIENT_GUIDE.md#shared-behavior) and [submission handling](database/CLIENT_GUIDE.md#submit_referral).

A later snapshot can carry `position: 1` with unchanged ticket, a newer version and a newer updatedAt. Display the public states SENT, RECEIVED, ARRIVED, CLOSED or NOT_CONFIRMED. Treat unknown states as unavailable and offer refresh or clinic contact. No inferred success.

## Retries and consistency

1. Freeze the reviewed request. Protect a random request ID before dispatch. Disable repeated taps. Never store a plain-text background payload.
2. Server atomically authorizes, validates, checks clinic eligibility and active duplicates, records consent, creates one referral and allocates one ticket. Replaying the same authorized key and same payload returns the same referral. Different content under the same key fails with a conflict.
3. A timeout, process death after dispatch or ambiguous 5xx enters reconciliation. Look up the protected request ID first. `FOUND` returns the existing receipt. `NOT_FOUND` only describes committed rows at lookup time. A transport or login error is neither result.
4. Retry the identical request with the same key after `NOT_FOUND`. If the payload is gone or changed, first resolve the previous request, then obtain fresh review and consent. No automatic resubmission on reconnect.
5. Refresh on foreground and on user request. Ignore stale versions. If push is added, use it only to prompt an authorized fetch. Changes in position must have an observable version even when status is unchanged.

| Response | Android action |
| --- | --- |
| 200 with created true or false | Validate response and show the same identity. If the response is incomplete, reconcile. |
| 401 or 403 | Protect existing data, re-establish access or offer help. Never grant access through a ticket lookup alone. |
| 409 or 412 | Inspect the safe code. Reconcile duplicates, reload stale state or reselect an unavailable center. |
| 422 | Map approved field codes to local inline errors. Never echo server exception text. |
| 429 | Respect submission limits. Keep the walk-in and manual paths. |
| Offline or 5xx | For reads keep a dated, authorized snapshot if allowed. For writes with uncertain outcomes use reconciliation. |

A request UUID has no retry deadline. Caps are centralized in `private.referral_limits`. Only an Admin assigns Staff to a verified ABTC after dashboard account creation. See [test commands](database/SETUP.md#automated-tests) and verify the consuming clients separately.
