# Web dashboard implementation plan

For [Health Office, Admin and ABTC staff](../PRD.md#web-dashboard). Use [web tasks](TASKS.md), [screen behavior](SCREENS.md) and [browser checks](TESTING.md). The public marketing site and APK distribution are outside this work.

## Folder structure

Portal source was reviewed in a **separate** `rabicheck-site` checkout at `2c495ac`. These paths are relative to that repository. The Android checkout contains the [migrations](../../supabase/migrations/) and [database tests](../../supabase/tests/database/). Confirm both revisions before integration. The hosted version is unverified.

```text
rabicheck-site/
  README.md                    Setup and demo boundaries
  configure-portal.mjs         Generates ignored public configuration
  dist/
    portal/
      index.html               Sign-in and authenticated workspace shell
      portal.js                Role resolution, panels and confirmations
      client.js                Auth, RPC calls, paging and safe errors
      portal.css               Current tokens and responsive styles
    login/  admin/  staff/     Browser-only demos
  test/
    clinic-portal.local.cjs     Isolated browser integration test
```

## Run locally

1. Open the companion checkout. Follow its README for an approved test configuration. For example, replace the quoted path in `node configure-portal.mjs "C:\path\to\supabase.local.properties"` with the approved file path. It writes only a public URL and publishable key to ignored `dist/portal/config.json`. Check the target before signing in. Never use a service key.
2. Run `python -m http.server 8080 --bind 127.0.0.1 --directory dist` from the site root. Open `http://127.0.0.1:8080/portal/`. A local page can still point at a hosted database. Use the [isolated test](TESTING.md) for write checks.
3. Treat `/login/`, `/admin/` and `/staff/` as demos that use browser storage. Never enter real credentials or patient details there. Demo changes cannot prove server authorization or Android synchronization.

## Implementation boundaries

| Area | Current behavior | Next change |
| --- | --- | --- |
| Session | Password sign-in, in-memory token, `my_portal` checks, expiry cleanup and late-response guards. Reload requires sign-in. | Apply the same safeguards to private queue and case screens. Clear them on revoked access. |
| Directory | Admin and Health Office create drafts from listings, verify, publish or withdraw clinics and view reports. | Separate evidence of accreditation from readiness for intake. Current publish sends `p_accepting=false`. |
| Access | Admin manages an existing confirmed work account for a published ABTC. | Verify any delegation decision against server grants. No client-only role changes. |
| Staff | Assigned staff update public phone and report supply. | Add reviewed hours editing. Show last confirmed details on conflict. |
| Content | SQL supports revisions. The demo has editing controls. | Build authenticated guide and observation tip editing in the portal. |
| Queue | SQL supports cases and transitions. The demo simulates intake. | Build a restricted list and detail view, then add arrival and versioned events. |

Keep transport and error mapping in `client.js`. Let the UI present server-confirmed state and accessible feedback. Add feature-specific modules when new content or queue screens outgrow the existing panels. Do not import demo state, invent REST endpoints or infer permissions from hidden controls. Use the [web contract](../API.md#web-contracts).
