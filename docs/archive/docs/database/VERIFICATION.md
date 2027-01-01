> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# Phase 2 verification

> Historical phase record. For current table and field names, use the [dictionary](DATA_DICTIONARY.md). For the eight-migration release, use [the current guide](../../database/README.md). Earlier fixture instructions are retired.

Local Docker on 27 December 2026. Supabase CLI 3.8.0, PostgreSQL 17.12 and Node 24.18.1. The [setup guide](SETUP.md) describes the exact prerequisites and PowerShell environment. No hosted SQL, remote reset, deployment, client source changes or commits.

## Results

| Check | Observed outcome |
| --- | --- |
| `docker info`, local `supabase start` with the exclusions in Setup | Linux engine 29.10.2. Database, Auth, gateway and REST available. Local anonymous sign-in enabled and used. |
| `supabase migration up` during development and `supabase db reset` for the clean run | Original town migrations unchanged. Four new migrations and the UTF-8 seed applied. |
| `supabase test db` | 16 pgTAP assertions passed, including RLS, grants, pinned definer paths, invoker views, hidden town columns and denied direct access. |
| `node supabase/tests/database/local.integration.mjs` | 214 checks passed across 30 RPCs. Local Auth issued real sessions for synthetic users. No Auth table writes or client service keys. |
| Concurrent HTTP calls | Eight distinct submissions and two simultaneous retries. Exactly eight creations. Tickets A-01 to A-08, positions 1 through 8 and version 1. Closing the first moved every follower up one rank with version 2 and unchanged ticket. |
| Invalid cases | Rejected absent or wrong consent, notice mismatch, invalid age, missing guardian, bad contact, unsupported category, ambiguous site, extra coordinate, RHU, stale versions, skipped state, premature NO_SHOW and altered retries. An injected snapshot failure left no referral or counter. |
| Access isolation | Cross-owner receipt and lookup denied. Different clinic case, contact edits, vaccine edits and transitions denied. Staff name and accreditation edits denied. Metadata spoofing, self-grant, disabled Staff and oversight case reads failed. Counts exposed only day, clinic, status and total. |
| Business paths | Adult and minor, ages 0, 17 and 18, explicit guardian check, same-day decline, prior-day manual NO_SHOW, protected print and contact, both caps, all four vaccine statuses and expired supply, source and reviewer gates, withdrawal and linked posts. |
| `supabase db reset --last 6 --no-seed`, empty catalog check, then `psql -Xq -v ON_ERROR_STOP=1` with the full installer | Installed once into empty local Supabase. 48 towns, 5 centers and 18 published language versions. Same 16 pgTAP checks passed. |
| Account linking and cleanup | Seven confirmed accounts linked to six portal roles and a synthetic fixture owner. Seven referral states and four supply states. Cleanup blocked on non-sample dependencies. The separate `node supabase/tests/database/local.integration.mjs --cleanup` retirement race waited behind the database lock, returned 409 NOTICE_CHANGED and left no referral or ticket. Repeated cleanup preserved the unflagged control center, eight Auth identities and 48 towns. |
| Local `plpgsql_check` inside a rollback | Zero diagnostic rows for private and internal PL/pgSQL functions, including triggers. |
| `supabase gen types typescript --schema public`, Prettier and `tsc --noEmit --strict --skipLibCheck` | Generated public schema types. Strict type check passed for the 30 client calls with the nullable-argument overlay. A local supabase-js 2.121.0 smoke test returned HTTP 200, created A-01 and found it by request ID. |
| Documentation | Four Mermaid diagrams parsed. The catalog, dictionary, design and ERD agreed on all 149 columns in 13 tables. Compared all 30 signatures and examples with the API map and types. Checked all 420 saved Figma IDs, 106 column references, 11 original API operations and 8 proposal objectives. All six migrations and the seed matched the bundle in order. |

A final local reset removed disposable test users and unflagged test cases. Confirmed zero Auth users and referrals, 48 towns, five centers, two notices and 18 labeled releases. Interactive intake stays off until account linking. The reduced local stack has no Studio UI.

## Boundaries

No hosted project, hosted migration history, dashboard permissions, email delivery, production rate limits, provider redirects, GraphQL path or Lucidchart import was exercised. The SQL Editor bundle was executed through PostgreSQL in the local Supabase container. The two existing app clients were not built or modified. Android credential storage, lost-device behavior, end-to-end web screens, peak-volume testing, real midnight clock rollover, long-lived sessions, backup restoration and retention processes remain separate. Day rollover uses an earlier-day fixture. No AI endpoints, schedules or notification delivery were added.

The bilingual examples remain pending professional review. See [source limitations](../reference/SOURCES.md) and [3-Tap coverage](../reference/CONTENT_REVIEW.md). No sign-off on clinical suitability, legal effectivity or production privacy controls is implied.
