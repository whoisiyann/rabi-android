> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck client guide

## Screens with no backend in this version

1. Staff access requests and application review
2. Account invitations, resend and revoke
3. Profile editing and profile photos
4. Duty roster and shifts
5. Android release editor
6. Push notifications and delivery preferences

The public download website uses static release metadata. Auth accounts are created individually in the dashboard. Only Admin assigns or disables existing Staff accounts. Chat history, the pet diary, unsubmitted drafts, patient coordinates, device history and preferences stay local. See [setup](SETUP.md) and the [data dictionary](DATA_DICTIONARY.md).

## Connecting

Use the [field guide](../../../../database/field_guide.csv) for SQL storage names. RPC names, parameter names and response keys follow the examples below. For example, a staff account stores clinic_id and is_active, while staff_accounts() returns center_id and active. Provider listings are operator reference records. Patient search reads only the approved directory.

Use the project URL and **publishable** key in `@supabase/supabase-js` v2. Copy the [generated types](../../../../database/types/database.types.ts) and [client type](../../../../database/types/client.types.ts) together. In TypeScript use `createClient<ClientDatabase>(projectUrl, publishableKey)`. The small overlay permits null identifiers on create and nullable clinic details that the raw generator types as strings. A generated table shape never grants access to its hidden columns. The examples below use JavaScript and assume a configured client called `db`. Use separate patient and portal sessions. Never log tokens, payloads or case responses. Only call anonymous sign-in once for a new patient session. Restore the same protected session through retries. A new account cannot recover another account’s receipt by reference. Portal operations also verify the current Auth account. Email confirmation is required. Anonymous, deleted and currently banned accounts lose access even with an unexpired JWT. No live session-table query is part of an RPC.

```js
import { createClient } from '@supabase/supabase-js'
const db = createClient(projectUrl, publishableKey)
const signInPatient = () => db.auth.signInAnonymously()
const signInWorker = (email, password) => db.auth.signInWithPassword({ email, password })
const requestReset = (email, redirectTo) => db.auth.resetPasswordForEmail(email, { redirectTo })
const finishReset = password => db.auth.updateUser({ password })
const signOut = () => db.auth.signOut()
```

Auth returns data and an error or null. For login require a valid session. For recovery use the approved redirect and recovery session. Clear private UI on logout, invalid session or loss of role. After worker sign-in call `my_portal`. Anonymous Auth also has the authenticated database role. Never trust a role in user metadata. Do not grant portal access from the URL or a client flag.

## Shared behavior

Each example is an independent call. Use `POST /rest/v1/rpc/<function>` with a JSON object keyed by the exact parameter names. A default means the argument may be omitted. All RPCs return JSON. Validate the response shape before rendering. Lists with `p_cursor` use a zero-based offset, 50 rows per page. Refresh from zero when the dataset changes. Oversight means Admin or Health Office. Assigned Staff always means active Staff for exactly one ABTC.

