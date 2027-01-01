> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Supabase setup for Rabi

## Android

The hosted project belongs to the Rabi team. To enable public reads on a new checkout, copy [supabase.local.properties.example](../../../supabase.local.properties.example) to `supabase.local.properties` at the project root. Fill in the project URL from **Connect** and the publishable key from **Project Settings → API Keys**. Sync Gradle and rebuild. Never put a database password, connection string, access token, service role or secret key here. Values in BuildConfig can be extracted from an APK. A publishable key identifies the client, and database policies enforce access.

The file is ignored by Git. Without it the project still builds and onboarding remains local. A directory request without configuration goes to the ViewModel's Unavailable state. The CLI and Docker are unnecessary to run the Android app.

## Centers

Android calls `public.list_centers(p_cursor)` by named argument, starting at 0. Each page returns up to 50 `items` sorted by name and ID. Follow `nextCursor` until null, even when a full page ends the list. Search, filters, location and routing stay out of this request. The existing optional RPC parameters also support town, type, literal name, town or address search, and eligibility.

| `listingStatus` | Public data | Intake |
| --- | --- | --- |
| `LISTED` | A published row in `private.center_listings` with a stable text ID, `sourceName`, HTTPS `sourceUrl` and ISO `checkedOn`. Address, phone, facility coordinates, `hoursText`, anti-rabies `schedule` and reported `expiry` may be null. | Always `eligible=false`. `verifiedAt`, `accreditation` and `vaccine` are null. Structured `hours` is empty. A source expiry is historical evidence. Call to confirm current accreditation, opening hours and services. |
| `VERIFIED` | An active, published clinic from `private.directory` with a UUID and admin verification date. Pins require separate verification. | Existing clinic, staff and referral checks still apply. Vaccine reports have their own expiry. |

Only published Pangasinan towns appear. The [schema migration](../../../supabase/migrations/20261230060000_list_sourced_centers.sql) keeps the same public RPC signature, execution grants and read-only roles. The runtime can read published, unmatched listings through row level security. Neither Android role can query or modify the raw tables. `get_center(uuid)`, referral submission and queues still use operational clinics. The app reads a listing’s details from the directory response.

The [initial load](../../../supabase/migrations/20261230060100_load_sourced_centers.sql) and [Villaflor gate correction](../../../supabase/migrations/20261230093500_correct_villaflor_gate.sql) are applied. On 30 December 2026, the public RPC returned 75 distinct listings across two pages, including 28 facility pins. No listed record appeared in the eligible-only response.

See [coverage and missing facts](CENTERS_DATA.md), [review steps](../database/review/README.md) and [migration checks](SUPABASE_CLI.md).

## Health Office posts

The same URL and publishable key enable [M.01](../../../app/src/main/java/com/rabicheck/app/ui/posts/PostsFragment.kt). The [source](../../../app/src/main/java/com/rabicheck/app/data/remote/SupabasePostsSource.kt) calls the public PostgREST functions documented in the [client guide](database/CLIENT_GUIDE.md). Both return arrays of up to 50 release records per offset.

- Home and Guide read `list_posts(p_locale, p_cursor)`. Home uses the first current post title. The feed displays the released text and HTTPS sources in server order.
- The reader calls `list_guides(p_locale, p_topic, p_cursor)` and matches the post’s `guideId`. A missing translation or withdrawn guide stays unavailable. The backend filters withdrawals and enforces publication. The client also checks expiry and the release fields.
- A successful empty response shows an empty feed. Publish a reviewed guide and a post linked to it in the same language through the authorized Health Office workflow to populate the feed. No patient data, writes, account or admin credentials are involved. Test cards exist only in the test APK.

## Standalone guide topics

The two Guide rows call the same public `list_guides` function with `ADVICE` or `MYTHS`. The reader selects the first valid current release for that language and topic in server order. An exact post link never switches to another ID. Advice uses `do` and `avoid` items, each with an instruction and an optional title. Myths require alternating `myth` and `fact` items in the same release. Empty or unavailable topics offer refresh or retry and access to help. The debug preview reads only bundled design examples and does not publish or store them.

## Public town directory

- [Migration](../../../supabase/migrations/20261226145459_create_public_towns.sql) creates `public.towns`. Stable text IDs preserve leading zeros. A trusted publisher supplies a verified display name, province and publication state. Unpublished is the default.
- The Android role reads only `id` and `display_name` for published Pangasinan rows. Both signed-out and signed-in mobile roles have no table writes. Avoid `select *`. The Data API denies access to the internal fields.
- [SupabaseTownSource](../../../app/src/main/java/com/rabicheck/app/data/remote/SupabaseTownSource.kt) uses PostgREST with a lazily initialized client. The default town directory factory injects it through RemoteTownRepository. A fake can still be supplied for tests. The picker and approximate location lookup share this read path. Geocoding uses the Android system provider. Coordinates are never sent to Supabase. No user account, medical record, location or onboarding state is uploaded.
- Keep synthetic fixtures out of migrations and production releases. A successful request with an empty directory is a valid result.

## Opt-in smoke test

Use an authorized emulator with internet access. Install debug and Android test APKs. The default test run skips this live call. In PowerShell, run the following with adb on PATH and only the intended test emulator connected.

```powershell
adb shell am instrument -w -e class com.rabicheck.app.SupabaseTownTest -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

The test calls the Android repository and fails on connection, permission or decoding errors. It never creates data. Use a separate test project for further fixture tests.

## Schema maintenance

Use the Supabase CLI from the project root with a personal login. Link only to an authorized target. Keep local CLI state ignored. Review the SQL, target and dry run before pushing any future migration. The generated `supabase/config.jsonc` holds local defaults. Do not push it over hosted settings. No Auth, Storage or Edge Function deployment is needed for public reads.

[Android quickstart](https://supabase.com/docs/guides/getting-started/quickstarts/kotlin) · [API keys](https://supabase.com/docs/guides/getting-started/api-keys) · [Securing the Data API](https://supabase.com/docs/guides/api/securing-your-api) · [RLS](https://supabase.com/docs/guides/database/postgres/row-level-security)

## Pangasinan directory

[Migration](../../../supabase/migrations/20261226160102_publish_pangasinan_towns.sql) inserts 48 public directory records. [PSA PSGC](https://psa.gov.ph/classification/psgc/citimuni/0105500000) provides the 10-digit city and municipality IDs and names. The [province](https://www.pangasinan.gov.ph/the-province/about-pangasinan/) also lists four cities and 44 municipalities. City names use the Figma suffix format, e.g. Dagupan City. The all-province option is local and clears the selection. Reconcile future PSGC changes through a reviewed migration. This directory contains no clinic information or patient records.
