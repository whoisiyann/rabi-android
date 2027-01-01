> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck database design

> Historical phase record. For current table and field names, use the [dictionary](DATA_DICTIONARY.md). For the eight-migration release, use [the current guide](../../database/README.md). Earlier fixture instructions are retired.

**Phase 2 · Approved local design** · PostgreSQL 17 on Supabase · [Screen and field map](FIGMA_FIELDS.md)

A patient can read guides and find a clinic without an account. Only **Send and join queue** creates a clinic record. The receiving clinic gets one reviewed snapshot. The submitting device gets a receipt. The Health Office and System Admin get referral totals. The public download site handles no private data.

[Decisions](#approved-design-decisions) · [Tables](#data-model) · [Access matrix](#who-can-do-what) · [Submission](#acceptance-and-reconciliation) · [Queue](#queue-behavior) · [Client operations](#service-map) · [Traceability](#traceability) · [Conflicts](#conflicts-and-scope-decisions)

**Changes from Phase 1.** Visible SAMPLE data, owner-scoped UUID retries without deadlines, one audit log, three publication states, optional expiry, no live Auth session lookup, persistent verification, exact aggregate counts, documentation-only retention, prior-day manual no-shows and configurable caps. Only the existing town path is already in Android. This is the local contract, not evidence of deployment.

## Basis and boundaries

The owner's request and clarifications take precedence, followed by the confirmed proposal, sections 4–7 (local PDF), then the repository contracts and then [Rabiiii](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii) for screen fields. The owner confirmed this PDF in place of the missing `proposal.pdf`. The contracts are [Data](../Data.md), [API](../API.md), [PRD](../PRD.md), [Security](../Security.md), [Clinical Safety](../ClinicalSafety.md), [Supabase](../SUPABASE.md) and [Roadmap](../Roadmap.md). [Workflow](../AGENT.md) and [acceptance scenarios](../Testing.md) guide the handoff.

- **Existing path.** The [schema migration](../../../../supabase/migrations/20261226145459_create_public_towns.sql) and [publication migration](../../../../supabase/migrations/20261226160102_publish_pangasinan_towns.sql) define the text PSGC keys and 48 published rows. [SupabaseTownSource](../../../../app/src/main/java/com/rabicheck/app/data/remote/SupabaseTownSource.kt) requests just `id` and `display_name` in ascending display order. [TownDto](../../../../app/src/main/java/com/rabicheck/app/data/remote/TownDto.kt) decodes strings. [RemoteTownRepository](../../../../app/src/main/java/com/rabicheck/app/data/repository/RemoteTownRepository.kt) rejects duplicates and blanks. Preserve all three behaviors, both mobile roles, leading zeros, and the current empty-result semantics.
- **Device only.** Language, themes, tour, selected town, mobile search history, patient and device coordinates, drafts, unsubmitted incidents, history, pet logs, chat and notification preferences. Keep registration fields in memory. Protect the session, pending handle and receipt separately from history. Clearing history or a diary does not cancel a submission. The user can always walk in. No permanent patient profile.
- **Approved additions outside the proposal.** Per-clinic vaccine availability and Health Office posts. Staff 08.05–08.08 supplies the status choices. M.01, L and H06 confirm the feed. No quantities, appointments, prescriptions, dose schedules, vaccination records or patient inventory links.
- **Clinical boundary.** Verify official sources before seeding. Only local SAMPLE content may use the reviewer and visible title label `PENDING CLINICAL REVIEW`. Real publication requires a named reviewer. The clinical safety policy applies to all patients.
- **Deployment boundary.** The [configuration](../../../../supabase/config.jsonc) enables anonymous sign-in locally. It says nothing about hosted Auth settings. Phase 3 needs a separate request, dry run and approval.

## Data model

Application tables are private except existing `public.towns`. IDs are UUIDs except text town IDs. Use `is_sample` only on centers, referrals and content. Sample names and titles begin with `SAMPLE`. Demo records follow ordinary access rules, including owner and assignment checks. No separation of sample and real relationships. Clean samples before real use and review any dependent real records before deletion.

Times ending in `_at` and `_through` are UTC instants with timezone-aware inputs. Derive clinic dates using `Asia/Manila`. Use local dates for day-only incident information. Use the server clock for authoritative changes. Creation sets `submitted_at`, `status_at`, `updated_at` and consent `recorded_at` to the same acceptance instant. Required fields are non-null unless parenthesized. Text is bounded and trimmed, identifiers and codes are case-stable. Versions and revisions are positive integers. Versioned records begin at version 1 and increment on successful change. The queue counter uses its own atomic increment. Reject stale writes. Foreign keys restrict deletion except within a controlled purge of a whole referral. Never reassign a center ID to a different facility.

**Column conventions.** Store instants as `timestamptz`, dates as `date`, flags as booleans, age and counters as integers, versions as positive integers and digests as binary values. Use validated JSON objects or arrays for hours, structured content bodies, sources, and confirmed facts. A notice body is immutable text. Other labels and codes are constrained text. Parentheses in column lists mark nullable fields. Unless stated otherwise, `center_id` references `centers.id`, `referral_id` references `referrals.id`, and actor, verifier and publisher IDs refer to trusted identities. A version referenced by a submission must remain available until that submission is purged.

### Directory and access

| Relation | Columns | Constraints and relationships |
| --- | --- | --- |
| `public.towns` · existing | `id` text primary key, `display_name`, `province`, `is_published` | Retain RLS for published Pangasinan only. No extra client permissions. Every `town_id` below references this text key. Recheck publication and province when selecting or accepting a town. |
| `centers` | `id`, `is_sample`, `name`, `type`, `address`, `town_id`, (`latitude`, `longitude`, `point_verified_at`, `phone`, `hours`, `accreditation`, `registry_ref`, `verified_by`, `verified_at`, `contact_checked_at`), `active`, `published`, `participating`, `accepting_referrals`, `updated_at`, `version` | Type ABTC or RHU. Directory switches default false. Verification tuple and registry evidence required for publication. Unique verified registry reference. Flag similar name, type and town for manual duplicate review. An RHU can never participate or accept. Acceptance implies participation, active listing and publication. |
| `portal_accounts` | `user_id` primary key referencing `auth.users.id`, `display_name`, `role`, (`center_id`), (`office`), `active`, (`verified_by`), `verified_at`, `updated_at`, `version` | One role per account. `STAFF` requires exactly one accredited ABTC FK. `HEALTH_OFFICE` and `ADMIN` have no clinic assignment. Only verified, non-anonymous identities. Bootstrap oversight through a trusted operator. Staff provisioning cannot grant oversight or edit the caller. |
| `vaccine_reports` | `id`, `center_id`, `status`, (`note`), `reported_by`, `reported_at`, `expires_at`, `center_version` | At most one append-only report per center version. Staff identity from the current assignment. Expiry after report time. Latest report wins, even when unknown. No fallback to an older available report. |
| `audit_log` | `id`, `actor_id`, `actor_role`, `action`, (`center_id`), `occurred_at`, `outcome` | Append-only administrative and Staff access log. No case ID, contact, query or narrative. Oversight gets only allowlisted non-case actions. |

**Map points.** Allow only a verified public facility point, entered and checked by an oversight user. Require the latitude and longitude pair together, decimal degrees within −90 to 90 and −180 to 180 respectively, registry and address verification, and an explicit verification time for public display. Clear verification on a point or address change. Without a verified point, keep the list and address handoff available. Never collect a patient point, route or distance. Mobile calculates any distance locally.

**Directory operation.** Draft → verify against the registry → publish → optionally enable intake. Registry, contact and verification fields may be empty in a draft. Freeze the verified identity or require re-verification on material edits. A center must be active, published, currently verified and in a published Pangasinan town to appear publicly. On unlisting, hide the live directory record but keep the selected clinic name on its consented receipt. Verify accreditation for ABTCs and the appropriate registry evidence for RHUs. Phone is public clinic contact text, preserving area codes. Hours are a validated weekly structure of local day and non-overlapping opening and closing times, or an explicit closed or unknown day. Split overnight hours by day. Hide open-now when reliability is uncertain.

For the referral picker and again at acceptance require **all** of these conditions on the same center record.

1. Visible ABTC with verified, current accreditation.
2. Participating and accepting referrals.
3. Confirmed phone and hours, plus at least one active authorized Staff account for this ABTC.

Whether the clinic is open at this moment and the reported vaccine status do not determine eligibility. A Staff save requires checking the complete resulting contact details before refreshing `contact_checked_at`. Missing or unconfirmed phone or hours suspends effective intake until rechecked. Pausing intake immediately stops new acceptance. A revoked worker loses access even with an old login. Last-worker removal pauses intake. A supervisor must manually arrange coverage for open cases. Block routine removal while open referrals or active assignments remain. Allow emergency public suppression without deleting history or moving patients. Keep a secure path for authorized staff to finish existing intake. Staff can change only their own clinic phone, hours and vaccine report through separate typed operations. They cannot edit eligibility or verification. Refresh public details on a successful change.

**Vaccine display.** Use exactly `AVAILABLE` (Available), `LIMITED` (Limited), `OUT_OF_STOCK` (Out of stock) and `UNKNOWN` (Unknown). Missing means awaiting update. At or after expiry return effective `UNKNOWN`, mark it outdated, suppress an obsolete note, retain the report time and prompt the caller to confirm. Return `status`, `reportedAt`, `expiresAt`, `isStale` and the allowed `note`. A fresh explicit unknown is distinguishable from expiry. Treat the preview note as a short allowlisted public message choice, with local translations, no arbitrary clinical text. Keep staff identity private. Report and directory freshness have separate timestamps. Assigned Staff publish directly on explicit confirmation. Admin sees a read-only projection. Use 24-hour expiry by default. For an RHU without authorized ABTC Staff, show unknown. No invented supplier or cross-clinic editor.

### Reviewed material and sharing notice

| Relation | Columns | Constraints and relationships |
| --- | --- | --- |
| `content_items` | `id`, `is_sample`, `kind`, `topic`, (`guide_id`), `version`, `updated_at` | Stable identity. `GUIDE`, `RULE_SET` or `POST`. Each post links to a guide of the same topic. No recursive targets. A rule set is one coherent checker release. |
| `content_versions` | `id`, `item_id`, `revision`, `locale`, `title`, `body`, `sources`, `state`, (`edited_by`), `updated_at`, `version`, (`reviewer_name`, `review_date`, `valid_through`, `published_at`, `withdrawn_at`) | Unique item, revision and en/fil locale. At most one published revision per item and locale. Release text is immutable. |
| `consent_notices` | `id`, `notice_version` text, `locale`, `body`, `purpose`, `payload_version`, `approved_by`, `approved_at`, `effective_at`, `valid_through`, (`retired_at`) | Unique notice version, locale and payload version. One current approved sharing notice per language and payload version. Preserve every referenced text unchanged. Reject expired, retired, mismatched or unknown notices. Trusted privacy approval only. |

**Revision workflow.** A draft can change with an expected version. Its body is schema-checked by kind. A guide contains ordered items with a kind, section, title and instruction or paired myth and fact, plus optional reminder and timer minutes. A post has a short body and a guide action. A checker release contains ordered questions, answer codes, clarifications, validated decision entries, reason codes, educational outcomes and explicit guidance revision links. No executable expressions. Keep uncertainty, out-of-scope and mucosal paths separate. A missing, ambiguous or expired dependency disables the affected output. No rule is inferred from prototype copy.

Keep sources with their page or section. Content moves from DRAFT to PUBLISHED to ARCHIVED. Each locale publishes independently with a source, reviewer name and review date. Expiry is optional. Review a new revision after changes. Never translate automatically into a live release. Retire an older release in the same transaction. Hide expired content and posts without a published guide in the same language. Demo-only pending review requires a tagged sample and prominent label.

### Submissions and queue

| Relation | Columns | Constraints and relationships |
| --- | --- | --- |
| `clinic_queues` | `id`, `center_id`, `clinic_date` date, `last_number` integer | Unique center and Manila date. Nonnegative counter starts at zero. Unique pair of queue ID and center for the composite FK below. |
| `referrals` | `id`, `is_sample`, `owner_id`, `request_id`, `incident_id`, `center_id`, `center_name_at_send`, `queue_id`, `ticket_number`, `ticket`, `reference`, `state`, `version`, `submitted_at`, `status_at`, `updated_at`, (`terminal_at`) | Owner is the authenticated submitting identity. Unique owner and request. Only one nonterminal referral per owner and incident across all centers. Queue and center must match. Unique reference, unique queue and positive number, unique queue and ticket. Identity, destination, issue time, reference and ticket never change. Terminal time exists exactly for closed or declined records. |
| `submission_snapshots` | `referral_id` primary key and FK, `summary_id`, `revision`, `locale`, `confirmed_at`, `confirmed_facts`, `reviewed_text`, (`incident_town_id`, `reported_category`, `rule_version_id`), `patient_name`, `age_years`, `mobile`, `barangay`, `patient_town_id`, (`guardian_name`, `guardian_relationship`), `payload_version`, `payload_digest`, `notice_version`, `consent_language`, `consent_action`, `actor_role`, `accepted_at`, `recorded_at` | Exactly one immutable snapshot per accepted referral. Consent evidence and confirmed summary share this row to prevent drift. Composite FK to the approved notice version and language. Destination and owner are fixed by the parent. Optional educational category and rule version must appear together. Rule version references an immutable reviewed checker revision. No mutable patient master record. |
| `queue_events` | `id`, `referral_id`, `center_id`, `action_id`, `actor_id`, `action`, (`previous_state`), `new_state`, `server_time`, `revision`, (`expected_version`, `reason_code`, `identity_checked`, `guardian_checked`), `action_digest` | Append-only. Referral and center must match. Unique actor and action ID. Unique referral and transition revision. Initial acceptance has no previous state. Staff events require the actor, exact prior state and checked version. Only decline has a private reason. Revision gaps from position changes are valid. |
| `submission_limits` | `singleton` key, `hourly_cap`, `active_cap` | One private row, positive integers. Only the database operator can tune it. |

A center can have many queues, assigned workers and vaccine reports. A queue has many referrals. A referral has one snapshot and a series of events. The accepted snapshot implements both `ConfirmedSummary` and `ConsentEvidence`. `QueueReceipt` is a projection, so no second editable queue state exists. Hold the owner FK to Auth through retention and avoid cascading deletion from Auth. Preserve audit actor identifiers under the retention policy. Enforce one snapshot at commit, with a deferred integrity check for any accepted referral lacking its dependent row. Prohibit edits to the snapshot and to prior events, including by the ordinary Staff and Admin write paths. Use a partial unique index for the active-incident rule and supporting indexes on owner and submission time, active center and ticket order, center and submission time, event history, latest report per center, and published item and locale. Keep phone and name out of global search indexes.

## Access and privacy

### Who can do what

Each cell describes the full permitted operation through the API. A dash denies access. The public website needs only the public guidance in the first row. A signed-in user without a qualifying identity or assignment retains public reads only.

| Resource | Signed out | Patient or guardian | ABTC Staff | Health Office | System Admin |
| --- | --- | --- | --- | --- | --- |
| Published towns, locator, vaccine projection, guides, posts, checker and current notice | Read | Read | Read | Read | Read |
| Submit, reconcile and fetch receipt | — | Own only | — | — | — |
| Submitted identity, facts, narrative and consent evidence | — | Local reviewed copy only | Necessary fields at assigned clinic | — | — |
| Queue, incident review, private activity and transitions | — | Own public milestones only | Assigned clinic only | — | — |
| Phone and hours | — | — | Edit own clinic | Manage registry | Manage registry |
| Vaccine report | — | — | Report for own clinic | Read | Read |
| Verification, publication, participation and intake flags | — | — | — | Manage | Manage |
| Content drafts, reviews, archive and release | — | — | — | Manage with review details | Manage with review details |
| Portal roles and assignments | — | — | Read own | Read Staff | Manage Staff only |
| Counts, coverage and non-case audit | — | — | Own operational counts only | Read allowed totals and records | Read allowed totals and records |
| Raw event tables, notice approval, oversight grants, purge and sample flags | — | — | — | — | — |

**Patient access recommendation.** Start a Supabase anonymous session on the private flow only. It gives a stable Auth user ID without a registration form. A publishable key identifies an application, never a patient. Anonymous sign-in uses the same `authenticated` database role as permanent users and loses recoverability after sign-out or device loss. Obtain the owner from `auth.uid()` and reject a missing subject. Check the verified `is_anonymous` claim, current Auth identity, session and absence of a portal assignment for patient operations. Require a current non-anonymous account and a matching active database assignment for portal operations. Missing or inconsistent identity claims fail closed. A worker can still read the same published directory as any visitor, never the private record of another clinic. Never use `user_metadata`, route choice, role parameters, email alone or possession of a reference as authority. Review every existing policy before enabling the setting locally. [Supabase anonymous sign-ins](https://supabase.com/docs/guides/auth/auth-anonymous)

Protect refresh credentials and handles on device. Validate the signed identity and check the current portal assignment and active flag in the database. There is no live session lookup. Sign-out may leave a previously issued access token valid until expiry. A lost session has no reference-only recovery. Offer verified clinic help.

**Web access.** Provision known Auth accounts separately. Use a trusted operator for the first oversight account. A verified Admin may assign a different, verified, non-anonymous, non-oversight user to one ABTC after checking employment. Reject self-assignment, role upgrades, anonymous accounts and attempts to change another oversight account. Verify work identity separately before an assignment. Deactivate and reverify before reassignment. Check active membership on each operation and recheck Staff assignment under the clinic lock for writes. One compromised Staff account must have no way to nominate another clinic. A former worker cannot replay an action to regain access.

**Reported category.** Staff screens 02–04 show educational categories and an AI-assisted label. Allow only an optional, explicitly reviewed `summary.educationalResult` with category I, II or III and a rule version ID. Re-evaluate against the exact published, unexpired rule revision and the confirmed facts. Reject mismatches and require review again if that revision has expired. Without an approved rule set, omit both fields and keep manual submission available. Label it patient-reported education. It cannot change eligibility, priority, treatment or queue order. Omit the AI badge and processing history. The patient confirms the final text regardless of drafting method.

### Database enforcement

- RLS on every application table, including all private tables. Preserve the existing explicit `anon` and `authenticated` column reads and Pangasinan publication policy on towns. Grant clients no direct access to new tables, sequences or the private schema that holds data. Apply explicit `GRANT` allowlists and deny-by-default privileges on new objects. No private GraphQL fields, Realtime publications, broad joins, storage exports or service credentials in any client.
- Expose small `security invoker` RPC wrappers in `public` with typed parameters and fixed response fields. Put privileged implementations in a separate non-exposed `internal` schema. Use `security definer` only where needed with `search_path = ''`, fully qualified names, restricted non-login owners and explicit role policies. No client-supplied identifiers for SQL objects. Give only necessary schema usage and execute rights for each callable implementation. Recheck authorization inside it even if a wrapper is bypassed. Helper functions are inaccessible to clients. Any view must use `security_invoker`.
- Revoke implicit function execution from `PUBLIC` and unneeded roles. Explicitly grant only listed public reads to `anon` and `authenticated`, and the named private wrappers and required entry implementations to `authenticated`. A grant only allows reaching the caller checks. Isolate the reporting function owner from snapshots and events. Give it only the few referral columns required to group counts. Never expose raw records through errors, totals or audit joins. [Supabase API privileges](https://supabase.com/docs/guides/api/securing-your-api) · [RLS](https://supabase.com/docs/guides/database/postgres/row-level-security) · [Function security](https://supabase.com/docs/guides/database/functions)
- `queue_events` records transitions. `audit_log` records non-clinical actions and scoped access only. Keep search terms, credentials, patient data, query bodies and raw database errors out of logs. Mask mobile by default. No shared caching for private responses.
- `referral_counts` returns exact grouped totals by Manila submission date, center and status. Fold CALLED into SERVING. No patient drill-down. Before real use assess small-cell suppression and repeated-query inference with the privacy lead.

## Acceptance and reconciliation

### Server validation

| Input | Required behavior |
| --- | --- |
| Envelope | Strict allowlist at every level. Payload version 1 and maximum 32 KiB of JSONB text. Validate UUIDs, offset timestamps, integer types, languages and allowed codes. Reject unknown keys, invalid shapes and server-owned fields. Reject duplicate keys in the client parser because JSONB has already normalized them. Send `Idempotency-Key` equal to `requestId`. |
| Patient and guardian | Trim names and require meaningful Unicode letters, allowing spaces and punctuation. Whole age in years, including zero. Reject missing, unknown, fractional, negative or malformed values. Accepted range 0–120. Under 18 requires `GUARDIAN`, guardian name and relationship. Age 18+ defaults to `SELF` with no guardian fields. Adult proxy policy needs approval. Require authority confirmation under the approved notice and verify again at arrival. |
| Mobile and residence | Remove agreed visual separators only. Require exactly 11 ASCII digits beginning with `09`. Store as text. Require a nonblank barangay and published Pangasinan town ID. Never use the all-province option. No GPS requirement. Out-of-area users retain walk-in help. |
| Confirmed summary | Require `incidentId`, `summaryId`, a positive revision, `locale`, `confirmedAt`, typed `confirmedFacts` and nonblank `reviewedText`. Limits of 150 characters per name, 100 per relationship or barangay, and 4,000 for reviewed text. Reject an older or changed copy of a known revision. Corrections require a new confirmation. |
| Facts | Validate animal, contact, affected areas, time precision and actual washing. Permit explicit uncertainty. Optional reporter relationship, animal context, skin or saliva clarification, incident town and incident time only as reviewed. Separate exact instant, approximate time or date, and unknown. No assumed current timestamp, wash duration from timer, unsupported category, AI prompt or extraneous health history. |
| Destination and notice | Require the chosen center, its reviewed recipient identity and an active notice matching language, purpose and payload version. Require affirmative `SHARE_WITH_CENTER`, actor role and `acceptedAt` at or after confirmation. Reject future times outside a small clock tolerance. Record server receipt time separately. No unchecked or implicit acceptance. |

The device freezes the exact reviewed version before sending. Any change to the center, patient, guardian, facts, language, notice, revision or payload requires new review and consent. Bind the consent to the complete request using a server-computed digest of canonical versioned JSON, including the destination ID and reviewed name, summary, patient, guardian and notice. Preserve array order and scalar values. Ignore only object key order and insignificant JSON formatting. Never expose the digest. A checkbox cannot prove guardianship. The server cannot see a newer unsent draft or prove which screen the patient read. It checks submitted consistency and previously accepted revisions. The client must enforce current local review and clinic staff must verify identity.

### One transaction per send

1. Authenticate the owner, check the header against the request ID, bound the envelope and calculate the digest. Serialize submissions for the same owner with a transaction-scoped lock. Read again after acquiring it. Look up the owner and request key **before** checking today's eligibility, limits or expiry. An identical replay returns the same referral and its latest authorized receipt. Altered content returns `REQUEST_CONFLICT`. No counter, event or consent is duplicated.
2. For a new key, validate the envelope and caps from `submission_limits` under the owner lock. Default five per rolling hour and three active. Rate-limit anonymous sign-in separately.
3. Lock the destination center row. Verify that its ID and official name match the reviewed recipient, then freeze the name on the referral. Under the same lock recheck the current authorized staff coverage, town, accreditation, publication, participation and intake. Lock the applicable notice against withdrawal. Check the incident across all clinics for this owner. The partial uniqueness rule is a final guard even if different keys race. Phone numbers are never a duplicate key. Independent guardians or installations cannot be matched reliably without more identity collection.
4. Determine the Manila date from the server clock **after** waiting for locks. Get or create that center's daily counter under its unique key. Increment it atomically and use the returned number. Never scan referrals for the next number. Allocate the immutable reference with uniqueness enforcement and collision retry. Create the `NEW` referral at version 1, its immutable submission and consent, and the initial event together. Any failure rolls everything back, including the counter. If a new acceptance would sort ahead of existing active tickets due to a server clock rollback, stop issuance and alert operations.
5. Calculate and return the receipt from a consistent snapshot. The client treats only an acknowledged commit or successful reconciliation as acceptance. A lost connection after commit has exactly the same recovery path as a lost response before commit.

Use a fixed order when locks overlap. Obtain the owner lock for sends, then center locks in UUID order, then affected assignments, notice or queue records, then referrals in ticket order. All changes to eligibility, assignments, ticketing or queue state follow the same center lock protocol and revalidate after waiting. Read mutable eligibility conditions again after acquiring locks. Protect referenced town and rule revisions against concurrent withdrawal until commit. Use fresh statements after locks at Read Committed. Retry a database conflict with the same identity and action key only. [PostgreSQL 17 locking](https://www.postgresql.org/docs/17/explicit-locking.html) · [Transaction isolation](https://www.postgresql.org/docs/17/transaction-iso.html)

### Lost response

Protect a random UUID request handle before dispatch. After a timeout, look up that key using the original identity. Never persist a plaintext retry body.

| Lookup result | Meaning and client behavior |
| --- | --- |
| `FOUND` | Same owner's committed referral. Return the current receipt even if intake is now off. |
| `NOT_FOUND` | No committed row for this owner at the time of the read. The original request could still be in flight. The user may resend the identical request with the same UUID. |



An error or lost login does not establish absence. Edits require fresh review and consent. Never automatically resend. Idempotency applies while the accepted record is retained.

## Queue behavior

| From | Action and guard | To | Patient sees |
| --- | --- | --- | --- |
| No referral | Server accepts one consented submission | `NEW` | `SENT` |
| `NEW` | Staff `RECEIVE` | `RECEIVED` | `RECEIVED` |
| `RECEIVED` | `ARRIVE` after matching reference, patient name, age and guardian where applicable | `ARRIVED` | `ARRIVED` |
| `ARRIVED` | `CALL` using the ticket | `CALLED` | `ARRIVED` |
| `CALLED` | `START_SERVICE` | `SERVING` | `ARRIVED` |
| `SERVING` | `CLOSE` after explicit handoff confirmation | `CLOSED` | `CLOSED` |
| `NEW` or `RECEIVED` | Explicit `DECLINE` with `IDENTITY_UNVERIFIED`, `DUPLICATE` or Staff-only `NO_SHOW` for a clinic date before today in Asia/Manila | `NOT_CONFIRMED` | `NOT_CONFIRMED` |

Permit only these edges in the database, with transition guards as well as RPC validation. Terminal records cannot reopen. A mismatch alone leaves `RECEIVED` unchanged. Record the unsuccessful verification as a restricted `audit_log` outcome without storing the mismatched values. Duplicate review must leave the original ticket active. A pre-acceptance validation error never creates a declined referral. Neither closure nor any other action states a treatment outcome.

**Every Staff mutation** verifies a current non-anonymous session, active clinic assignment, exact target and expected version under lock. Queue actions carry a client `actionId`. After authorization, check prior actor and action ID before the stale-version check. Repeating the identical referral, expected version, action and evidence returns the recorded outcome without a second action. Altered reuse conflicts. Reject stale versions, missing arrival attestations, invalid edges and attempts to set state, ticket or position directly. Write the audit event and state change together. A conflict requires reload. A plain read never advances the queue.

### Ticket, position and version

- Use one counter per center and Manila day. Allocate 1, 2 and so on. The stable display ticket is `A-01`, `A-02`, through `A-100` and beyond without truncation. Its unique identity is the queue UUID plus number. Show the issue date with the ticket when more than one day is active. A separate globally unique random reference identifies the case to desk staff. No identifier grants access.
- Active means `NEW`, `RECEIVED`, `ARRIVED`, `CALLED` or `SERVING`. Position equals one plus the number of earlier active tickets at the same center, ordered by clinic date then ticket number, including unresolved prior days. Show null for terminal records. For a known active position, people ahead is one less. This describes order only. There is no estimated time or automated clinical priority.
- Under the center lock, append each new ticket at the tail. On close or decline, remove it from active ranking and increment the version and `updated_at` of **every later active referral at that center**, including later dates. No other position changes. Derive position on read from the same snapshot as the version. A receipt contains fixed identifiers and public milestones only. Current directory, supply and relative time labels are fetched or derived separately, so their changes cannot silently change a receipt.
- Use one monotonically increasing `referrals.version` for both Staff concurrency and patient ordering. Increment on every accepted transition, including internal call and service, and every rank change. Update `status_at` only on a public status change. Update `updated_at` on every version increment. Keep the last successful fetch time local. No public event for internal call, service, verification details or decline reason. Only a newer version for the same referral can replace a cached receipt. The public timeline keeps the first occurrence of each public milestone, so a call or service event cannot replace the arrival time.
- The position update costs one write per affected follower. This is a deliberate tradeoff for a small clinic queue and a directly testable invariant. Benchmark realistic peak volume before deployment. Use one set-based update. Prohibit manual reordering, hard deletion of active rows and automatic day-end closure.

**Two-client acceptance example** · Synthetic identifiers only. A-01 is already received. A-02 is newly sent. Each row below follows a committed action.

| Action | A-01 internal state | A-02 public status | A-02 position | A-02 version |
| --- | --- | --- | ---: | ---: |
| Accept A-02 | RECEIVED | SENT | 2 | 1 |
| Acknowledge A-02 | RECEIVED | RECEIVED | 2 | 2 |
| Guardian mismatch on A-01 | RECEIVED | RECEIVED | 2 | 2 |
| Verify, call and serve A-01 in three actions | SERVING | RECEIVED | 2 | 2 |
| Close A-01 | CLOSED | RECEIVED | 1 | 3 |

A-02 keeps its ticket, reference, referral ID and received time. A late version 2 response cannot put it back at position 2. Staff attempting to act on A-02 with expected version 2 must reload. A pre-arrival decline of A-01 would produce the same rank change.

## Service map

The route names in [API.md](../API.md) describe client operations. The physical transport is Supabase PostgREST. Use the existing table read for towns and body-based RPC calls for database operations, especially private IDs and searches. Do not append a second version prefix to the existing towns endpoint. The AI routes remain later Edge Functions. See [client examples](CLIENT_GUIDE.md) for the exact database parameter names.

| Contract operation | Database interface | Caller and result |
| --- | --- | --- |
| `GET /rest/v1/towns?select=id,display_name&order=display_name.asc` | Existing `public.towns` | Public. Published Pangasinan text IDs and names. |
| `GET /centers` | `list_centers(townId?, type?, search?, eligibleOnly?, cursor?)` | Public. Bounded verified list, name and ID order with an offset cursor, public point when verified, contact, eligibility and freshness. |
| `GET /centers/{centerId}` | `get_center(centerId)` | Public. Same public record, dated vaccine projection and eligibility. Never expose verifier, registry evidence or reporting worker. |
| `GET /guides` | `list_guides(locale, topic?, cursor?)` | Public. Approved current content, source, language, revision, review and expiry. |
| `POST /summary-drafts` | Later `summary-drafts` Edge Function | Separate opt-in, minimized facts and language. Needs reviewed wording and provenance only. Return editable candidate, omissions and provenance. No referral write or retained prompt. |
| `POST /questions` | Later `questions` Edge Function | General question and locale. Needs approved DOH and WHO sources and care destinations. Return citations, safe navigation or fallback. Never read cases, chat history or queue state. |
| `POST /referrals` | `submit_referral(payload)` | Anonymous Auth owner. Match request header, validate, allocate and return receipt with created or replay indicator. |
| `POST /referral-lookups` | `lookup_referral(requestId)` | Same owner. Reconciliation outcome and receipt when found. |
| `GET /referrals/{referralId}` | `get_receipt(referralId)` | Same owner. Return `referralId, centerId, centerNameAtSend, reference, ticket, position, status, statusAt, updatedAt, version` and public milestones only. |
| `POST /staff/referrals/{referralId}/events` | `staff_event(referralId, actionId, expectedVersion, action, evidence)` | Assigned Staff. Validated transition and new version or safe conflict. |
| `PATCH /staff/centers/{centerId}` | `staff_update_center(centerId, expectedVersion, phone?, hours?)` | Assigned Staff. Reject unexpected fields and empty edits. Return updated clinic version. Vaccine has its own typed operation. |

**Additional operations by caller**

| Caller | Implemented operations and bounded responses |
| --- | --- |
| Public | `list_posts(locale, cursor?)`, `get_checker(locale)`, `get_notice(locale, payloadVersion)` return only currently released fields. No approved content means unavailable. |
| Portal account | `my_portal()` returns own display name, verified role, assignment, office and applicable clinic version. Auth handles sign-in, reset and logout. |
| Assigned Staff | `staff_queue(filters, cursor?)` for day, active queue, reference or name search, reviewed reported category and counts. `staff_case(referralId)` for necessary confirmed details. `staff_activity(cursor?)` for latest changes. `staff_handoff(referralId, expectedVersion, purpose)` for explicit contact or print. `staff_report_vaccine(centerId, expectedVersion, status, note?)` appends a report, timestamps and audit and increments center version. |
| Health Office or Admin | `directory_admin`, `save_center`, `verify_center`, `set_center_access` for verified directory workflow. `staff_accounts` for oversight and `manage_staff` for Admin only. `content_admin`, `save_content`, `publish_content`, `archive_content` for controlled revisions. Each existing object write needs its ID and expected version. |
| Health Office or Admin | `town_coverage`, `referral_counts` and `admin_activity` for restricted reports. Build CSV locally from the authorized projection and escape spreadsheet formulas. No privileged export endpoint. |

Map outcomes to the existing API semantics. Success distinguishes created from replay. Authentication and access failures use generic 401 or 403 responses. Conceal inaccessible objects. Distinguish `REQUEST_CONFLICT`, `ACTIVE_INCIDENT`, `CENTER_UNAVAILABLE`, `NOTICE_CHANGED`, `INVALID_TRANSITION` and `STALE_VERSION` as safe conflict or precondition codes. Use approved field codes for 422 and bounded retry timing for 429. Never expose raw database exceptions. A timeout or 5xx after dispatch requires reconciliation. Local PostgREST and supabase-js verified the idempotency header. End-to-end application integration remains separate. [PostgREST request context](https://docs.postgrest.org/en/stable/references/transactions.html#request-headers-cookies-and-jwt-claims)

## Approved design decisions

These decisions apply to the local build only.

| Choice | Recommended design and reason |
| --- | --- |
| Vaccine publication | Assigned ABTC Staff confirm and publish directly using a controlled note. A 24-hour expiry limits stale claims. Oversight can review the audit and suspend access. A second approval would slow supply corrections and contradict the read-only directory. |
| Additional web workflows | Use individually provisioned and verified Auth users with audited assignment, deactivation and restoration. Create users in the Auth dashboard before assigning access. Defer open applications, invitation tracking, duty schedules and release editing. Each would introduce a new collection or distribution workflow beyond the core objectives. |
| Map accuracy | Store only admin-verified clinic pins as public directory fields. This supports the map and local distance sorting without collecting a patient's location. |
| Educational results | Permit an optional reviewed category with exact rule provenance and server validation. No AI-assisted badge, inference from text, clinical diagnosis, triage priority or queue effect. |

### Open operational decisions

| Decision and owner | Recommended default | What must be confirmed |
| --- | --- | --- |
| Access and recovery · product and privacy | Anonymous Auth, current session only, no recovery by reference. Local protection and clinic-assisted verification after loss. | Confirm shared-device safeguards, failed recovery messaging, anonymous account cleanup and portal inactivity policy. |
| Identity and consent · privacy and clinic | Age 0–120, guardian under 18 including infants, adult self, PH mobile and Pangasinan residence. Purpose-specific notice and review of every shared field. | Upper age, lawful guardian authority, adult proxies, international phones, out-of-area cases and final EN/FIL notices. Do not block urgent care. |
| Keys and limits · backend | UUID per request. Same owner, key and digest replay the existing receipt. Limits live in one database row. | Review test and production thresholds separately. |
| Ticket and reference · clinic | `A-01` with at least two digits, scoped to clinic and date. Reference `RB-YYYY-XXXXXXXX` with Manila year and eight random unambiguous characters, collision checked. | Confirm display width and acceptance of the longer random suffix. A reference is a desk aid only. |
| Daily reset and ordering · clinic | New counter at first acceptance each Manila day. Carry unresolved prior tickets ahead, showing date and ticket together across days. Rank all nonterminal submissions by issue order. | Confirm date labeling, desk process and capacity. Date changes never mutate old tickets. |
| No-show · clinic | Assigned Staff may explicitly decline a prior-day NEW or RECEIVED ticket with NO_SHOW. | Never automatic. Patient sees NOT_CONFIRMED only. |
| Verification · Health Office | Verify against the registry and store who checked and when. | No automatic verification expiry. Recheck material changes. |
| Reporting · privacy | Exact day, clinic and state totals. | Review small-cell suppression before real use. |
| Retention · privacy lead and clinic | Proposed periods below for this intake service. | Confirm local medical-record duties, lawful basis, exceptions, support channel and actual backup capabilities before collecting real records. |

### Retention proposal

These proposed periods are documentation only. No scheduled jobs. Verify with the responsible privacy lead under the [Data Privacy Act](https://privacy.gov.ph/data-privacy-act/) before real use.

| Data | Proposed end of use | Action |
| --- | --- | --- |
| Unsent registration, private preview, AI draft or chat | Cancel, exit or session end | Clear device memory. No server history, plaintext retry job or diagnostics copy. Review any future AI processor separately. |
| Open referrals | Review at shift end and escalate after 24 hours | No time-only closure. Require clinic resolution. Review aged exceptions daily with a named supervisor and log escalation without patient content in notifications. |
| Referral, snapshot, contact, receipt, consent, payload digest and case events | 30 days after terminal state | A proposed restricted procedure would delete the complete case together unless a documented obligation requires preservation. Hide from routine Staff case search at cutoff. Remove protected local receipt on expiry. |
| Staff access log | 30 days | Retain no case link or patient fields. |
| Administrative audit and historical vaccine reports | 180 days after event or report | Remove expired history through a restricted operator procedure. Preserve only required current verification or reviewer approval details. Expose the most recent valid public status only. |
| Anonymous Auth users and local handles | 30 days of inactivity once unreferenced and no live case or unresolved request remains | Revoke abandoned sessions and clean up via trusted Auth administration. Never delete an Auth account to cascade through active cases. |
| Backups | Target rotation within 30 additional days | Restrict and encrypt, verify provider support, reapply purges before restored data becomes accessible and test with synthetic records. |

Publish the approved request and correction procedure before launch. A clinic verifies identity independently before considering access, correction or deletion. Health Office support may route a request without browsing narratives. Never silently rewrite a consented snapshot. A lawful exception must have a purpose, approver and review date. Reconcile the lifecycle of staff accounts, referenced notices and approval records with any legal hold. No public purge operation.

## Traceability

The detailed [field map](FIGMA_FIELDS.md) is part of this traceability table. Each linked section enumerates the actual screen IDs and binding for each read, write, failure variant or device-only action. Codes below refer to Mobile unless prefixed Staff, Admin or Site. Objective numbers follow proposal section 4. The order of the feature list in section 6 is different.

| Proposal objective or scope | Screens and states | Database responsibility and acceptance evidence |
| --- | --- | --- |
| General · guide, locate, submit and support intake | [Home and directory](FIGMA_FIELDS.md#mobile-directory-and-home), [handoff](FIGMA_FIELDS.md#mobile-submission-and-tracking), [Staff](FIGMA_FIELDS.md#abtc-staff-portal), [Admin](FIGMA_FIELDS.md#health-office-and-admin-portal) | Public help remains available before registration. A single reviewed submission produces one staff intake and one owner receipt. |
| 1 · 3-Tap checker and wound care · R02–03 | [A09, C02, C06](FIGMA_FIELDS.md#mobile-directory-and-home), [D01–07, E01–07, F01–04, G01–04, M.02–03, Q.01–04](FIGMA_FIELDS.md#mobile-care-and-summary) | `get_checker` and `list_guides`. No released rules means no generated category. Timer never implies actual washing. |
| 2 · AI incident summary · R05 | [H01–08, P.01–07, Q.01–05, I01–03, O.01–02](FIGMA_FIELDS.md#mobile-care-and-summary) | Manual review and correction stay local. Later draft function can fail without losing the manual path. Only the confirmed sent revision enters `submission_snapshots`. |
| 3 · ABTC and RHU locator · R04 | [B01–04, finding nearby, B1.01–07, B2.01–06, B3.01–05, Y](FIGMA_FIELDS.md#mobile-directory-and-home), [J.01, J.01b–c](FIGMA_FIELDS.md#mobile-submission-and-tracking) | Town query and center RPCs. Verified list and map agree. A listed RHU never passes submission validation. |
| 4 · guide, clinic and Staff management | [L and M](FIGMA_FIELDS.md#mobile-care-and-summary), [Admin H01–H10 including H03B, H04B, H05B, H07B, H12–14](FIGMA_FIELDS.md#health-office-and-admin-portal), [Staff 01, 09–12](FIGMA_FIELDS.md#abtc-staff-portal) | Trusted publishing, verification and access operations. Drafts stay private. Revoked accounts immediately lose clinic access. Additional web controls have explicit dispositions below. |
| 5 · clinic contact and hours | [Staff 08.01–04, 11.06](FIGMA_FIELDS.md#abtc-staff-portal), [Admin H03–05](FIGMA_FIELDS.md#health-office-and-admin-portal), [B1, B2, Y](FIGMA_FIELDS.md#mobile-directory-and-home) | `staff_update_center` changes only assigned phone and hours. Public refresh reflects the change. Reject name, accreditation and cross-clinic edits. |
| 6 · consent, automatic ticket and tracking · R06–07 | [J.00–05, J.01b–c, X.01–04, K.01–06, K.02b](FIGMA_FIELDS.md#mobile-submission-and-tracking), [Q correction, O.06](FIGMA_FIELDS.md#mobile-care-and-summary), [C01, C updates and Y](FIGMA_FIELDS.md#mobile-directory-and-home) | Atomic submit, lookup and receipt. Lost response and concurrent retry produce one ticket. A change of place advances version without changing ticket. |
| 7 · queue and incident management | [Staff 02–07, 10–12](FIGMA_FIELDS.md#abtc-staff-portal), [Admin H02, H11, H13–14](FIGMA_FIELDS.md#health-office-and-admin-portal) | Clinic-scoped search, arrival verification, permitted events, contact and print access. Audit activity. Oversight sees only counts, even in CSV. |
| 8 · Ask Rabi · R08 | [C04–05](FIGMA_FIELDS.md#mobile-directory-and-home), [R.01–04, S.01–06, T.01–05, U keyboard and conversation](FIGMA_FIELDS.md#mobile-care-and-summary) | Later `questions` function uses approved sources. No automatic incident, patient lookup, chat table or queue tool. |
| Proposal §6 · guide manager and pet tips | [C02](FIGMA_FIELDS.md#mobile-directory-and-home), [M, N.01–06, L](FIGMA_FIELDS.md#mobile-care-and-summary), [Admin H06–08 and H07B](FIGMA_FIELDS.md#health-office-and-admin-portal) | Reviewed tips and sources. Diary entries, dates and deletion are local. |
| Approved addition · vaccine availability | [Staff 02, 08.05–08, 11.06, 12.01](FIGMA_FIELDS.md#abtc-staff-portal), [Admin H03–05](FIGMA_FIELDS.md#health-office-and-admin-portal), [B1, B2 and Y](FIGMA_FIELDS.md#mobile-directory-and-home) | `staff_report_vaccine`, current public projection and expiration. Test all four choices, missing and stale reports. |
| Approved addition · Health Office posts | [C01–02](FIGMA_FIELDS.md#mobile-directory-and-home), [M.01–03 and L](FIGMA_FIELDS.md#mobile-care-and-summary), [Admin H06–08](FIGMA_FIELDS.md#health-office-and-admin-portal) | Approved bilingual posts point to a matching released guide. Unpublished and expired dependencies do not leak. |
| Supporting device flows · R01, R09–10 | [A01–10, C08, V.01–06, W.01–08, Z.01](FIGMA_FIELDS.md#mobile-directory-and-home), [C03, I05–06, N and O.01–06](FIGMA_FIELDS.md#mobile-care-and-summary) | No persisted server preferences, local history, diary or QA state. Removing device summaries preserves tracking and accepted records. |
| Supporting public website | [Desktop, mobile and prototype Home, Features, Download, First aid, Centers, FAQ, About, Privacy, Terms and navigation](FIGMA_FIELDS.md#public-android-website), [Admin H12 release preview](FIGMA_FIELDS.md#health-office-and-admin-portal) | Use reviewed public guidance and static links. No user submissions, release editor, sample APK or website-specific table. |

## Conflicts and scope decisions

| Evidence that differs | Resolution for this design |
| --- | --- |
| The requested filename is absent. The repository has a differently named proposal. | Use the owner-confirmed four-page PDF. Its objective 4 groups management functions that section 6 splits into features 4 and 5. Track both by meaning. |
| Proposal sections 4–7 cover phone and hours. PRD separates stock. Staff 08 and Admin H03 call it a preview. Y includes a vaccine field. | The owner approved clinic availability beyond proposal scope. Permit the four status choices and a short controlled note only. Dashboard figures, counts and timestamps in examples are fictional. |
| Staff 08.08 calls for Health Office approval. Admin H03 and H04B show read-only supply. H03 shows RHU availability and additional labels. | Use direct audited Staff publication with expiry. Derive due, call first and not reported. An RHU without an eligible reporter remains unknown. No RHU Staff role inferred. |
| Proposal covers guides and tips. M and L show posts. H06 sometimes calls a guide a post. | Use the approved post addition. Reuse revision control with distinct linked post and guide kinds. Pet diary remains local. |
| H06–08 suggests automatic translation. Screens include illustrative clinical text. | Review each locale with an official source, reviewer name and date. Archive without a restore operation. |
| Proposal assumes connectivity. V.06, T.05 and site About imply offline care. Site FAQ says offline reading is planned. | Online directory, referral and AI operations only. Ship reviewed local urgent material before release. Do not promise a complete offline guide or live offline status. |
| Initial scope kept coordinates local. Data allows a public center point and Admin H04/H04B shows pins. B1 sample pins are approximate. | The owner delegated the distinction. Keep all personal coordinates off the server. Permit only verified public facility coordinates. Use the address when missing. |
| Y shows both people ahead and a ticket. K and Staff show one-based place, with time and ticket examples. K.05 says no active ticket. Admin H11 omits called. | Derive people ahead and place separately. Keep historical ticket after terminal status. No reserved time. Map called to arrived for patients and to the service bucket in H11. |
| J.00 and H14 link independent prototype sessions. K offers a decline demo. J.05 implies a safe draft. | No automatic advance, privileged cross-role link or simulated success. Device drafts can disappear. Reconcile the protected key against the authoritative server response. |
| X.02 and J use a grouped guardian field. API examples use placeholder IDs, omit an explicit payload version and recipient name, and show one adult. P.07 allows an optional incident town. | Apply Data's guardian name and relationship, UUIDs, payload version 1, reviewed `centerNameAtSend` and required residence. Keep incident town optional and independent. A previously unseen local revision cannot be checked against unsent device edits. |
| API uses proposed HTTP routes and a short sequential-looking reference. Actual Android uses PostgREST. Staff 03 and 04 show differing illustrative times. | Preserve the exact town path. Use typed RPCs and server timestamps for private operations. Recommend a random reference suffix. Use the physical response mappings in the client guide. |
| Staff dashboard and details show category badges, AI assistance and category filters. API omits these. Security forbids accepting a category as a clinical finding. | Optional educational category requires specific consent, reviewed revision and server verification. Omit the AI badge. Do not use category to reorder tickets. |
| Staff 05 and 07 preview disabled phone and print functions. Staff 03 mentions internal notes. | Limit contact or print to audited, purpose-specific handoff by assigned Staff. No saved print copy, messaging integration or arbitrary notes column. |
| Staff 08 shows a private duty roster. Admin H04 can edit contact details while H05 assigns maintenance to Staff. | Exclude the roster. Oversight verifies directory records. Staff maintain only the approved public contact, hours and vaccine fields. |
| Staff 01 and Admin H09–10 show open access requests, invitations and decisions. H12 shows profile edits. | Use trusted Auth provisioning and an auditable one-clinic assignment for existing accounts. No unauthenticated intake, self-service role edits or application PII store. Verified employment remains a human check. |
| Staff and Admin show a 30-minute inactivity timeout. Local Auth has a one-hour JWT lifetime. PRD leaves recovery open. | A JWT lifetime does not implement idle timeout. Verify portal idle behavior and session revocation before claiming it. No credential recovery via referral data. |
| Portal settings and bells suggest synchronized alerts, photos and saved preferences. PRD keeps push separate. O.05 suggests a local history cap. | Derive indicators from authorized reads. Keep personal choices and read flags on device. No push, profile media, server history or forced replacement. |
| Admin H11 shows small counts, CSV and activity. Health Office links in V.05 and site Privacy suggest deletion support. | Limit counts and exports to the approved aggregates and safe non-case audit. Route deletion requests to verified clinic handling. No case lookup privilege for oversight. |
| H12 release settings show an example APK. Site Download and Terms state the build is unavailable. Site Centers is an external search. | Keep site content static except reuse of approved public guidance. No release table, hosting, dynamic website clinic database or demo download. |
| Anonymous sign-in was initially disabled locally. | Enable locally. Hosted settings require separate approval. |
| Repository policy keeps planning files local. A web teammate needs the contract. | Share the two reviewed documents through the team's approved handoff process. They will not accompany a normal clone under the current ignore rules. No change to Git policy here. |

## Phase 2 verification plan

These are acceptance and follow-up criteria. See [the local run report](VERIFICATION.md) for actual coverage and omissions.

1. Apply existing and new migrations to a clean **local** project only. Check all 48 distinct published text IDs, ascending labels, denied extra columns and writes, and signed-out and signed-in reads. Check unapproved and expired material cannot be retrieved, including via direct tables, views or GraphQL.
2. Use synthetic identities to test anonymous versus permanent sessions, lost and revoked sessions, another owner's request and receipt, cross-clinic search, mutation, print and contact, self-promotion, forbidden clinic fields, invalid assignment, and failed Admin or Health Office narrative access including audit and export paths.
3. Test age 0, 17, 18, invalid age, missing guardian or relationship, Unicode names, phone formatting, invalid residence, stale notice, changed consented data, invalid category, disabled intake, RHU, cleared verification and concurrent clinic edits. Every failed send must leave no partial records or ticket allocation.
4. Race independent owners, identical and altered retries, different keys for the same incident across clinics, capacity limits, lookup during a send, and a delayed concurrent request. Verify unique tickets, one snapshot and consent per accepted case, no duplicate actions and stable reference. Roll back an injected failure after counter allocation.
5. Exercise every allowed edge and reject skips, reversals and terminal edits. Interleave two workers, check expected-version conflicts and action replay, confirm mismatch is inert, verify the example above, decline a middle ticket and test midnight carryover. Read positions and versions from both clients.
6. Test all vaccine states, fresh unknown, stale and missing reports, report authorship, expiry and read-only oversight. Test EN/FIL revisions, failed translations, source changes, linked guide withdrawal, publication and archive. Verify sample removal affects no real data and retention cannot remove active cases.
7. Compare migrations, seed, clean-install script, account linking, cleanup, generated types, ERD, dictionary, API, client guide and this map before reporting actual local results. Keep hosted deployment separate.
