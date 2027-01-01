# Database

[Ordered Supabase migrations](../supabase/migrations/) define the current PostgreSQL schema. Read later replacements and [renames](../supabase/migrations/20261227101500_clarify_clinic_and_referral_schema.sql) before relying on early table names. The [ERD](../supabase/RabiCheck_ERD_DB.vuerd.json), [field guide](../database/field_guide.csv) and [generated types](../database/types/database.types.ts) are aids. Older full SQL and MySQL exports are snapshots.

## Connect and test

Android reads `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` from the ignored root properties file. Use both or neither. The URL must match the hosted HTTPS form in [Gradle](../app/build.gradle.kts). Never put database credentials there. Use an isolated local Supabase stack for [database checks](TESTING.md). Do not repoint the APK at a privileged service.

## Ownership

| Tables | Purpose and access |
| --- | --- |
| `public.towns` | Public directory projection. Android reads the ID and display name. Preserve leading zeros. |
| `private.provider_listings`, `center_listings` | Source research and publishable directory entries. Client access goes through the directory RPC. Research never grants intake. |
| `private.clinics`, `staff_accounts`, `vaccine_reports` | Clinic identity, verified assignment and dated availability. Only assigned staff report for their clinic. |
| `private.health_content`, `content_versions`, `consent_notices` | Content identity, reviewed revisions by language and versioned notices. See [publication rules](CLINICAL_SAFETY.md). |
| `private.referrals`, `referral_details` | One accepted submission and its restricted details. Keep the exact confirmed snapshot, consent and recipient name. No chat history. |
| `private.referral_limits`, `daily_queues`, `queue_history` | Submission throttling, atomic ticket allocation and state transitions. |
| `private.activity_logs` | Restricted operational audit. Keep patient narratives out of diagnostics. |

All tables after towns are private. Keep RLS, narrow grants and server-side role checks. Public RPC wrappers call restricted functions. Review grants and policies together. A generated type grants no access.

## Directory and intake

- A `LISTED` row can be public but cannot take referrals. A `VERIFIED` record still needs a separate eligibility check. Never infer accreditation from map pins, names or old CSVs.
- A published, active, verified ABTC must also participate, accept cases, have checked contact details and active verified staff. Recheck at submission. RHU visibility alone does not authorize intake.
- [Publication migration](../supabase/migrations/20261231120000_secure_clinic_publication.sql) links matching listings and limits staff supply updates to 24 hours. Mark stale or absent reports clearly. Never promise availability.

## Trace a field across migrations

| Change | Read in order | Verify locally |
| --- | --- | --- |
| Public clinic data | [Sourced listings](../supabase/migrations/20261230060000_list_sourced_centers.sql), then [publication](../supabase/migrations/20261231120000_secure_clinic_publication.sql) | [Listing tests](../supabase/tests/database/center_listings.test.sql) and [clinic portal tests](../supabase/tests/database/clinic_portal.test.sql) |
| Consent or reviewed facts | [Fact validation](../supabase/migrations/20261227080300_validate_reviewed_facts.sql), [consent checks](../supabase/migrations/20261227082700_guard_consent_and_ambiguous_results.sql), then [referral schema](../supabase/migrations/20261227101500_clarify_clinic_and_referral_schema.sql) | [Access tests](../supabase/tests/database/access.test.sql) and [relationship tests](../supabase/tests/database/relationships.test.sql) |
| Roles or guide releases | [Portal access](../supabase/migrations/20261227090500_validate_releases_and_portal_access.sql) and any later replacement of the same function | Check a permitted write, a denied role, stale version and public read after withdrawal. |

Follow each public wrapper to its effective implementation. Compare grants, input validation, returned fields and the consuming [client](API.md). Preserve IDs as strings where the contract requires them. A listing ID and a verified clinic ID are not interchangeable.

## Queue invariants

Allocate a ticket per clinic and local day in `Asia/Manila`. Position is computed across active cases by clinic date and ticket. Display the date with the number. Do not expire active cases at midnight. Terminal cases have no position.

Staff advance NEW → RECEIVED → ARRIVED → CALLED → SERVING → CLOSED. Verify identity and guardian where required before arrival. A mismatch alone does not decline a case. Explicit decline from NEW or RECEIVED yields NOT_CONFIRMED. NO_SHOW is only for earlier clinic dates before arrival. Keep reasons private. Closure records an administrative handoff, never completion of treatment.
