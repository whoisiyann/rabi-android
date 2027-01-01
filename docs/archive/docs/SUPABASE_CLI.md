> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Supabase CLI

Work from the repository root with the [local development tools](https://supabase.com/docs/guides/local-development). Keep CLI state, private backups, database credentials and tokens outside version control. Android needs only the settings in [Supabase setup](SUPABASE.md).

## Review the Centers migration

Use Python 3.10 or later to generate a new file from the [reviewed CSV](../../../database/review/centers.csv). The generator refuses to overwrite files. The current CSV includes a later gate correction, so the initial load alone differs. To check the combined migrations, run this generated SQL only against the isolated local database after applying all migrations. Expect `INSERT 0 0`. For subsequent revisions, choose a fresh migration filename and check it before applying.

```powershell
$preview = Join-Path $env:TEMP ("centers-" + [guid]::NewGuid() + ".sql")
python database/review/generate_centers.py $preview
python database/review/generate_centers.py $preview --check
```

Check every changed source, stable ID, facility point and missing field against [Centers data](CENTERS_DATA.md). The load upserts by ID and preserves manual withdrawals, links to approved clinics and later research. Removing a CSV line leaves an existing row untouched. Withdraw it explicitly by setting `is_published=false` in a reviewed forward migration.

On an isolated local Supabase database with the previous migrations already installed, apply only the pending changes and run the rollback-only pgTAP files.

```powershell
supabase migration up --local
supabase test db --local
```

The tests assume the migration data alone. Keep the separate integration fixtures and script off hosted databases.

## Hosted deployment

1. Confirm the linked project, its applied migration history and explicit owner authorization. Inspect a private backup of schema, application data, roles and migration history before deployment.
2. Run `supabase db push --remote --skip-vault --dry-run`. Stop on any unexpected version, change to an applied file or mismatch with the reviewed migrations. The initial Centers release included `20261230060000` and `20261230060100`. The follow-up deployment included only `20261230093500` for the Villaflor gate.
3. After a clean review, use `supabase db push --remote --skip-vault` with the same target and migration files. Do not push config, roles or seed data.
4. Fetch every page of `public.list_centers` with the publishable client. Compare distinct IDs, total, town and coverage counts with the reviewed snapshot. Check that listed records cannot receive referrals and have no supply or verification claim. Keep all credentials and connection strings out of command output and logs.
