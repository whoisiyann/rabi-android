> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck installation and verification

[Client guide](CLIENT_GUIDE.md) · [Schema](ERD.md) · [Activation checklist](../../database/review/README.md)

Use a disposable local stack for automated tests. Never copy real patient details or hosted credentials into that stack. The commands below require the project checkout. The portable SQL package contains the installation scripts only.

## Existing checkout and local Docker

Use Docker Desktop with Linux containers, Supabase CLI 3.8.0 and Node 24 from the repository root. Commands below use the CLI 3.8 syntax. Database commands default to local. Never append a remote flag to a reset. Never paste unfiltered CLI status output into a chat, issue or log. The CLI may show secrets on start.

1. Check the existing local stack and save any local work before a reset. Use `supabase start` for a new stack with Studio or start the reduced stack below for tests. After a local config change use `supabase stop` then start it again. This project enables anonymous sign-in locally in `supabase/config.jsonc`. Keep the email provider enabled. Automated test signups require local email confirmation disabled. Keep production email verification enabled.
2. Use one installation route. The normal CLI route below runs both original town migrations, all new migrations and `supabase/seed.sql`. A reset erases that local stack’s database and local Auth users. Do not start a second stack on the same ports.
3. A normal reset leaves only official reference rows and the referral limits. Run automated tests only on a disposable database. Synthetic test records are isolated under supabase/tests. Never use those files as seeds.

```powershell
supabase start -x realtime,storage-api,imgproxy,mailpit,postgres-meta,studio,edge-runtime,logflare,vector,supavisor
supabase db reset
supabase test db
$env:RABI_LOCAL_PUBLISHABLE_KEY=(supabase status -o json | ConvertFrom-Json).PUBLISHABLE_KEY
node supabase/tests/database/local.integration.mjs
```

## Automated tests

Expect 20 pgTAP checks and 246 integration checks. The separate notice retirement race uses the same command with `--race` on a freshly reset local stack. Reset that disposable stack after testing to remove all synthetic accounts and records. The integration runner requires localhost, Docker container supabase_db_Rabi, a clean database and a local publishable key.

## Installation choices

See the [database guide](../../database/README.md) for the full Supabase SQL, MySQL alternative, separate seeds and the [deployment record](../../database/review/README.md). The full scripts are for empty projects only. Do not run a full script on top of CLI migrations. Keep anonymous patient sign-in separate from the process for verifying work accounts. Only the publishable key belongs in a client.

## Lucidchart ERD

Use the [editable ERD](https://lucid.app/lucidchart/ec0eedec-4e79-48fe-9e41-2c4c2a418d7e/edit?page=4prZqDH-25eU) on the RabiCheck ERD page. The diagram uses native Lucidchart entities and connectors. Edit a field inside the table or select a connector to change its endpoints and label. Keep the primary key divider just below the primary key rows after adding or removing fields. After a schema change, verify the keys and relationships against the migration and refresh the [offline PNG](../../../../database/RabiCheck-ERD.png). Keep patient records, credentials and backups out of the diagram.
