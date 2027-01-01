> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# Rabi Phase 3 deployment record

> Historical phase record. For current table and field names, use the [dictionary](DATA_DICTIONARY.md). For the eight-migration release, use [the current guide](../../database/README.md). Earlier fixture instructions are retired.

27 December 2026 UTC · Production · eu-west-1 · Supabase CLI 3.8.0 · PostgreSQL 17.12

## Result

All four approved database migrations were applied to the linked Rabi project. The two previous town migrations remain in place. The CLI reported four applied, zero seeds and a successful exit. A subsequent migration list matched all six versions. The post-deployment dry run reported up to date with zero pending migrations or seeds.

| Version | Purpose |
| --- | --- |
| 20261227080100 | Application tables, constraints, indexes and submission limit defaults |
| 20261227080200 | Privilege boundaries, policies, views and API functions |
| 20261227080300 | Confirmed facts and educational result validation |
| 20261227082700 | Notice retirement, consent locking and ambiguous result checks |

The approved command was `supabase db push --remote --no-include-seed --skip-vault --yes`. The migration files matched the tested bundle before deployment. No remote reset, full installer, seed, role dump import, demo linker or demo cleanup script was executed on production.

## Recovery preparation

The CLI listed no available provider backups and point-in-time recovery was off. A user-restricted backup outside the repository contains the public schema and data, migration schema and history, role timeout settings, the existing ensure_rls event trigger and SHA-256 manifests. This is an application-level logical snapshot. It excludes managed platform internals, Auth credentials, secrets, file binaries and infrastructure settings. There were zero Auth users and zero Storage objects at preflight.

An isolated local restore matched the hosted ledger and town row digests. The event trigger was restored as its original owner and role timeout statements were checked under rollback. The migration rehearsal used local Auth definitions, isolated role names and a rollback. The existing public function was the RLS event trigger handler. No new schema, role or RPC names conflicted. The restore-test database and isolated configuration were left locally after an automated approval check blocked optional cleanup. All six SQL backup file hashes were verified again after deployment.

## Hosted verification

- All 48 published Pangasinan town records retained the original row digest. The signed-out query returned the two intended columns and 48 text IDs. A hidden town column returned HTTP 401.
- All 12 private tables have RLS. No raw private table grants to client roles, no private helper executes granted to clients, no unpinned definer search paths and no invalid constraints or indexes were found. Both private schema profiles returned HTTP 406. Direct case and snapshot routes returned HTTP 404.
- Local and remote definitions matched across 145 private columns, 129 constraints, 80 application functions including the 30 public RPCs and their implementations, 35 indexes, 18 policies including towns, 5 custom triggers and 4 views.
- All six public RPCs returned HTTP 200 with empty or null results. Signed-out queue, role, report, submission and lookup calls returned HTTP 401.
- After database verification, an isolated config diff showed exactly one update. The approved hosted anonymous sign-in setting changed from false to true. The live Auth endpoint confirmed it. The other configuration differences matched their pre-change digest. Email auto-confirm remained off.
- A temporary real anonymous session used the publishable key for client tests. Lookup returned NOT_FOUND, a nonexistent receipt returned HTTP 404, incomplete intake returned HTTP 422 and all 21 portal RPCs returned HTTP 403. The temporary identity was removed using the Auth administration endpoint and its absence was verified.
- Final application counts were zero in all private tables except the singleton configuration row with hourly cap 5 and active cap 3. Auth users and Storage objects were both zero.

## Readiness boundary

The database and anonymous access are deployed. There are no real centers, sharing notices, published clinical materials, assigned workers or portal accounts. Registration cannot succeed until the approved records and coverage exist. No patient case or clinical record was created during hosted verification. Positive queue changes, Staff workflows, Admin publication and concurrent acceptance remain covered by the [local tests](VERIFICATION.md). No end-to-end Android or web test against live patient records was performed.

Before opening intake, provision verified oversight accounts and Staff, verify clinic details, configure reviewed privacy notices, approve clinical and translated content, confirm abuse controls, and review retention and recovery. Follow the [client guide](CLIENT_GUIDE.md) and [setup guide](SETUP.md). Keep the installation bundle and training data off production.
