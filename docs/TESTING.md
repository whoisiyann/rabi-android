# Verification checklist

Use these procedures to collect evidence. Record commit, variant, environment, exact command, pass/fail/skip, remaining risks and reviewer. Use synthetic inputs. Never report a build as a test run.

## Choose the smallest relevant check

Run Android and database commands in PowerShell from the Rabi root. Check the [Android prerequisites](../README.md#run-android) first. Browser tests use the separate site checkout.

| Change | Command or evidence |
| --- | --- |
| Documentation | Check relative paths, case, anchors and claims against source. Review `git status --short -uall`, `git diff` and `git diff --check`. |
| Resources and UI | `.\gradlew.bat :app:assembleDebug` plus affected UI cases |
| Logic | `.\gradlew.bat :app:testDebugUnitTest` plus debug build |
| Cross-cutting | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` |
| Variant boundary | Also run `.\gradlew.bat :app:assembleRelease`. Inspect merged manifest and release behavior. |
| Device | `.\gradlew.bat :app:connectedDebugAndroidTest` on an isolated emulator or test device only |
| Portal | Run the [browser and role checks](web/TESTING.md) in the site checkout. |
| Database | Run `supabase test db` against an isolated, migrated local stack. Run `node database/generate-erd.mjs --check` for diagram drift. |

Use [unit tests](../app/src/test/), [debug tests](../app/src/testDebug/) and [instrumentation](../app/src/androidTest/) as appropriate. Inject fake sources, clocks and coroutine dispatchers. Isolate fixtures. Wait on state instead of fixed delays. Live Supabase, street, GPS, dialer and route checks require separate opt-in. Never call a real clinic during automation.

## Acceptance matrix

Use the [Android journeys](mobile/TESTING.md) or [portal cases](web/TESTING.md) for client checks. Use this matrix when a change crosses clients. These targets include future behavior.

| Change | Producer check | Consumer check | Failure check |
| --- | --- | --- | --- |
| Directory | Verify and publish a synthetic clinic, then change phone or hours as assigned staff. | Read the public result and confirm list and details agree after refresh. | A different clinic cannot edit it. Missing data must stay unknown. |
| Guide | Save a reviewed test revision in one language and publish it in isolation. | Read the intended language, then withdraw and reload. | Draft or withdrawn copy must never displace safe local help. |
| Registration | Submit a confirmed synthetic case and interrupt the response. | Recover the owner receipt. Assigned staff see only one incoming case. | Changed data under the same key conflicts. A second session cannot recover the case. |
| Queue | Two sessions attempt the same version. Advance the accepted case and refresh. | Check the patient label, position and clinic date. | Reject stale events. Never imply treatment or tell someone to wait. |

## Handoff record

For each case capture the requirement and task, client revision, build or browser, latest migration, synthetic precondition, action, expected result, actual result and evidence. Record any blocked path with its reason. Keep sensitive fields out of logs and attachments.

[Historical results](archive/docs/Testing.md) apply only to their recorded runs.
