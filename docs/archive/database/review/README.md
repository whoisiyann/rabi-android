> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck activation checklist

30 December 2026 · See [installation files and ERD](../README.md) and the [field guide](../../../../database/field_guide.csv).

**Directory listings are separate from patient intake.** The owner approved showing researched facilities with their sources. See [current coverage](../../docs/CENTERS_DATA.md) and the [public RPC contract](../../docs/SUPABASE.md#centers). Research grants no clinical or privacy approval.

## Verification record from 27 December 2026

A read-only hosted check found 48 towns and 53 source listings, zero authorized accounts, zero operating clinics, zero notices and zero medical releases.

A private backup of application schemas, role definitions, data and migration history was taken before the change. Schema and data were restored locally using matching Auth structure and existing roles. A trial transaction on that restore passed, including procedural checks. The backup excludes hosted service configuration. Auth and Storage had no records at preflight.

The hosted dry run returned only `20261227101500_clarify_clinic_and_referral_schema.sql`. The migration includes reference listings. The CLI applied one migration with no separate seed, configuration or role import. All eight versions matched afterward. Hosted and local comparisons matched for 149 private columns, 136 constraints, 82 functions, 38 indexes, 18 policies, six triggers and four views. The other four fields belong to public.towns. Row security is on for all private tables. Neither client role has direct private table grants.

Both the fresh Supabase installer and the CLI sequence passed 20 pgTAP checks and 246 local integration checks across 30 RPCs. A concurrent consent retirement prevented the send without leaking a ticket. The local stack was reset to the official reference seed after tests. Hosted verification checked actual schema definitions, public reads and denials for signed-out operations. No real staff or patient workflow was exercised on the hosted service.

MySQL 8.4.13 imported all 15 tables including users, 153 application columns, 23 foreign keys and 76 checks. Seeding twice preserved the counts. Invalid clinic publication, anonymous email and a missing town reference were rejected. This tests schema behavior only.

## Provider research

The private `provider_listings` table preserves the original evidence for operator review. The [original CSV](../../../../database/review/pangasinan-provider-candidates.csv) contains public facility facts from the [PhilHealth list of accredited Animal Bite Package providers](https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4), updated 30 September 2026, pages 4–6, rows 99–151. Check the [current index](https://www.philhealth.gov.ph/partners/providers/facilities/accredited/) before use. Source PDF SHA-256 was `eda0249c0b5401ab640b8917332617668a980f3e18ea79d488d3ad3226096994`.

- 53 entries match 35 of the 48 towns. The list shows 39 expiries on 31 December 2026, six on 31 December 2027 and eight on 31 December 2028. Confirm renewal and service status before making any current accreditation claim.
- Import town_id as **text** to keep the leading zero. Source names are preserved. Alaminos and Urdaneta map to the corresponding cities. Pozorubio maps to Pozorrubio. Verify rows 119, 136 and 137 for spacing or spelling.
- 14 names also appear in the [provincial hospitals list](https://www.pangasinan.gov.ph/department_category/hospitals/) or [provincial directory](https://www.pangasinan.gov.ph/directory/). The CSV links each match. A name match confirms neither current accreditation nor willingness to participate. Direct DOH regional and facility pages returned HTTP 403 during this review. No current DOH certification was independently verified.
- Verify facility identity, classification, registry reference, public address, phone, hours and referral agreement directly with the authorized office before approval. Never assume availability, assign roles from a directory, or import these entries as approved centers.

## Public listings

1. Maintain one stable text ID per facility in [centers.csv](../../../../database/review/centers.csv). Keep the original source number when a row matches the September 2026 list. Record the primary source in `source_name` and `source_url`, the actual research date in `checked_on` and additional evidence in `other_sources`. Keep dates in ISO format and unknown facts empty. Include coordinates only for an identifiable facility from an official source or OpenStreetMap.
2. Use the [generator](../../../../database/review/generate_centers.py) and [CLI checks](../../docs/SUPABASE_CLI.md) to prepare a new data migration. Only the reviewed public fields enter `private.center_listings`. Additional citations stay in the CSV and coverage document. Confirm counts after deployment.
3. For a withdrawal, set `private.center_listings.is_published` to false through a reviewed migration. Upon independent approval, link the listing to its operational UUID via `private.center_listings.clinic_id`. Record the same evidence match on `private.provider_listings` when applicable. The public directory suppresses linked aliases and same-town name matches with verified clinics. A name match alone never approves a clinic.

## First activation

1. Use [check_readiness.sql](../../../../database/check_readiness.sql) in the SQL Editor as a trusted operator. It is a read-only inventory. Thresholds describe coverage for the full pilot, including Health Office, RHUs and both locales. Individual RPCs enforce their own conditions. Counts cannot prove the completeness of medical guidance or approval.
2. Obtain appointments from the responsible institution. Create separate confirmed Auth accounts with the dashboard. Match UUID and work email out of band. Run a private, filled copy of [initial_oversight.sql](../../../../database/review/initial_oversight.sql) once per initial Admin and Health Office role. The verifier must be a distinct confirmed user whose authority the operator independently verifies. Keep signed approvals outside the repository. The template never creates users, changes passwords or overrides existing assignments.
3. Use save_center and verify_center with reviewed details. Keep intake off. Activate the center, assign a confirmed Staff account to the participating ABTC through manage_staff, and confirm the assignment. Use the current version for every edit. An RHU listing alone cannot receive an ABTC referral.
4. Obtain privacy approval of the bilingual sharing notice (local `database/review/sharing-notice-draft.md`). Confirm the guardian workflow, lawful basis, retention, small-count reporting safeguards, processors and contacts. Use [initial_notices.sql](../../../../database/review/initial_notices.sql) only for approved initial texts. Check both get_notice calls for version 1. Future versions require coordinated retirement of the prior notices.
5. Obtain named clinical review of the source material, translations and checker branches. Publish the approved versions through save_content and publish_content. Confirm the guides and checker appear in both languages.
6. Confirm abuse protection, recovery redirects, endpoint access, backups, authorized clinic testing and the procedure for unavailable staff. Enable intake using set_center_access only for the verified participating ABTC after approval. Recheck the report, public eligibility, signed-in role boundaries and an authorized end-to-end pilot. Pause intake if coverage lapses. Never run the destructive local test suite against hosted data.
