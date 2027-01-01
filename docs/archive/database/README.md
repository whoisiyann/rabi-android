> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# RabiCheck database

**Use the existing hosted Rabi project for integration.** It already has eight migrations, including the clinic and referral schema update. The schema and reference lists are installed. Patient intake stays closed until the institutions approve the people, clinics, content and privacy process.

- [Editable Lucidchart ERD](https://lucid.app/lucidchart/ec0eedec-4e79-48fe-9e41-2c4c2a418d7e/edit?page=4prZqDH-25eU) · [How to edit](../docs/database/ERD.md) · [Print image](../../../database/RabiCheck-ERD.png)
- [Gabay sa Filipino with searchable fields](../../../database/Gabay.html) · [Field guide and old-to-new names](../../../database/field_guide.csv) · [Full dictionary](../docs/database/DATA_DICTIONARY.md)
- [Client RPCs and payloads](../docs/database/CLIENT_GUIDE.md) · [Activation checklist](review/README.md)

## Files to use

| Goal | File | Instructions |
| --- | --- | --- |
| Check the existing Supabase deployment | [check_readiness.sql](../../../database/check_readiness.sql) | Read-only. Use the trusted SQL Editor. Counts do not constitute approval. |
| Verify the ERD | [check_relationships.sql](../../../database/check_relationships.sql) | Read-only. Compare the 24 foreign keys and both ends of each relationship with the [ERD guide](../docs/database/ERD.md). |
| Build a new Supabase project | [rabicheck_full.sql](../../../database/rabicheck_full.sql) | Run the whole file once as postgres on a new empty Supabase project with Auth. The file includes privileges, functions, checks, and reference rows. Alternatively use the CLI migrations. Choose one installation method. |
| Restore missing reference rows | [Supabase seed](../../../supabase/seed.sql) | After schema installation. Existing keys are left unchanged. The migration also includes the provider list so hosted deployment does not depend on a seed flag. |
| Build MySQL instead | [MySQL 8.4 full SQL](../../../database/mysql/rabicheck_full.sql) | Select a new empty database and import once. It includes the reference rows. |
| Restore missing MySQL reference rows | [MySQL seed](../../../database/mysql/seed.sql) | Run against the installed MySQL schema. Repeating the seed leaves existing keys unchanged. |

The normal seed contains 48 official Pangasinan town entries and 53 PhilHealth listings in 35 towns. The database also initializes one real configuration row for referral limits. Do not run the full installers on the existing Rabi project. The PostgreSQL full file depends on Supabase Auth roles, functions and schemas. Anonymous sign-in must be enabled separately for a new project's patient submissions.

## Reading the schema

In Database → Schema Visualizer choose **private** for 13 tables. The **public** schema shows towns. Keep private and internal outside the exposed schemas. In the ERD, auth.users is an external table with only selected fields shown. The remaining 14 tables are application tables. One line joins referrals and referral_details because two reciprocal foreign keys enforce a single pair.

| Table | Why the project needs it |
| --- | --- |
| towns | PSGC municipality and city names used by the directory and the patient form. |
| provider_listings | One entry in an official PhilHealth list. The office can match it to a clinic after checking the evidence. |
| clinics | One clinic whose details an authorized worker can verify. Public listing, participation and intake have separate controls. |
| staff_accounts | One work assignment for a confirmed login. STAFF has one assigned clinic. ADMIN and HEALTH_OFFICE work across clinics. |
| vaccine_reports | One vaccine status report. Older entries stay in history. An expired report is displayed as unknown. |
| activity_logs | One protected portal action, such as accessing a case or changing a clinic. Patient narratives are excluded. |
| health_content | One topic or post shared across languages and revisions. A post can link to a guide. |
| content_versions | One language and revision of a guide, post or set of checker rules. Old submissions can refer to the exact version. |
| consent_notices | One approved version of the notice in one language. The original wording remains available when the notice is retired. |
| referral_limits | One shared settings row. It controls submission frequency and the number of open referrals per patient account. |
| daily_queues | One counter per clinic and Manila calendar day. Concurrent submissions must get different tickets. |
| referrals | One patient request, its ticket and current progress. Retrying the same request returns the original receipt. |
| referral_details | One fixed copy of the confirmed facts and consent for one referral. Patient and guardian details stay separate from the live queue. |
| queue_history | One accepted action on a referral. Past actions cannot be silently edited when the current status changes. |

### Why some tables have many fields

The patient does not fill in 25 separate answers. In referral_details, one column identifies the referral, nine describe the confirmed incident and summary, seven identify the patient and any guardian, and eight record the payload format, fingerprint and consent. Many are generated or provided by the app. Guardian fields are required only for minors. Separating these details from the changing queue record protects the original submission. A separate patient directory would allow multiple reports to be linked across incidents without a requirement for ongoing patient profiles.

A clinic has 21 fields. A public clinic can appear in the directory while intake is paused. Separate verification dates protect contact information and map pins. Public coordinates are clinic coordinates only. A referral has 16 fields including a generated ticket, a request ID to avoid double submission and a version to prevent two staff members from silently overwriting each other. Position is computed. Status reports expire and fall back to UNKNOWN.

The scope covers a directory, submitted referrals, queue history, contact and stock reporting, staff assignments, reviewed bilingual content, privacy notices and aggregate reports. No separate admin, password reset, patient profile, medical diagnosis, chat archive, routing history or device location table is needed for these workflows. Drafts, pet observations and local history stay on the device. Invitations, duty rosters, push notifications and an app release editor remain outside the approved backend scope.

## Email and password

1. Work accounts sign in with email and password through Supabase Auth. The service owns **auth.users.email** and **auth.users.encrypted_password**. The latter stores a bcrypt hash. Never request the stored value from a client.
2. The database uses **staff_accounts.user_id** to reference **auth.users.id**. It checks the confirmed account, active role, clinic assignment and current ban state. An Auth login alone does not grant access to patient records.
3. A patient can use an anonymous Supabase session for sending. Browsing the directory requires no login. Keep service credentials off the client.

See [Supabase password security](https://supabase.com/docs/guides/auth/password-security) and [linking an application table to Auth](https://supabase.com/docs/guides/auth/managing-user-data).

## MySQL differences

The MySQL alternative is a relational schema for a separate backend. It implements the 153 application fields, a users table for identities, 23 foreign keys, 76 checks, unique indexes for open incidents and current releases, plus update protection for details and queue history. Use separate credentials with least privilege. Create password hashes in a trusted authentication library on the server. Store only the encoded hash. Verified staff and anonymous patients must be distinguished in backend logic.

MySQL has no PostgreSQL deferred foreign key. The backend must insert a referral and its details in a single transaction and roll back if either fails. Lock the daily counter before issuing a ticket. Verify consent, authorization, identity, limits, supported fact values and expected versions before writes. Deny direct client database access. Supabase Auth, row policies, access-controlled RPCs and the remaining server workflows must be implemented separately if switching to MySQL. The existing Android Supabase client cannot connect to it directly.

## What changed

The upgrade keeps the existing IDs, the Android towns query, the 30 public RPC signatures and the client names for data such as center_id and locale. The retired test flags are gone from the schema and responses. The migration history still mentions those columns because it must support upgrades. No test patient, worker, password, vaccine supply or approved notice appears in either installer. Synthetic test data lives only under supabase/tests and is inserted by the loopback test runner. Historical documents describe earlier builds.

A listing cannot open a queue. Review the evidence, confirm clinic participation and authorize staff first. No approved clinic, staff account, notice or medical release was available at deployment. See the [operating instructions](review/README.md) before working with any real patient.
