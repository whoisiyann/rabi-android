# Android verification

Use the [build and test commands](../TESTING.md#choose-the-smallest-relevant-check) from the Android root. Match a task to its existing [test classes](../project-memory/project/task-file-map.md) and add coverage for new behavior. The scenarios below are expected results, including work still planned.

## Reproduce a user journey

1. **Setup.** Clear only a disposable test install. Start offline, deny location and open First aid before the tour. Return, skip and continue without a town. In a second run, restore the network or inject a town list, select manually without GPS and try both shortcuts. Reopen after completing setup. Check that Back never loops through onboarding.
2. **Help.** Compare the same entry in debug and release. Test a correction and an unknown answer. Rotate while the timer is active, stop it and open Centers. Keep the care exit available. Use the [clinical checklist](../CLINICAL_SAFETY.md) for copy.
3. **Locator.** Feed a second page, empty result, bad cursor, missing pin and expired supply report. Switch map/list after filtering. Deny location mid-route, simulate a missing dialer and return from details. Verify the same filters and no continuing location updates.
4. **Submission.** Use synthetic self and guardian cases. Decline AI, change a fact and switch clinic after consent. Interrupt a send after server acceptance. Restore the owner session and check for one dated receipt, never a second registration.
5. **Receipt.** Refresh after a position-only change, midnight rollover, arrival and closure. Revoke the session. Check that an unrelated user sees no prior receipt.
6. **Ask.** Test general and possible-exposure questions, invalid sources, offline, Back and discard. Capture outbound requests with a fake. Patient variants must make zero Gemini calls and zero incident writes. Test prompt injection, malformed output, 429 and timeout only against a fake developer service.

## Evidence

For UI changes, check English and Filipino, both themes, a small screen, large text, keyboard, rotation, accessible labels and screen-reader order. Include a sanitized screenshot or a precise description of what was observed. For sensitive screens inspect logs, Recents and restore behavior using synthetic markers. Document missing devices or approval separately.