- Handle HTTP 401 by restoring access. Treat 403 as denied. A scoped 404 hides whether a record exists. Bad function arguments may return PostgREST `PGRST202` or a 400 type-conversion error. Never send arbitrary extra fields.
- Application errors use `error.code` such as `PT409` and an allowlisted `error.message` below. Use safe translated UI messages. Reload on 412. Correct validation on 422. For 429 keep walk-in available and wait for capacity. A missing network response, timeout or 5xx after dispatch requires reconciliation. Never show raw SQL errors.
- Use the downloaded `center`, Admin `clinic`, Staff queue `row`, current `receipt`, `guide` or `release` from content administration, or the saved `draft` as appropriate. Supply `reviewerName` and `reviewDay` from a real review. Use `crypto.randomUUID()` once for each new action ID. Use only verified input from the operator forms. Treat all RPC writes as real.
- Clinic responses have `id, name, type, address, townId, town, phone, hours, accreditation, verifiedAt, updatedAt, version, latitude, longitude, eligible, vaccine`. A null point means no verified map pin. Never upload the device position. Hours use all seven lowercase keys mon through sun. Each value is an ordered list of non-overlapping Manila time pairs, an empty list for closed or the string UNKNOWN. For example, `const hours = {mon:[["08:00","16:00"]],tue:[],wed:[],thu:[],fri:[],sat:[],sun:"UNKNOWN"}`.
- The vaccine object has `status, note, reportedAt, expiresAt, isStale`. Pair AVAILABLE with SUPPLY_CONFIRMED, LIMITED with CALL_FIRST, OUT_OF_STOCK with CHECK_ALTERNATIVES and UNKNOWN with NO_CURRENT_REPORT. The note is optional. Show last update and call-to-confirm advice. Missing or expired reports are UNKNOWN. An explicit fresh UNKNOWN has a timestamp and isStale false. Availability does not control intake.
- Releases contain `id, kind, topic, guideId, versionId, revision, locale, title, body, sources, reviewDate, validThrough, publishedAt`. Reviewer names are stored privately. Sources contain `title, url, section`. Use en or fil. Do not translate and publish automatically.
- A queue row contains `center_id, referralId, reference, ticket, clinicDate, position, state, version, updatedAt, submittedAt, fullName, ageYears, reportedCategory, animal, contact`. Show the category as reported educational information only. No AI badge or clinical finding is recorded. Receipts contain only `referralId, centerId, centerNameAtSend, reference, ticket, clinicDate, position, status, version, updatedAt, statusAt, milestones`. Each milestone has `status, at`. Terminal positions are null. Display the day with the ticket.

## Towns

Public, including signed-out users. No filter or account is required. Returns an array of text IDs and labels. Preserve leading zeros. Extra columns are denied with insufficient privilege. Validate offline cache freshness separately.

```js
const { data, error } = await db.from('towns').select('id,display_name').order('display_name')
```

## Referral payload

Use [the complete example](../API.md#referral-example) for `payload`. Freeze the exact reviewed object and request ID. Bind the lowercase canonical UUID to the Idempotency-Key header. After a lost response, look up the original UUID. If NOT_FOUND, retry the identical payload with the same key. Never start an automatic background submission. A changed destination, summary, patient, guardian or notice requires fresh review, consent and a new key after resolving the old request. Protect the minimum retry handle. Never save a plaintext registration job.

- Version 1 accepts at most 32 KiB measured as JSONB text. Omit absent optional keys. No explicit nulls or extra keys. Use offset timestamps, YYYY-MM-DD calendar dates and UUIDs. Patient name up to 150 characters, age 0–120, mobile 11 digits starting 09 after removing spaces, hyphens and parentheses, barangay up to 100 characters, published PSGC town. Below 18 require GUARDIAN and guardian fullName and relationship. Adults require SELF and no guardian key. Use the notice language and version presented with SHARE_WITH_CENTER. Confirmation precedes or equals consent. The future clock allowance is two minutes.
- Summary includes a UUID, positive revision, en or fil locale, confirmation time, reviewed text up to 4000 characters and confirmed facts. Corrections require a newer revision. Facts require animal (DOG, CAT, OTHER, UNKNOWN), contact (BITE, PUNCTURE_BITE, BLEEDING_SCRATCH, DEEP_SCRATCH, SCRATCH, MINOR_SCRATCH, NIBBLE, LICK, SALIVA, UNKNOWN), 1–20 affectedAreas (HEAD_NECK, HAND_FOOT, ARM_LEG, TORSO_OTHER, RIGHT_FOREARM, LEFT_HAND, EYES, NOSE, MOUTH, OTHER_MUCOSA, UNKNOWN), washing (UNKNOWN, NOT_YET, IN_PROGRESS, UNDER_15, AT_LEAST_15) and timePrecision. Use UNKNOWN without time fields, DATE with incidentDate, or APPROXIMATE or EXACT with incidentAt.
- Optional facts are skin (INTACT, BROKEN, MUCOSAL, UNKNOWN), animalContext (OWN_PET, OTHER_PET, STRAY, UNKNOWN), reporterRelationship (SELF, GUARDIAN, UNKNOWN) and incidentTownId. Only include `summary.educationalResult` with `category` and `ruleVersionId` when reviewed, consented and uniquely matched by the released rule revision in the summary language. Submit facts without a category for unknown or multiple sites and for contradictory answers. A MUCOSAL result requires EYES, NOSE, MOUTH or OTHER_MUCOSA. Generic answers cannot supply missing distinctions. Use only current clinically approved rules and translations.
- On initial acceptance the patient sees SENT. Staff send RECEIVE, ARRIVE, CALL, START_SERVICE and CLOSE in sequence. ARRIVE requires `{identityChecked:true}` plus `guardianChecked:true` for a child. DECLINE is only for NEW or RECEIVED with `{reason:"DUPLICATE"}`, IDENTITY_UNVERIFIED or prior-day NO_SHOW. Other actions use empty evidence. Patients see RECEIVED, ARRIVED (including CALLED and SERVING), CLOSED or NOT_CONFIRMED. Refresh on foreground, after a conflict or on request. Discard older versions.

## Operation reference

### list_centers

**Public** · Returns `{items, nextCursor}` sorted by name then ID. Filter by PSGC, ABTC or RHU, case-insensitive name or town substring, and eligibility. A full page may lead to an empty final page.

Parameters are `p_town_id text default null, p_type text default null, p_search text default null, p_eligible_only boolean default false, p_cursor integer default 0`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('list_centers', {
  p_type: "ABTC",
  p_eligible_only: true
})
```

### get_center

**Public** · Returns a public clinic or null if unavailable. Refresh this row before confirming the chosen destination.

Parameters are `p_center_id uuid`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('get_center', {
  p_center_id: center.id
})
```

### list_guides

**Public** · Returns a release array. Each guide has ordered `body.items`. Filter by topic and language.

Parameters are `p_locale text, p_topic text default null, p_cursor integer default 0`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('list_guides', {
  p_locale: "fil",
  p_topic: "WOUND_CARE"
})
```

### list_posts

**Public** · Returns a release array. Show `body.text` and resolve `guideId` to a current guide in the same language.

Parameters are `p_locale text, p_cursor integer default 0`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('list_posts', {
  p_locale: "en"
})
```

### get_checker

**Public** · Returns a release array with `body.rules`. Require a single applicable approved set. If missing or ambiguous, withhold the category.

Parameters are `p_locale text`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('get_checker', {
  p_locale: "en"
})
```

### get_notice

**Public** · Returns `{noticeVersion, language, purpose, body, payloadVersion, validThrough}` or null. Disable send if missing.

Parameters are `p_locale text, p_payload_version integer default 1`. Shared transport and argument errors apply.

```js
const { data, error } = await db.rpc('get_notice', {
  p_locale: "fil",
  p_payload_version: 1
})
```

### submit_referral

**Anonymous owner** · Returns `{created, receipt}`. False means a replay. Both use HTTP 200. Supply the header and frozen body shown below.

Parameters are `p_payload jsonb`. Handle `403 PATIENT_REQUIRED`, `409 ACTIVE_INCIDENT`, `409 CENTER_UNAVAILABLE`, `409 CLOCK_CONFLICT`, `409 NOTICE_CHANGED`, `409 REFERENCE_CONFLICT`, `409 REQUEST_CONFLICT`, `409 SUMMARY_CONFLICT`, `422 CONSENT_REQUIRED`, `422 INVALID_CONSENT_TIME`, `422 INVALID_EDUCATIONAL_RESULT`, `422 INVALID_FACTS`, `422 INVALID_GUARDIAN`, `422 INVALID_INCIDENT_TIME`, `422 INVALID_MOBILE`, `422 INVALID_PATIENT`, `422 INVALID_PAYLOAD`, `422 INVALID_REQUEST_ID`, `422 INVALID_SUMMARY`, `429 SUBMISSION_LIMIT`.

```js
const { data, error } = await db.rpc('submit_referral', {
  p_payload: payload
}).setHeader('Idempotency-Key', payload.requestId)
```

### lookup_referral

**Anonymous owner** · Returns `{result: "FOUND", receipt}` or `{result: "NOT_FOUND"}`. An unknown UUID and a different owner produce the same absence response.

Parameters are `p_request_id uuid`. Handle `403 PATIENT_REQUIRED`.

```js
const { data, error } = await db.rpc('lookup_referral', {
  p_request_id: payload.requestId
})
```

### get_receipt

**Anonymous owner** · Returns the current receipt only for its owner. Apply a newer version even when status is unchanged.

Parameters are `p_referral_id uuid`. Handle `403 PATIENT_REQUIRED`, `404 NOT_FOUND`.

```js
const { data, error } = await db.rpc('get_receipt', {
  p_referral_id: receipt.referralId
})
```

### my_portal

**Active portal user** · Returns `user_id, display_name, role, center_id, office, active, updated_at, version, clinic`. Clinic is null for oversight. Staff see their own clinic record minus verifier ID and registry reference.

No parameters. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('my_portal')
```

### staff_queue

**Assigned Staff** · Returns `{items, total, new, onSite, awaiting, closed, categoryIII}`. Counts use all matching rows. Search by exact reference or name substring. Omit day to include carryover. Pass `p_active_only: false` for history.

Parameters are `p_active_only boolean default true, p_date date default null, p_state text default null, p_search text default null, p_category text default null, p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('staff_queue', {
  p_active_only: true,
  p_cursor: 0
})
```

### staff_case

**Assigned Staff** · Returns the queue row plus masked mobile, residence, guardian, confirmed facts, reviewed text, locale, timestamps, revision, rule version, notice, actor role and events. Access is audited.

Parameters are `p_referral_id uuid`. Handle `403 FORBIDDEN`, `404 NOT_FOUND`.

```js
const { data, error } = await db.rpc('staff_case', {
  p_referral_id: row.referralId
})
```

### staff_activity

**Assigned Staff** · Returns the latest event per referral as an array of `referral_id, action, server_time, ticket, reference, version`.

Parameters are `p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('staff_activity', {
  p_cursor: 0
})
```

### staff_handoff

**Assigned Staff** · CONTACT returns `{mobile}` for explicit contact. PRINT returns the case without mobile, barangay, townId or events. MISMATCH is only for RECEIVED and returns `{state}` unchanged. All three log access.

Parameters are `p_referral_id uuid, p_expected_version integer, p_purpose text`. Handle `403 FORBIDDEN`, `404 NOT_FOUND`, `412 STALE_VERSION`, `422 INVALID_PURPOSE`.

```js
const { data, error } = await db.rpc('staff_handoff', {
  p_referral_id: row.referralId,
  p_expected_version: row.version,
  p_purpose: "CONTACT"
})
```

### staff_event

**Assigned Staff** · Returns `{state, version, replayed}` for that action. Generate `actionId` once and retain the original expected version on retry. Reload after an ambiguous result.

Parameters are `p_referral_id uuid, p_action_id uuid, p_expected_version integer, p_action text, p_evidence jsonb default '{}'`. Handle `403 FORBIDDEN`, `404 NOT_FOUND`, `409 ACTION_CONFLICT`, `409 INVALID_TRANSITION`, `409 NO_SHOW_TOO_EARLY`, `412 STALE_VERSION`, `422 INVALID_ACTION`, `422 INVALID_EVIDENCE`, `422 INVALID_REASON`, `422 VERIFY_IDENTITY`.

```js
const { data, error } = await db.rpc('staff_event', {
  p_referral_id: row.referralId,
  p_action_id: actionId,
  p_expected_version: row.version,
  p_action: "RECEIVE"
})
```

### staff_update_center

**Assigned Staff** · Returns `{version}`. Supply at least one of phone and hours after checking the complete contact details. Null leaves that field unchanged.

Parameters are `p_center_id uuid, p_expected_version integer, p_phone text default null, p_hours jsonb default null`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 EMPTY_EDIT`, `422 INVALID_CONTACT`, `422 INVALID_HOURS`.

```js
const { data, error } = await db.rpc('staff_update_center', {
  p_center_id: center.id,
  p_expected_version: center.version,
  p_phone: form.phone
})
```

### staff_report_vaccine

**Assigned Staff** · Returns `{version, reportedAt, expiresAt}`. One confirmed report updates the public projection and clinic version atomically.

Parameters are `p_center_id uuid, p_expected_version integer, p_status text, p_note text default null`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 INVALID_REPORT`.

```js
const { data, error } = await db.rpc('staff_report_vaccine', {
  p_center_id: center.id,
  p_expected_version: center.version,
  p_status: report.status,
  p_note: report.note
})
```

### manage_staff

**Admin only** · Returns `{userId, version, centerVersion}`. Use the confirmed work email on creation. For an existing worker the same parameter also accepts the Staff user UUID. Set `p_active` false to disable before reassignment. For a banned worker use the existing Staff UUID in `p_email`, the current center and version. Reinstatement still requires a valid Auth account. Never grants oversight.

Parameters are `p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 INVALID_ACCOUNT`, `422 INVALID_ASSIGNMENT`.

```js
const { data, error } = await db.rpc('manage_staff', {
  p_email: staff.confirmedEmail,
  p_name: staff.displayName,
  p_center_id: center.id,
  p_active: true,
  p_expected_version: 0
})
```

### staff_accounts

**Oversight** · Returns Staff rows with `user_id, display_name, center_id, active, version, verified_at, role`. No Auth email list.

Parameters are `p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('staff_accounts', {
  p_cursor: 0
})
```

### directory_admin

**Oversight** · Returns an array with keys `id, name, type, town_id, address, latitude, longitude, point_verified_at, phone, hours, accreditation, registry_ref, verified_by, verified_at, contact_checked_at, active, published, participating, accepting_referrals, updated_at, version, vaccine, eligible, staff_count`. Unpublished rows can have a null vaccine projection.

Parameters are `p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('directory_admin', {
  p_cursor: 0
})
```

### save_center

**Oversight** · Returns `{id, version}`. A new clinic uses null ID and version 0. An edit replaces the details, clears verification and pauses publication and intake. Keep the type and any assigned registry identity.

Parameters are `p_center_id uuid, p_expected_version integer, p_name text, p_type text, p_town_id text, p_address text, p_phone text, p_hours jsonb, p_accreditation text, p_registry_ref text, p_latitude numeric default null, p_longitude numeric default null`. Handle `403 FORBIDDEN`, `409 DUPLICATE_CENTER`, `409 IDENTITY_LOCKED`, `412 STALE_VERSION`, `422 INVALID_CENTER`, `422 INVALID_HOURS`, `422 INVALID_TOWN`.

```js
const { data, error } = await db.rpc('save_center', {
  p_center_id: null,
  p_expected_version: 0,
  p_name: form.name,
  p_type: "ABTC",
  p_town_id: form.townId,
  p_address: form.address,
  p_phone: form.phone,
  p_hours: form.openingHours,
  p_accreditation: form.accreditation,
  p_registry_ref: form.registryNumber
})
```

### verify_center

**Oversight** · Returns `{version}` after registry review. Records the verifier, timestamp, supplied point and complete contact check. No automatic expiry.

Parameters are `p_center_id uuid, p_expected_version integer`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 INVALID_VERIFICATION`.

```js
const { data, error } = await db.rpc('verify_center', {
  p_center_id: clinic.id,
  p_expected_version: clinic.version
})
```

### set_center_access

**Oversight** · Returns `{version}`. Publish a verified clinic, activate, assign Staff and then turn on intake for a participating ABTC. Pass all four desired flags. Routine deactivation and unlisting require resolving open cases and active assignments.

Parameters are `p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean, p_participating boolean, p_accepting boolean`. Handle `403 FORBIDDEN`, `409 CENTER_IN_USE`, `409 STAFF_REQUIRED`, `412 STALE_VERSION`, `422 INVALID_ACCESS`.

```js
const { data, error } = await db.rpc('set_center_access', {
  p_center_id: clinic.id,
  p_expected_version: clinic.version,
  p_active: true,
  p_published: true,
  p_participating: true,
  p_accepting: false
})
```

### town_coverage

**Oversight** · Returns `{id, display_name, rhu, abtc}` per published town, including zero counts.

No parameters. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('town_coverage')
```

### referral_counts

**Oversight** · Returns `{center_id, clinic_date, status, count}` rows for the Manila issue date. CALLED is grouped with SERVING. Missing groups mean zero. These are exact counts. Assess small-cell suppression before real use.

Parameters are `p_day date, p_center_id uuid default null`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('referral_counts', {
  p_day: selectedManilaDate
})
```

### admin_activity

**Oversight** · Returns non-case actions as `actor_role, action, center_id, occurred_at, outcome`. No narrative, case lookup or raw audit access.

Parameters are `p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('admin_activity', {
  p_cursor: 0
})
```

### content_admin

**Oversight** · Returns version records with `item_id` for content_id and `locale` for language_code, plus `kind, topic, guide_id, item_version`. Includes drafts and archived versions.

Parameters are `p_cursor integer default 0`. Handle `403 FORBIDDEN`.

```js
const { data, error } = await db.rpc('content_admin', {
  p_cursor: 0
})
```

### save_content

**Oversight** · Returns `{itemId, versionId, itemVersion, version}`. Null item ID with expected version 0 creates a new identity. Existing items use `item_version`. Every save creates a draft. Keep the topic, kind and guide link.

Parameters are `p_item_id uuid, p_expected_version integer, p_kind text, p_topic text, p_locale text, p_title text, p_body jsonb, p_sources jsonb, p_guide_id uuid default null`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 INVALID_CONTENT`, `422 INVALID_GUIDE`.

```js
const { data, error } = await db.rpc('save_content', {
  p_item_id: guide.item_id,
  p_expected_version: guide.item_version,
  p_kind: "GUIDE",
  p_topic: guide.topic,
  p_locale: guide.locale,
  p_title: guide.title,
  p_body: guide.body,
  p_sources: guide.sources
})
```

### publish_content

**Oversight** · Returns `{version, itemVersion}`. Use the two locks from the draft. Publishing retires the previous release in that locale. Review date cannot be in the future. Expiry, when supplied, must be later than publication. A release requires nonblank source title, HTTPS URL and section. A guide needs instructions and a kind for each item. Any timer must use positive whole minutes. Posts require text. Checker releases require dog and cat coverage, distinct supported matches, reason messages and an UNKNOWN fallback. Incomplete drafts may fail publication even after a successful save.

Parameters are `p_version_id uuid, p_expected_version integer, p_item_version integer, p_reviewer_name text, p_review_date date, p_valid_through timestamptz default null`. Handle `403 FORBIDDEN`, `412 STALE_VERSION`, `422 INVALID_RELEASE`.

```js
const { data, error } = await db.rpc('publish_content', {
  p_version_id: draft.versionId,
  p_expected_version: draft.version,
  p_item_version: draft.itemVersion,
  p_reviewer_name: reviewerName,
  p_review_date: reviewDay
})
```

### archive_content

**Oversight** · Returns `{version, itemVersion}`. Withdrawing a guide also hides its dependent posts for that language. Publish a newly reviewed revision to replace it.

Parameters are `p_version_id uuid, p_expected_version integer, p_item_version integer`. Handle `403 FORBIDDEN`, `409 ALREADY_ARCHIVED`, `412 STALE_VERSION`.

```js
const { data, error } = await db.rpc('archive_content', {
  p_version_id: release.id,
  p_expected_version: release.version,
  p_item_version: release.item_version
})
```

## Later Edge Functions

The optional summary-drafts function would take the selected language and minimized consented facts, with current reviewed guide wording if needed. Return an editable draft, missing fields and provenance. The questions function would use a general question, locale and approved guides and citations. Return sourced general information, safe navigation or a fallback. These functions are outside this database release. Neither needs direct access to patient records, queue state, prior chat or portal writes. Use only clinically approved releases.
