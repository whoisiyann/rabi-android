> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Test plan and acceptance evidence

> Screenshot links open local review files. The images are outside the Git repository.

## Sourced Centers and routes

### Vector map and clinic stock · R04

31 December 2026 · The restored screen palettes passed the debug builds and 111 JVM tests. Lint found 35 warnings and no errors. The compiled app uses #F9FAFC and #0E0E0E for screens, independent of the two map themes. See the [emulator captures](reference/locator/README.md). The hosted run found 75 public listings and 30 pins. Other runs covered positioning after enabling GPS in Settings, loss of connectivity, pin and filter restoration, English and Filipino. The compact onboarding flow passed twice after a timing failure leaving the keyboard. No physical device was used.

- Run `manualBrowsingAndLocationRetry` with foreground location denied or providers off. Check the Map, Nearest, Open now and recenter prompts, manual exit and pinned clinic preview.
- Run `badgeFollowsVerifiedStockAndButtonsStayBalanced` and `lastActionClearsNavigation` for the list and preview. Public listings have no live inventory. Check the unknown state independently of hours, accreditation and location.
- Use `liveOsmTilesAndSelectionSurviveDisconnect` with `-e liveOsm true` for the vector source and regional fallback. Check both palettes and both languages. Confirm physical compass accuracy on a phone.

### Earlier directory checks

**31 December 2026** · R04 · [Current screenshots and comparisons](reference/locator/README.md) · [Data coverage](CENTERS_DATA.md)

- Gradle passed `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (108 tests, no failures or skips) and `lintDebug` (zero errors, 34 warnings). The JVM cases cover heading wraparound, selected cluster position and label placement.
- Across separate Pixel 8 emulator runs, the 48 default Centers cases included two state restoration failures corrected and rerun. Additional runs exercised both hosted reads, three live OSM cases, disabled device location, nearest sorting and routing. The final seven-case map regression run passed, including the corrected two-clinic chooser, map filters, Back, the hosted count and missing fields. Separate route runs passed disabled, denied, approximate and simulated offline location recovery. A live route request initially failed. A later run passed with a road line, steps, follow, a changed estimate after moving off route and end.
- Local PostgreSQL 17 with Supabase role and Auth stubs passed 51 database assertions. Replaying a generated preview produced zero changes. A scoped pre-change backup includes the full public directory and reviewed CSV. The CLI dry run showed one new migration. The hosted public RPC matched all 75 records across two pages after deployment, including 30 coordinates, with zero eligible for intake.
- Use an isolated test emulator. For the public directory cases use `-e liveSupabase true -e expectedCount 75 -e expectedPins 30`. Add `-e streets true` to wait for street rendering. Enable `-e captureCenters true` for the screenshot review. The remaining non-network tests use synthetic local data.
- For `mockPositionSortsAndRecenters` and `mockLocationRouteAndClear`, grant location to the emulator app and use a simulated Pangasinan position, `-e mockLocation road -e reroute true -e testHeading true`. Only the heading example overrides the compass. The reroute check moves the test position away from the road and waits for a changed estimate. External dial and navigation intents are intercepted. No person was called.
- The phone compass, actual clinic entrance and real driving conditions still require field checks. OpenStreetMap imagery and OSRM routes rely on network service. The province outline remains available while tiles load. A failed route can be retried or opened externally.
- Reviewed English light and dark plus Filipino light at 402 dp and Filipino dark at 320 dp with 130% font size. Both hosted browsing and address consent passed in each variant across the test runs. In the compact map (local `docs/reference/locator/fil-compact/streets.png`) long labels shorten to two lines. The full name remains available from the pin. In the compact search (local `docs/reference/locator/fil-compact/empty.png`), Gboard displayed its own font-size notice. The search content can scroll and the bottom action stays above the keyboard.

### Earlier snapshot

**30 December 2026** · R04 · B1–B3. The [directory report](CENTERS_DATA.md) documents evidence, omissions, expiry dates and calls still needed. The [CLI guide](SUPABASE_CLI.md) describes how to check future migrations.

- A standalone PostgreSQL 17 instance with local Supabase role and Auth stubs ran all migrations. The access, directory and relationship pgTAP suites passed 20, 20 and 10 assertions. Reapplying a preview generated from the final CSV affected zero rows. The full Docker Auth and REST fixture suite was unavailable.
- Private backups were checked before the two deployments. The hosted migration history matched all three new versions with zero migrations pending. The public RPC matched both pages against the reviewed CSV, including missing values, sources and dates. It returned 75 listed records and no eligible ones. All 28 coordinates fell inside the province boundary. This check cannot confirm a clinic entrance or current availability.
- The prior snapshot used 75 listings and 28 pins. Use the current counts above for `publicDirectory` and `hostedCentersShowSourcesAndPins`.
- The `mockLocationRouteAndClear` test accepts `-e mockLocation road`, `denied`, `off`, `approximate` or `offline`. Set the matching Android permission and provider state before each run. Use a simulated position in Pangasinan. The road case contacts OSRM and uses MapLibre tiles. Offline mode simulates unavailable connectivity in the screen. Other clinic and address fixtures are synthetic. External call and Maps intents are intercepted.
- The final Gradle run passed `assembleDebug`, `assembleDebugAndroidTest`, `compileReleaseKotlin`, `testDebugUnitTest` (103 passed, 0 skipped) and `lintDebug` (0 errors, 33 warnings). The regression suite includes a location reading received during a directory refresh. A refresh cannot start a second identical request.
- The final Pixel 8 API 37 run passed 16 selected Centers cases including the corrected empty-map action above the navigation bar, grouping, pin selection, restoration, offline, dialer and both hosted checks. The hosted list (local `docs/reference/center-routes/en-light-hosted.png`) showed 75 listings with 28 pins. An address search opened the Alcala card (local `docs/reference/center-routes/en-light-hosted-pin.png`). A separate Filipino dark run repeated live routing and Clear route on the final APK. The other theme and permission captures below were made during development.
- Live OSRM routing and Clear route passed with a mock location in Pangasinan. Screenshots cover English light (local `docs/reference/center-routes/en-light-location-road.png`), English dark (local `docs/reference/center-routes/en-dark-location-road.png`), Filipino light (local `docs/reference/center-routes/fil-light-location-road.png`) and Filipino dark (local `docs/reference/center-routes/fil-dark-location-road.png`). The route used a synthetic destination. Moving off route was tested with simulated points in the JVM suite.
- Passed approximate access (local `docs/reference/center-routes/en-light-location-approximate.png`), denied access (local `docs/reference/center-routes/fil-dark-location-denied.png`), disabled location (local `docs/reference/center-routes/en-dark-location-off.png`) and offline (local `docs/reference/center-routes/fil-light-location-offline.png`). For the offline run the emulator was also in airplane mode without an active default network. At 320 × 635 dp with 1.3× text in Filipino dark mode, the search sheet, abbreviations and directions notice (local `docs/reference/center-routes/fil-compact-share-notice.png`) passed.
- No physical phone, patient data, actual phone call or live referral was used. Road tests do not validate real-world driving safety. Confirm the destination gate with the clinic.

## Run from the Android project root

```powershell
# Quick feedback
.\gradlew.bat :app:testDebugUnitTest

# Before handing off a change
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug

# Only with a dedicated test emulator or authorized test device
.\gradlew.bat :app:connectedDebugAndroidTest
```

Read `app/build/reports/tests/testDebugUnitTest/index.html`, `app/build/reports/lint-results-debug.html` and, when available, `app/build/reports/androidTests/connected/`. Do not count a skipped test or a Figma transition as a device pass. Use a clean test profile and synthetic values. No live clinic calls, real patient records or real referrals.

**Template baseline** · The debug build succeeded. One generated JVM example test passed. Lint returned zero errors and four warnings, two dependency notices for Core KTX and Activity KTX and two unused color resources named black and white. No device, integration or product behavior was tested in that baseline. Do not suppress lint to match this count.


## Gradle JDK regression · 2026-12-28

Run `.\gradlew.bat :app:assembleDebug` twice without a Java override. With unchanged inputs, the second build should reuse the configuration cache. Keep the VS Code Java extension active when reproducing the original issue. The compiler needs a full JDK with `jlink`.

The original build reused a Java 25 daemon from the VS Code extension and failed in `JdkImageTransform`. Requesting Java 21 for the daemon fixed the wrapper build. A Gradle Tooling API test with an explicitly supplied VS Code Java home still reproduced the failure. After selecting the Java 21 toolchain in the app module, this test passed, including a run with `--rerun-tasks`. Both Java and Kotlin compiled with the installed JetBrains JDK 21. The generated Java and Kotlin class files retained major version 55 (Java 11).

## Phase 1 setup verification · 2026-12-26

Gradle ran offline with Android Studio JBR 25. The project has no `:app:testReleaseUnitTest` task. The following tasks passed.

- `:app:assembleDebug` and `:app:compileReleaseKotlin`
- `:app:testDebugUnitTest` with 11 passes, 0 skipped and 0 failed
- `:app:compileDebugAndroidTestKotlin` for the launcher and Android Studio sample tests
- `:app:lintDebug` with zero errors, 11 unused design resources and two dependency warnings

| Suite | Tests | Coverage |
| --- | ---: | --- |
| ExampleUnitTest | 1 | Android Studio template |
| RemoteTownRepositoryTest | 4 | ID preservation, display-name mapping, duplicate IDs and blank fields |
| TownDirectoryViewModelTest | 4 | Loading, query changes, clearing, empty directory, offline retry and duplicate taps |
| TownDirectoryFactoryTest | 2 | Synthetic repository substitution and debug scenarios |

The compiled debug classes contain FakeTownRepository. The release Kotlin output excludes it. MainActivity uses View Binding with the unchanged template layout. Device execution, visual parity, live endpoints, release packaging and signing remain untested.

## A01 splash verification

On 2026-12-26, `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (11 passed), `compileReleaseKotlin`, `processReleaseResources` and `lintDebug` passed. Lint had 58 unused resources and two dependency notices. No release APK was signed.

The API 37 emulator ran AndroidJUnitRunner through adb. All three tests passed in both runs. Compared the day (local `docs/reference/splash_light.png`) and night (local `docs/reference/splash_dark.png`) screenshots against the 402 × 874 frames. Checked English and Filipino, theme changes, recreation, tap, Back, 320 × 568 dp, landscape and 1.5× font scale. A01 has no text input or network dependency. The subsequent onboarding run covers the handoff.

## Onboarding verification · R01 · 2026-12-26

Gradle ran offline with the bundled Android Studio JBR. `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:testDebugUnitTest`, `:app:compileReleaseKotlin`, `:app:processReleaseResources` and `:app:lintDebug` passed. All 13 JVM tests passed. Two onboarding tests cover stale timeouts, restoration and step boundaries. Lint reported 0 errors and 36 warnings (31 unused resources, 2 dependency updates, 2 potential overdraw findings and 1 nested weight). The runtime symbol lists include the four wash instruction and preview strings only in debug. No location permission is present in the merged app manifests.

AndroidJUnitRunner ran through adb on an isolated API 37 emulator in airplane mode. After an emulator System UI dialog blocked the first two taps in a rerun, focus was restored. All five tests passed in English light, English dark and Filipino dark mode. The original suite covered automatic entry, Skip from two places, the four steps, Back, help and return, queue dialog dismissal, recreation and inactive B01 actions. Manual checks covered the splash tap, switching language and theme, persistence on cold launch, keyboard Tab and Enter, 320 × 568 dp at 1.5× text and rotation. The tour moves its actions into a side column in landscape.

Meet Rabi (local `docs/reference/onboarding/tapmeet.png`) · Welcome (local `docs/reference/onboarding/welcome.png`) · Dark mode (local `docs/reference/onboarding/dark.png`) · Filipino (local `docs/reference/onboarding/fil.png`) · Tour (local `docs/reference/onboarding/check.png`) · Quick actions (local `docs/reference/onboarding/quick.png`) · B01 (local `docs/reference/onboarding/location.png`) · Landscape (local `docs/reference/onboarding/landscape.png`)

Android resolved handlers for the WHO and Google Maps links offline. No clinical approval, physical device run, live API, external web content, location or Home flow, release packaging or signing was part of this check.

## A02 tap-only verification

After the timing change, the debug APK, test APK, release Kotlin and resource checks passed. All 13 unit tests and 6 API 37 device tests passed. Lint had 0 errors and 36 warnings. The new test waits past the old timeout, opens First aid, returns and recreates the Activity before tapping the wordmark. The tour tests tap the blank area and the hint. Manual checks covered tapping the mascot, keyboard navigation, both languages and themes, and 1.5× text at 320 × 568 dp.

Light (local `docs/reference/onboarding/tapmeet.png`) · Dark (local `docs/reference/onboarding/meet_dark.png`)

## Welcome language switching

A fresh API 37 install retained the same focused window on all four changes between English and Filipino in light and dark mode. AndroidJUnitRunner passed 7 tests including the Welcome view identity check. All 13 JVM tests passed. Debug and test APK builds, release Kotlin compilation, release resource processing and debug lint passed with 36 existing warnings.

## A08 and C01 landing verification

Offline Gradle checks passed with the Android Studio JBR. Ran `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:testDebugUnitTest`, `:app:compileReleaseKotlin`, `:app:processReleaseResources` and `:app:lintDebug`. All 14 JVM tests passed. Lint found 0 errors and 27 warnings (18 unused resources, 5 potential overdraw findings, 2 nested weights and 2 dependency updates). English and Filipino resource keys match for A08 and C01.

AndroidJUnitRunner passed 9 tests on an offline API 37 emulator before the last compact toolbar padding adjustment. After that XML change, Gradle checks passed again and the updated APK retained completion after installation. Covered Skip and Finish to B01, Continue to A08, language selection, tour replay, First aid, activity recreation and returning to Home after completion. Repeated the launch after a force-stop. Checked light and dark screens at 402 × 874 dp and compact Filipino text at 320 × 568 dp with 1.5× font scale. API 26, physical devices, live location, Supabase, clinical review and signed builds remain pending.

A08 (local `docs/reference/onboarding/a8day.png`) · A08 Filipino (local `docs/reference/onboarding/a8dark.png`) · C01 (local `docs/reference/onboarding/homeday.png`) · Relaunch (local `docs/reference/onboarding/homereopen.png`) · Dark (local `docs/reference/onboarding/homenight.png`) · Filipino (local `docs/reference/onboarding/homefil.png`) · Compact (local `docs/reference/onboarding/homesmall.png`) · Scrolled (local `docs/reference/onboarding/homescroll.png`)

## Supabase public towns · R01 and R04

The linked project had zero public tables. The dry run listed only the towns migration. Postgres confirmed RLS and no table writes for anon or authenticated. A publishable-key request returned no matching row when the synthetic record was unpublished, one matching record after publication, and none after removal. The internal publication flag returned HTTP 401 on all three checks. AndroidJUnitRunner independently passed the same three repository reads on a dedicated API 37 emulator. The SQL setup and cleanup used the CLI. The APK performs reads only. No real directory data was supplied.

Gradle passed `:app:assembleDebug`, `:app:assembleDebugAndroidTest`, `:app:testDebugUnitTest` (16 passed), `:app:compileReleaseKotlin`, `:app:processReleaseResources` and `:app:lintDebug` (0 errors, 32 warnings). All 9 existing device tests passed in airplane mode after live checks. [Local setup and opt-in test](SUPABASE.md). Town picker, GPS, physical-device testing, signed release and patient services are pending.

## B01–B04 location checks

The reviewed Supabase migration inserted 48 PSGC IDs and town labels. A subsequent read with the publishable client matched the PSA list and Figma order. Offline Gradle checks passed for assembleDebug, assembleDebugAndroidTest, testDebugUnitTest (22 passed), compileReleaseKotlin, processReleaseResources and lintDebug (0 errors, 30 warnings). XML, translation keys, merged location permissions and git diff whitespace checks passed.

On a temporary API 37 device, two existing tests initially lost focus to a system dialog. The full offline rerun passed 10 of 10. Manual checks covered permission explanation, Android approximate access, a missing fix, a simulated fused Dagupan point, denial, prefix search, no results, Clear, selection, relaunch and Filipino dark mode, clearing the saved town, offline retry and 320 dp width with 1.5× text. Android owns the permission prompt and keyboard. The physical-device location path and API 26 remain untested.

B01 (local `docs/reference/location/locstart.png`) · B02 (local `docs/reference/location/locconsent.png`) · System prompt (local `docs/reference/location/locnative.png`) · Synthetic result (local `docs/reference/location/locfused.png`) · B03 (local `docs/reference/location/loctowns.png`) · B04 (local `docs/reference/location/locsan.png`) · Offline (local `docs/reference/location/locoffline.png`) · No match (local `docs/reference/location/locnone.png`) · Filipino (local `docs/reference/location/locdarksearch.png`) · Home after relaunch (local `docs/reference/location/locrestart.png`)

## C01 responsive toolbar and floating navigation

The debug APK, test APK, release Kotlin compilation, release resource processing and 22 JVM tests passed. Debug lint found 0 errors and 26 warnings. Both HomeLayoutTest cases passed on an isolated API 37 emulator at normal and 2× text. They check whether the town control fits the label, toolbar actions stay in place and the last card scrolls clear of the floating navigation.

Checked English, Filipino, light and dark mode, 402 and 320 dp widths, keyboard activation, Back, offline picker feedback and clearing the selected town. The test emulator briefly showed launcher and System UI dialogs during boot. Screenshots were captured with Home in focus. No live directory requests, physical device checks or pre-Android 12 rendering checks were part of this change.

Light (local `docs/reference/home/light.png`) · Dark (local `docs/reference/home/dark.png`) · Filipino at 1.5× (local `docs/reference/home/compact.png`) · End of scroll (local `docs/reference/home/scrolled.png`)

### C01 lower bar position

All 22 JVM tests and three HomeLayoutTest cases passed. The debug and test APK builds, release Kotlin compilation and release resource processing passed. Debug lint reported 0 errors and 24 warnings. On API 37 the emulator reserved 24 dp below the 56 dp controls. The layout test also checked simulated bottom insets of 0, 16 and 48 dp. Keyboard activation and Back worked with the offline picker. At 320 dp with 1.5× Filipino text the final card scrolled above the bar. The owner's physical phone was not tested.

Light (local `docs/reference/home/lowered-light.png`) · Dark (local `docs/reference/home/lowered-dark.png`) · Compact Filipino (local `docs/reference/home/lowered-end.png`)

### C04 quick actions

Use the Home plus button with the device offline. Check the close control over the plus, outside tap and system Back. Keep the menu open through a theme change. Open Emergency help and verify the 911 information without launching the dialer. Start the wash timer and return after backgrounding. Check that it deducts the elapsed time, then stop it. The unit test checks the 15-minute boundary using a synthetic clock.

Open Ask Rabi, choose a sample prompt and check that the keyboard leaves the composer accessible. Edit the draft, try sending it, return from First aid, and leave with Back. Expect an unsent notice and no external chat request. Use only synthetic prompts.

Captured on an offline API 37 emulator at 402 dp and at 320 dp with Filipino and 1.5× text. The timer showed 14:58 before switching apps and 14:44 after returning in the other theme. All 25 JVM tests, both Quick actions UI tests and the three Home layout tests passed. Debug and test APK builds, release Kotlin compilation and release resource processing passed. Debug lint reported 0 errors and 22 warnings. Physical device and live chat verification remain open.

Light (local `docs/reference/home/quick-light.png`) · Dark (local `docs/reference/home/quick-dark.png`) · Compact Filipino (local `docs/reference/home/quick-compact.png`) · Emergency (local `docs/reference/home/quick-emergency.png`) · Timer (local `docs/reference/home/quick-timer.png`) · Restored timer (local `docs/reference/home/quick-restored.png`) · Ask Rabi (local `docs/reference/home/quick-ask.png`) · Prompts (local `docs/reference/home/quick-prompts.png`) · Keyboard (local `docs/reference/home/quick-keyboard.png`)

## C02 Guide

**C02 vector artwork** · The Guide now uses the existing `rabi_first_aid_kit.xml` directly. Android Studio's vector preview rendered the 64, 80 and 96 dp sizes at 2× density. The rebuilt debug APK links the Guide image to the compiled vector and omits the former PNG and bitmap wrapper. The screenshots and device tests below predate the asset switch.

**2026-12-28 · R01 and R03** · Offline debug and instrumentation APK assembly, release Kotlin compilation, release resource processing and debug lint passed. All 26 JVM tests passed, including direct entry into the wash panel and restoration of its countdown. Lint reported 0 errors and 24 warnings. The Guide background has a possible overdraw warning because the Activity supplies a different paper color.

The read-only Pixel 8 API 37 emulator initially timed out during startup. Once the system settled, all six selected Android tests passed on both the initial and final builds. The two Guide tests cover selected tabs, reselect, recreation, both Home exits, unavailable content, Quick actions and optional timer start, restoration and dismissal. The three Home layout tests and the existing Quick actions timer test also passed. No network was needed. API 26, physical device, TalkBack, clinical review, detailed care flows and live content remain unverified.

English light (local `docs/reference/guide/en-light.png`) · English dark (local `docs/reference/guide/en-dark.png`) · Filipino light (local `docs/reference/guide/fil-light.png`) · Filipino dark (local `docs/reference/guide/fil-dark.png`) · 320 dp Filipino, 1.5× text (local `docs/reference/guide/fil-compact.png`) · End of list (local `docs/reference/guide/fil-compact-end.png`)

## F01–F04 Wound care

**2026-12-28 · R03** · Check the offline debug route from Home → Guide → Wound-washing guide. Start the countdown directly, recreate the activity and stop it. Continue without restarting the timer. Back from each page returns to the previous page, then Guide. Check the four reported durations, change the answer, rotate and leave the guide. The report remains in memory for this visit. Restarting the process must not restore a medical answer.

Offline Gradle passed `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (28 passed, 0 skipped), `compileReleaseKotlin`, `processReleaseResources` and `lintDebug` (0 errors, 24 warnings). Two warnings concern the preview layout, a possible background overdraw and a weighted review notice with a natural minimum height. Checked the debug APK and linked release resources. The clinical strings and step layouts are confined to debug. Release retains First aid and the optional timer.

All seven selected AndroidJUnitRunner tests passed on an isolated Pixel 8 API 37 emulator in airplane mode. The two wound tests cover countdown start, recreation, stop, continuing without the timer, reversible navigation, all four responses, selection changes and recreation. The other tests cover Guide, Quick actions and three Home layout checks. The view model tests cover step boundaries and dropping the response on reconstruction.

Compared all 16 screens with the Figma references. The first run exposed a stretched F04 banner. After constraining its background to the shared portrait and speech bubble, the fourth answer fits on the reference screen. The device test checks this. Verified scrolling in Filipino at 320 × 568 dp and 1.5× text, Tab and Enter from F01 to F02, and the public Maps search handoff in airplane mode. Leaving Maps returned to F02.

H04 and the in-app directory are pending. Choosing a duration updates this visit only. No individual health data is passed to Maps. Clinical approval, TalkBack, API 26, physical devices, live map results and signed release testing remain open.

| 402 × 874 dp | Wash | Antiseptic | Dressing | Report |
| --- | --- | --- | --- | --- |
| English light | F01 (local `docs/reference/wound-care/f01-en-light.png`) | F02 (local `docs/reference/wound-care/f02-en-light.png`) | F03 (local `docs/reference/wound-care/f03-en-light.png`) | F04 (local `docs/reference/wound-care/f04-en-light.png`) |
| English dark | F01 (local `docs/reference/wound-care/f01-en-dark.png`) | F02 (local `docs/reference/wound-care/f02-en-dark.png`) | F03 (local `docs/reference/wound-care/f03-en-dark.png`) | F04 (local `docs/reference/wound-care/f04-en-dark.png`) |
| Filipino light | F01 (local `docs/reference/wound-care/f01-fil-light.png`) | F02 (local `docs/reference/wound-care/f02-fil-light.png`) | F03 (local `docs/reference/wound-care/f03-fil-light.png`) | F04 (local `docs/reference/wound-care/f04-fil-light.png`) |
| Filipino dark | F01 (local `docs/reference/wound-care/f01-fil-dark.png`) | F02 (local `docs/reference/wound-care/f02-fil-dark.png`) | F03 (local `docs/reference/wound-care/f03-fil-dark.png`) | F04 (local `docs/reference/wound-care/f04-fil-dark.png`) |

Timer (local `docs/reference/wound-care/timer.png`) · Selected response (local `docs/reference/wound-care/f04-selected.png`) · 320 dp Filipino at 1.5× (local `docs/reference/wound-care/f01-compact.png`) · Scrolled (local `docs/reference/wound-care/f01-compact-end.png`) · Compact dressing step (local `docs/reference/wound-care/f03-compact.png`) · Compact report (local `docs/reference/wound-care/f04-compact.png`) · Last response (local `docs/reference/wound-care/f04-compact-end.png`)

## G01–G04 Wash timer

Offline Gradle passed `assembleDebug`, `assembleDebugAndroidTest`, `testDebugUnitTest` (31 passed with none skipped), `compileReleaseKotlin`, `processReleaseResources` and `lintDebug` (0 errors and 24 warnings). All translatable timer keys match across English and Filipino. The app uses the existing care message in release and the shorter G04 copy in debug.

**2026-12-28 · R03** · From Home or Guide, open **+ → Wash timer**. Verify the display starts at `15:00`, advances to `14:59` and keeps both digits in each field. Leave the app briefly and come back. The remaining time should account for time away. Stop or use Back to leave. F01 starts the timer directly. Recreate the activity while counting and after completion. Close G04, then check the guide’s F04 initial state. It should have no selected duration.

The JVM tests use a virtual clock for all 900 ticks, a fractional second on return, clock reset, missing deadline and double start. The device test injects a start one interval in the past to reach G04 without changing the system clock. The screenshot pass uses a real countdown with a brief trip to the background. No continuous 15-minute device run was performed.

**Display correction** · The owner requested the original minutes and seconds format. After an emulator startup timeout, the F01 regression test reproduced the raw `900` display and passed with the shared `MM:SS` format. The updated G02 and G03 captures cover English and Filipino in both themes and Filipino at 320 dp with 1.5× text. The accessibility check compares the minutes and seconds in the view description with the visible values.

| 402 × 874 dp | G01 Start | G02 Countdown | G03 After resuming | G04 Elapsed |
| --- | --- | --- | --- | --- |
| English light | G01 (local `docs/reference/wash-timer/g01-en-light.png`) | G02 (local `docs/reference/wash-timer/g02-en-light.png`) | G03 (local `docs/reference/wash-timer/g03-en-light.png`) | G04 (local `docs/reference/wash-timer/g04-en-light.png`) |
| Filipino light | G01 (local `docs/reference/wash-timer/g01-fil-light.png`) | G02 (local `docs/reference/wash-timer/g02-fil-light.png`) | G03 (local `docs/reference/wash-timer/g03-fil-light.png`) | G04 (local `docs/reference/wash-timer/g04-fil-light.png`) |
| English dark | G01 (local `docs/reference/wash-timer/g01-en-dark.png`) | G02 (local `docs/reference/wash-timer/g02-en-dark.png`) | G03 (local `docs/reference/wash-timer/g03-en-dark.png`) | G04 (local `docs/reference/wash-timer/g04-en-dark.png`) |
| Filipino dark | G01 (local `docs/reference/wash-timer/g01-fil-dark.png`) | G02 (local `docs/reference/wash-timer/g02-fil-dark.png`) | G03 (local `docs/reference/wash-timer/g03-fil-dark.png`) | G04 (local `docs/reference/wash-timer/g04-fil-dark.png`) |

The five selected AndroidJUnitRunner tests passed in airplane mode on the read-only Pixel 8 API 37 emulator. They cover Quick actions, Guide restoration, direct F01 entry, completion, Back, skipping and editing F04. An initial run was blocked by Pixel Launcher and System UI dialogs. Reruns passed once focus returned to Rabi. Android keeps the caller under the scrim. At 402 dp the measured card, icon tile and button sizes matched all 16 references. See [design and copy decisions](DESIGN_SYSTEM.md#g01g04-wash-timer).

At 320 × 568 dp with 1.5× Filipino text, the first layout cut off part of Start. Width-first measurement and compact spacing now show the whole button. The rerun of the Quick actions test passed with explicit full-visibility checks for Start and Stop. Return is checked on the selected Home tab because the queue card is below the fold. The existing Home town label wraps behind the overlay at this font size.

Compact start (local `docs/reference/wash-timer/g01-fil-compact.png`) · Compact countdown (local `docs/reference/wash-timer/g02-fil-compact.png`) · Compact return (local `docs/reference/wash-timer/g03-fil-compact.png`)

Clinical review, TalkBack, physical device and API 26 checks remain open.

## M.01 Health Office posts

**2026-12-28 · R03** · The debug app and instrumented test APK built. Release Kotlin compilation and release resource processing passed. All 38 JVM tests passed. Debug lint reported 0 errors and 25 warnings. The new warning is possible overdraw from the feed’s background on the activity’s paper color.

On a read-only Pixel 8 API 37 emulator, the public Android client read `list_posts` and `list_guides` in English and Filipino. The existing town repository also passed. An independent HTTP check returned 200 with zero releases in all four responses. No rows were inserted or changed. A cold-boot startup timeout cleared after the emulator finished starting.

The two offline instrumentation cases passed in each language and theme. They cover the Home preview, Guide entry, linked guide, quick menu, both exits to Guide, Home tab, retry, empty feed and opening first aid. The populated feed and guide use test-only nonclinical records. The 320dp wide, 150% font test also passed for Home, feed and reader. JVM coverage includes a shrinking page, restoring the loaded range, preserving myth and fact roles, mixed invalid releases, missing guides, expiry, cancellation and retries.

EN light (local `docs/reference/posts/posts-en-light.png`) · EN dark (local `docs/reference/posts/posts-en-dark.png`) · FIL light (local `docs/reference/posts/posts-fil-light.png`) · FIL dark (local `docs/reference/posts/posts-fil-dark.png`) · Large text (local `docs/reference/posts/posts-compact.png`) · Empty (local `docs/reference/posts/empty-fil-light.png`) · Offline (local `docs/reference/posts/offline-en-dark.png`)

To repeat the read-only probe on a dedicated emulator with both APKs installed, use `adb -s emulator-5574 shell am instrument -w -e class com.rabicheck.app.PostsTest -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner`. Omit the live flag for fixture-only checks. After reviewed releases become available, check the published titles, source browser round trip and linked guide on the hosted feed.

## M.02 and M.03 guide readers

**2026-12-28 · R03** · The following captures use an explicit preview in the debug build on a read-only Pixel 8 API 37 emulator. Both readers show a review label, preserve Back and expose a first-aid alternative to the pending checker. The published guide path uses synthetic nonclinical fixtures in the Android tests. Matching posts pass an exact ID. Opening a guide on the second page and going Back now revalidates the loaded range and restores the source post.

| Screen | English light | Filipino light | English dark | Filipino dark | 320dp Filipino at 150% |
| --- | --- | --- | --- | --- | --- |
| M.02 | Advice (local `docs/reference/guide-topics/advice-en-light.png`) | Gawin (local `docs/reference/guide-topics/advice-fil-light.png`) | Advice (local `docs/reference/guide-topics/advice-en-dark.png`) | Gawin (local `docs/reference/guide-topics/advice-fil-dark.png`) | Top (local `docs/reference/guide-topics/advice-compact.png`) · End (local `docs/reference/guide-topics/advice-end-compact.png`) |
| M.03 | Myths (local `docs/reference/guide-topics/myths-en-light.png`) | Mito (local `docs/reference/guide-topics/myths-fil-light.png`) | Myths (local `docs/reference/guide-topics/myths-en-dark.png`) | Mito (local `docs/reference/guide-topics/myths-fil-dark.png`) | Top (local `docs/reference/guide-topics/myths-compact.png`) · End (local `docs/reference/guide-topics/myths-end-compact.png`) |

Both buttons were fully visible after scrolling in the compact test. The existing First aid page places its timer below the fold at that size, so the test scrolls it into view. Empty and offline responses, retry, preview, recreation, source card restoration and exact topic matching are covered. The Figma canvas was reviewed in a browser. Plugin inspection required renewed authentication. Pending checks include a populated public feed, actual browser and map handoffs, reviewer approval, TalkBack, API 26 and a physical device.

The API 37 offline suite before the last review fixes reported 26 tests with 24 passes and two opt-in live checks skipped. The final targeted run passed all nine checks with live reads enabled. It covered seven PostsTest cases, the public town list and Guide navigation. Back followed by retry restored a second-page post after a simulated connection failure. The public read tests covered the posts, wound care and town endpoints. Separate read-only requests to `list_posts` and `list_guides` for ADVICE and MYTHS returned HTTP 200 and empty arrays for both English and Filipino.

Final checks at `2603053` passed debug app and instrumentation APK assembly, all 44 JVM tests, release Kotlin compilation, release resource processing and lint. Debug reported 0 errors and 30 warnings. Release reported 0 errors and 24 warnings. The topic reader and feed use the design background over the activity surface, which lint flags for potential overdraw. AAPT2 showed English and Filipino sample text in the debug APK and three empty preview arrays in the linked release resources. No signed release was built.

Regression tests cover periodic revalidation while visible, withdrawal without an expiry, expiration during a slow refresh and an incomplete first release. Standalone readers can select the next valid release. Linked readers require an exact ID.

## D01–D07 bite checker

**2026-12-28 · R02** · On a read-only API 37 Pixel 8 emulator, open Home → Start check or a Guide topic → Start bite checker. Choose dog or cat and a form of contact. Verify the saliva question stays on step two. Change the contact with Back and check that incompatible responses clear. Change the animal and return to a clean contact step. Verify first aid and the emergency information panel work without finishing. No call is made. Recreate the activity on a question and on the eyes, nose or mouth exit. Check again clears the draft. Close returns to the entry screen.

The following debug captures use synthetic taps and the [approved design](DESIGN_SYSTEM.md#d01d07-bite-checker). The Figma plugin required reauthentication, so the four rows were checked on the live design canvas in Chrome. Preview labels and non-classifying exits reflect pending review. The available source opens the WHO fact sheet. No automated exposure result is available.

**Overlay regression** · Home used to disappear on opening D01. The checker now slides over the dimmed source screen. From Home and both Guide topics, verify the original view stays attached. On step one, try system Back, close and a downward swipe. Reopen and confirm a fresh first question. On later steps, Back returns to the previous question. Returning from first aid or emergency information retains the draft. Verify scrolling to the last action with large text.

On the API 37 emulator the six English light checks at 402 × 874dp, the English dark question and exit flow, and all five Filipino dark checks at 320 × 640dp with 150% text passed. The English and compact columns below show the overlay. The standard Filipino columns predate this change.

| Screen | English light | Filipino light | English dark | Filipino dark | Filipino compact |
| --- | --- | --- | --- | --- | --- |
| D01 Animal | en-light (local `docs/reference/checker/d01-en-light.png`) | fil-light (local `docs/reference/checker/d01-fil-light.png`) | en-dark (local `docs/reference/checker/d01-en-dark.png`) | fil-dark (local `docs/reference/checker/d01-fil-dark.png`) | compact (local `docs/reference/checker/d01-compact.png`) |
| D02 Contact | en-light (local `docs/reference/checker/d02-en-light.png`) | fil-light (local `docs/reference/checker/d02-fil-light.png`) | en-dark (local `docs/reference/checker/d02-en-dark.png`) | fil-dark (local `docs/reference/checker/d02-fil-dark.png`) | compact (local `docs/reference/checker/d02-compact.png`) |
| D03 Saliva | en-light (local `docs/reference/checker/d03-en-light.png`) | fil-light (local `docs/reference/checker/d03-fil-light.png`) | en-dark (local `docs/reference/checker/d03-en-dark.png`) | fil-dark (local `docs/reference/checker/d03-fil-dark.png`) | compact (local `docs/reference/checker/d03-compact.png`) |
| D04 Minor scratch or nibble | en-light (local `docs/reference/checker/d04-en-light.png`) | fil-light (local `docs/reference/checker/d04-fil-light.png`) | en-dark (local `docs/reference/checker/d04-en-dark.png`) | fil-dark (local `docs/reference/checker/d04-fil-dark.png`) | compact (local `docs/reference/checker/d04-compact.png`) |
| D05 Broken skin | en-light (local `docs/reference/checker/d05-en-light.png`) | fil-light (local `docs/reference/checker/d05-fil-light.png`) | en-dark (local `docs/reference/checker/d05-en-dark.png`) | fil-dark (local `docs/reference/checker/d05-fil-dark.png`) | compact (local `docs/reference/checker/d05-compact.png`) |
| D06 Intact skin | en-light (local `docs/reference/checker/d06-en-light.png`) | fil-light (local `docs/reference/checker/d06-fil-light.png`) | en-dark (local `docs/reference/checker/d06-en-dark.png`) | fil-dark (local `docs/reference/checker/d06-fil-dark.png`) | compact (local `docs/reference/checker/d06-compact.png`) |
| D07 Uncertain contact | en-light (local `docs/reference/checker/d07-en-light.png`) | fil-light (local `docs/reference/checker/d07-fil-light.png`) | en-dark (local `docs/reference/checker/d07-en-dark.png`) | fil-dark (local `docs/reference/checker/d07-fil-dark.png`) | compact (local `docs/reference/checker/d07-compact.png`) |
| Eyes, nose or mouth | en-light (local `docs/reference/checker/eyes-en-light.png`) | fil-light (local `docs/reference/checker/eyes-fil-light.png`) | en-dark (local `docs/reference/checker/eyes-en-dark.png`) | fil-dark (local `docs/reference/checker/eyes-fil-dark.png`) | compact (local `docs/reference/checker/eyes-compact.png`) |
| Assessment | en-light (local `docs/reference/checker/assessment-en-light.png`) | fil-light (local `docs/reference/checker/assessment-fil-light.png`) | en-dark (local `docs/reference/checker/assessment-en-dark.png`) | fil-dark (local `docs/reference/checker/assessment-fil-dark.png`) | compact (local `docs/reference/checker/assessment-compact.png`) |
| Other animal | en-light (local `docs/reference/checker/other-en-light.png`) | fil-light (local `docs/reference/checker/other-fil-light.png`) | en-dark (local `docs/reference/checker/other-en-dark.png`) | fil-dark (local `docs/reference/checker/other-fil-dark.png`) | compact (local `docs/reference/checker/other-compact.png`) |

Run `adb -s emulator-5574 shell am instrument -w -e class com.rabicheck.app.CheckerTest com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner` on a dedicated emulator. Add `-e captureChecker true` before the runner to save synthetic screenshots to its debug cache.

At 320 × 640dp with 150% text, scroll to Emergency help (local `docs/reference/checker/emergency-end-compact.png`) and the center action (local `docs/reference/checker/assessment-end-compact.png`). Both scroll areas end above the system navigation bar. The Home entry test centers the button before tapping so the floating Guide tab does not intercept a compact-screen tap.

First aid in Filipino (local `docs/reference/checker/help-compact.png`) and English (local `docs/reference/checker/help-en-compact.png`) displays the full rinse message at 320dp and 150% text. The original dialog title hid 41 characters in Filipino. A scrollable message now has no ellipsis. Both actions are reachable. The D06 hint directs the user Back to correct the skin response. Choosing “Not sure” here describes the body area. The link test intercepts both Android intents, checks their exact public URLs and verifies that Back retains the current answers. It does not launch external apps.

Before the final review fixes the offline Android run reported 30 tests. It passed 28 and skipped the two opt-in public Supabase tests. The final code passed five CheckerTest cases in Filipino dark at 320 × 640dp with 150% text, a separate English large-text dialog test, and all six targeted English light cases including both guide entries at 402 × 874dp. The original three checker cases now include the large-text emergency regression. Two new cases cover the full dialog message and changing the D03 response before testing link intents.

The remaining checks include API 26, physical-device behavior, TalkBack, actual external app launches and clinician and language approval. This session used no real incident data or published rules.

At `d13a24a` the debug APKs, all 49 unit tests, release Kotlin compilation, release resources and both lint tasks passed. Lint reported zero errors, 31 debug warnings and 24 release warnings. The checker background adds a possible overdraw warning. AAPT2 found 47 checker strings and five layouts in debug and none in release. The release compiler output had no checker classes. The final change moved dialog outline clipping from XML to the API 21 View method. Its compiled call and SDK level were verified. Emulator results above precede that compatibility-only change.

## Coverage by requirement

| ID | Scenario | Expected observation | Test level |
| --- | --- | --- | --- |
| R01 | Wait on Meet Rabi, open First aid, return, recreate, tap header, blank area or hint | A02 remains visible until tapped. Only First aid opens A09. | Espresso + device |
| R01 | Fresh install, switch to Filipino, Skip, deny GPS, search town, continue, restart | Location is optional. No invented town. Home restores language. No duplicate intro. | Espresso + device |
| R01 | Back during replay, toggle theme, rotate with + open | Return to the originating route. No duplicate Home. Chat appears only in +. | Device |
| R02 | Change contact after answering skin clarification, then test uncertainty or other animal | Stale answers cleared. Only approved category results or safe exits appear. | JVM + UI |
| R03 | Open care before setup without network. Background, rotate and return to timer | Guidance remains reachable. Timer uses elapsed time. User can leave. No automatic completion claim. | Fake clock + device |
| R04 | Compare map and list, deny permission, search with no results, remove maps handler | Selections refer to same center, Clear works, list and address remain usable. | Repository + device |
| R04 | Staff change own hours and phone, Admin deactivates a listing | Refreshed public projection changes. Inactive listing cannot receive a submission. | Integration |
| R05 | AI unavailable, then draft contains unsupported detail. Correct and confirm manually | Original answers retained. Only reviewed facts saved. No remote clinic write. | JVM + UI |
| R06 | Age 0, 17, 18, blank age, short phone or missing guardian | Zero is valid with guardian. Minors need guardian. Adult path works. Errors are local and accessible. | JVM + UI |
| R06 | Edit recipient or payload after consent. Double-tap Send. Lose response and relaunch. | Consent resets after edits. One request creates at most one accepted referral. Recovery returns the same ticket. | JVM + integration |
| R07 | Mismatch, arrival, call, serve, closure, late response with older version | Mismatch stays Received. Mobile shows Arrived during internal service. Closed survives stale refresh. | Contract + integration |
| R07 | Explicit decline, offline timeout, other clinic, revoked access | Distinct outcomes. No private reason on mobile. No unauthorized reads. Walk-in help remains. | Integration |
| R08 | Ask from + with no incident, then test unsafe question, lost connection and retry | No auto-created incident, unsupported advice or duplicated send. Visible help. | Fakes + bilingual review |
| R09 | Same-day duplicate, midnight in Manila, missed day, change report, day 14 | One entry per date. Misses remain missing. Change opens urgent steps. No clearance or stop-care instruction. | Fake clock + UI |
| R10 | Save four summaries, cancel deletion, delete one, clear all, reopen tracked referral | No silent eviction. Confirmed local removal preserves independent pet log and accepted referral. | Storage + UI |

## Queue integration exercise

Use a test backend with two authorized clients and a separate unauthorized clinic. The [Figma registration](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=302-9183) and [Staff queue](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=208-537) show the intended behavior. Those previews run independently.

1. Arrange a child ticket A-01 already Received and an adult ticket A-02 New at position 2. Mobile displays Sent for the adult. Acknowledge that referral.
2. Attempt check-in of A-01 with a mismatched guardian. Verify no state change. Match the correct details, confirm arrival, call, begin serving and close. Verify the public timeline and restricted Staff history.
3. Fetch A-02. Expect the same referral, reference and ticket, now position 1. Deliver an older response after the latest one. The position stays 1.
4. Separately test decline before arrival, repeated key with changed payload, simultaneous submissions, pending lookup and loss of authorization. Verify no extra ticket, disclosure or false rejection.
5. Confirm Admin aggregate counts change without revealing identity, notes, contact or ticket. Verify Android has no Staff controls.

## Device and release checks

- Run on an API 26 emulator and an available target API 37 emulator. Include a physical test device before release. Cover compact width, 402 dp reference width, large text, EN/FIL, day/night, rotation, process recreation, gesture and button navigation, keyboard overlap and TalkBack.
- Exercise cold start with no network, intermittent service, stale records and recovery. Verify no fixture, mock endpoint, patient log, accessible backup copy or hardcoded secret ships.
- Attach sanitized evidence to the task. Record build, device/API, language, theme, scenario, actual outcome, failures and next action. Keep the [roadmap](Roadmap.md) honest about pending clinical, security and backend reviews.

## B1.01 Centers List

**2026-12-28 · R04** · The original APK failed the selected-tab assertion with a nonclickable Centers item. The API 37 emulator uses a read-only AVD and synthetic records for the cards. Run the class with both APKs installed using the following command.

```powershell
adb -s emulator-5574 shell am instrument -w -e class com.rabicheck.app.CenterListTest -e captureCenters true -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

The optional public read returned zero rows, matching an independent read-only list_centers probe with p_cursor 0. A populated hosted directory, Staff edits, Admin withdrawal, API 26 and a physical device still require verification. No fixtures were inserted. Check all pages even if the first 50 rows have been delivered. Test clear filters after entering from the saved town, switch between Home, Guide and Centers and recreate with a query active. Both map entries should require confirmation with the same public search URL. The intent test intercepts the handoff.

The JVM suite passed 60 tests with no skips. Coverage includes an empty last page, duplicate IDs, invalid cursors, malformed rows, offsets in PostgreSQL timestamps, unsupported hours, lunch breaks, midnight, expired vaccine reports and offline retry. A report arriving five seconds before expiry exposed a timer bug. The current implementation schedules expiry again on each state change. With cached addresses and a failed refresh, current hours and vaccine status are unknown.

On the final B1.01 build, eight Centers cases passed at 402 × 874dp, including activity recreation, tab navigation, quick actions, failed refresh at the end of a 12-clinic list, Maps confirmation, filter persistence and a public read. The long list exposed a hidden stale-address warning. Both the header and the footer now show it. An intercepted Android intent confirmed that Maps waits for the user. The test did not launch a third-party app.

| Device view | EN light | FIL light | EN dark | FIL dark |
| --- | --- | --- | --- | --- |
| Synthetic centers | EN (local `docs/reference/centers/en-light-top.png`) | FIL (local `docs/reference/centers/fil-light-top.png`) | EN (local `docs/reference/centers/en-dark-top.png`) | FIL (local `docs/reference/centers/fil-dark-top.png`) |
| Empty directory | EN (local `docs/reference/centers/en-light-empty.png`) | FIL (local `docs/reference/centers/fil-light-empty.png`) | EN (local `docs/reference/centers/en-dark-empty.png`) | FIL (local `docs/reference/centers/fil-dark-empty.png`) |
| Offline | EN (local `docs/reference/centers/en-light-offline.png`) | FIL (local `docs/reference/centers/fil-light-offline.png`) | EN (local `docs/reference/centers/en-dark-offline.png`) | FIL (local `docs/reference/centers/fil-dark-offline.png`) |
| End of list | EN (local `docs/reference/centers/en-light-bottom.png`) | FIL (local `docs/reference/centers/fil-light-bottom.png`) | EN (local `docs/reference/centers/en-dark-bottom.png`) | FIL (local `docs/reference/centers/fil-dark-bottom.png`) |

The compact Filipino dark test at 320 × 640dp and 150% text first split ABTC and RHU across lines. The new filter groups (local `docs/reference/centers/compact-top.png`) keep both on a single line. Clear filters (local `docs/reference/centers/compact-bottom.png`) remains above the dock after scrolling. The debug APK, instrumentation APK, release Kotlin compilation, resource linking and both lint tasks passed. Lint reported zero errors, 30 debug warnings and 24 release warnings. The two Centers warnings concern nested filter weights and possible background overdraw.

**Full regression and live screen** · The first run passed 38 of 40 Android cases. Two existing Espresso tests selected the activity window before the restored dialog had focus. Commit `65acbaa` waits for the expanded checker and targets the wash timer dialog explicitly. The complete repeat on API 37 passed **40 of 40**, including the eight Centers cases and both public Supabase reads, in 242.58 seconds. The command was `adb -s emulator-5574 shell am instrument -w -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner`.

After the suite, a cold launch through onboarding and Home showed the live empty directory (local `docs/reference/centers/en-light-live.png`). Entering Dagupan left the query and filters visible above the keyboard (local `docs/reference/centers/en-light-keyboard.png`). The keyboard Search action dismissed it and kept the query (local `docs/reference/centers/en-light-ime.png`). Clearing the query restored the Pangasinan hint and kept Centers selected.

## B1.02 Centers Map

**2026-12-29 · R04** · Use an isolated Android emulator with both APKs installed. Run the following checks on the reference screen (804 × 1748 at 320dpi). The optional live flag only reads public data.

```powershell
adb -s emulator-5574 shell am instrument -w -e class com.rabicheck.app.CenterListTest -e captureCenters true -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

The B1.01 APK opened the external search dialog on Map and failed the new in-app selection assertion. The first emulator boot also hit a System UI startup timeout. A second run isolated the old dialog behavior. The new screen shares town, query, type, open-now filter and selection across layouts. Device checks include Back, activity recreation, overlapping points, missing coordinates, a failed refresh and canceling the Google Maps handoff. The directory test uses synthetic clinics for the cards and pins.

The no-match test exposed a Clear button behind the dock. A shorter map when there are no pins leaves room for recovery controls. The compact test scrolls to the actual bottom and checks Refresh against the top of the dock. A 48dp touch target leaves space around the pin glyph. The regional map is an approximate overview and does not provide street-level directions.

| Emulator, synthetic data | Overview | Selected clinic |
| --- | --- | --- |
| English light | Map (local `docs/reference/centers-map/en-light-map.png`) | Selection (local `docs/reference/centers-map/en-light-map-selected.png`) |
| Filipino light | Map (local `docs/reference/centers-map/fil-light-map.png`) | Selection (local `docs/reference/centers-map/fil-light-map-selected.png`) |
| English dark | Map (local `docs/reference/centers-map/en-dark-map.png`) | Selection (local `docs/reference/centers-map/en-dark-map-selected.png`) |
| Filipino dark | Map (local `docs/reference/centers-map/fil-dark-map.png`) | Selection (local `docs/reference/centers-map/fil-dark-map-selected.png`) |
| Filipino dark, 320 × 640dp, 150% text | Map (local `docs/reference/centers-map/compact-map.png`) | Selection (local `docs/reference/centers-map/compact-map-selected.png`) |

Empty directory (local `docs/reference/centers-map/en-light-map-empty.png`) · [Design references](DESIGN_SYSTEM.md#b102-centers-map) · [Source and rendering](ARCHITECTURE.md#b102-map-rendering)

**Review and fixes** · The viewport and repository tests cover numeric pairs, orientation, padding, duplicate coordinates, missing points, stale reads and withdrawals. The first integration run after implementation passed 12 of 12 Centers cases and returned zero verified public rows. A fresh review identified three more cases. The JVM test showed that clearing filters dropped the selected clinic. It now keeps the ID if still visible. At 320dp and 150% text, the two new on-device checks failed before the fix. The selected address was below the fold, and identical names obscured the choice of clinic. The app now reveals the name and address upon selection (local `docs/reference/centers-map/compact-map-caption.png`) and adds addresses for duplicate names. Both compact checks passed on the updated build. The listed language and theme previews use synthetic data. EN dark and FIL at reference width show the visual pass before the final behavior fixes.

After the review fixes, the debug APK, instrumentation APK, release Kotlin compilation, release resources, 67 JVM tests and both lint checks passed. Debug lint reported 0 errors and 30 warnings. Release lint reported 0 errors and 24 warnings. The four new lint warnings from the first map implementation were resolved.

**APK inspection** · Android Build Tools `aapt list` confirmed that the debug APK contains `res/raw/pangasinan_map.txt` (21,182 source bytes). The app already declares Internet and coarse location permissions. B1.02 leaves the manifest and dependencies unchanged. The map itself does not request location. The directory still needs a network connection to fetch public results. English selected address (local `docs/reference/centers-map/en-light-map-caption.png`).

**Regression run** · The first complete API 37 run after review passed 44 of 45 tests, including all 13 Centers cases. `OnboardingTest.gettingStartedReturnsFromHelpAndResetsReplay` timed out waiting for Welcome at line 189. It passed in isolation on the same build in 13.175 seconds. No onboarding code or timeout was changed.

**Final run** · On the same API 37 emulator, the complete suite passed all 45 tests in 215.385 seconds with `-e liveSupabase true`, including all 13 Centers cases. The public `list_centers` read returned zero verified rows. Separate UI tests used synthetic fixtures for the empty state, populated pins, grouping and selection. Verification on API 26, a physical phone and a populated verified directory remains open. The external search check covers confirmation and cancellation only.

### B1.02 Google Maps enhancement

Historical results for the previous provider. The SDK and its key setup have been removed. For current tests see [MapLibre](#b102-maplibre-and-openstreetmap).

**2026-12-29 · API 37** · Check a keyless build first. Start the test emulator with a disposable user-data overlay and install the debug and instrumentation APKs. Target only that device. The standard tests use synthetic centers. The optional public directory flag performs a read.

```powershell
adb -s emulator-5574 shell am instrument -w -e liveSupabase true com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

The street-map switch test injects a deterministic renderer and connectivity stream. It checks fallback while loading, selection after the load signal, restoration on disconnection, retry on reconnection and cleanup on Back. On an isolated keyless emulator with Wi-Fi off and airplane mode enabled, use the additional SDK check below. It intentionally bypasses the connectivity gate in the test process, obtains a GoogleMap from the actual Play services SDK, checks zoom, disabled My Location and toolbar, waits for the offline fallback, then selects a local pin.

```powershell
adb -s emulator-5574 shell am instrument -w -e offlineSdk true -e class 'com.rabicheck.app.CenterListTest#streetMapConfigurationKeepsGesturesAndDisablesExternalToolbar' com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

Build configuration verification substituted a non-credential in the merged debug manifest and checked the enabled boolean. Rebuilt with the normal environment, confirmed the disabled flag, verified the sentinel was absent from the APK, and confirmed both play-services-maps and the local map resource were packaged. No Google Cloud settings changed.

With a restricted Maps SDK for Android key, check loaded street tiles under both themes, attribution above the dock, isolated and grouped markers at different zoom levels, tapping a clinic followed by List, and connectivity loss followed by restoration. Use synthetic test fixtures or approved verified rows. Keep the API key out of reports and screenshots.

**Results** · The final debug APK and test APK built, release Kotlin and resources compiled, and 74 JVM tests passed. Debug lint reported 0 errors and 30 warnings. Release lint reported 0 errors and 24 warnings. The review tests cover all four viewport edges with both insertion orders, limited scroll space and the remaining teardown calls after an SDK error.

The first emulator suffered System UI and process startup timeouts. One run ended before the runner started. On the restarted API 37 emulator, the full suite passed 46 of 47 in 769.507 seconds, including all 15 Centers tests. The only failure was `PostsTest.publicReads` with a Health Office availability exception. The focused retry of that test plus the public directory and town reads passed 3 of 3 on the same build. Both live directory reads returned zero verified rows. No backend writes were performed.

The final airplane-mode SDK test passed in 27.4 seconds on the compact Filipino dark layout. A separate pass of the configuration, renderer transition and overlapping-marker checks passed 3 of 3 at 320 × 640dp with 150% text. The English overview (local `docs/reference/centers-map/sdk-en-light-map.png`), English selection (local `docs/reference/centers-map/sdk-en-light-map-caption.png`), compact overview (local `docs/reference/centers-map/sdk-compact.png`) and compact selection (local `docs/reference/centers-map/sdk-compact-caption.png`) show the regional fallback with synthetic data. On the compact display, scroll to reach lower actions. No Android Maps key was present. Live authenticated tiles, gestures against actual streets, attribution, real published positions, API 26 and physical phone tests remain open. [Local setup](GoogleMaps.md).

### B1.02 MapLibre and OpenStreetMap

The first JVM compile failed on the old key gate and missing raster style and frame checks. The updated debug build passed 76 JVM tests. The APK contains libmaplibre.so for four ABIs and the packaged Pangasinan map. The merged manifest has no Maps key, precise location or Wi-Fi state permission.

Regular UI tests simulate offline connectivity. On a disposable, connected emulator only, opt into a real viewport load with the following command.

```powershell
adb -s emulator-5574 shell am instrument -w -e liveOsm true -e captureCenters true -e class 'com.rabicheck.app.CenterListTest#liveOsmTilesAndSelectionSurviveDisconnect' com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

On API 37 at 402 × 874 dp, live Dagupan streets (local `docs/reference/centers-map/maplibre-day.png`) showed attribution, a synthetic selected marker and its address. A forced offline signal released the native view and kept the selection on the regional overview (local `docs/reference/centers-map/maplibre-fallback.png`). No patient data or real clinic locations were used for those screenshots.

The connected CenterListTest run passed all 16 tests at that point, including the public read (zero verified rows). A separate Filipino dark check at 320 × 640 dp and 1.5× text passed selection, disconnection and grouping. After adding a gesture test, both live tests passed on the same compact configuration. The added test uses the production connectivity check, an empty directory fixture and real street tiles. Double-tap zoom increased and a short drag moved the camera west. See selected clinic (local `docs/reference/centers-map/maplibre-compact.png`) and empty directory (local `docs/reference/centers-map/maplibre-empty.png`). To include both, target the full CenterListTest class with liveOsm enabled. Public directory access requires the separate liveSupabase flag.

The final Gradle run passed debug APK and test APK assembly, JVM tests, release compilation and resources, and debug and release lint. Lint found zero errors, 31 debug warnings and 25 release warnings. The one additional version advisory per build concerns OkHttp. Rabi uses the 4.12.0 version declared by MapLibre 13.8.1. API 26 and physical devices have not been checked.

## B1.02 Pangasinan-only map

On 2026-12-29 a read-only Android API 37 emulator ran the following command after installation of the debug and test APKs.

```powershell
adb -s emulator-5574 shell am instrument -w -e liveOsm true -e captureCenters true -e liveSupabase true -e class com.rabicheck.app.CenterListTest com.rabicheck.app.test/androidx.test.runner.AndroidJUnitRunner
```

All 18 tests passed at 402 × 874 dp in English light mode. The public read returned zero verified clinics. The empty overview (local `docs/reference/centers-map/province-day-osm-empty.png`) uses an empty fixture. The selected clinic (local `docs/reference/centers-map/province-day-osm.png`), nearby clinic group (local `docs/reference/centers-map/province-day-map.png`) and disconnected overview (local `docs/reference/centers-map/province-day-regional.png`) use synthetic records. Recheck real pins once the directory has verified entries.

The live street view (local `docs/reference/centers-map/province-day-osm-pan.png`) used OpenStreetMap. Espresso's synthetic drag did not consistently reach the native map. The regression test waits for zoom to settle, sends Android input within the measured map and asserts a change in longitude. The emulator recorded 120.335° to 120.587° after zoom and swipe and returned to 120.335° with recenter. A zoom request below the minimum with a remote target returned to the province. A simulated connectivity loss also preserved the selected clinic.

At 320 × 640 dp with Filipino dark mode and 1.5× text, all four repeat checks passed. They covered selection (local `docs/reference/centers-map/province-compact-osm.png`), panning and reset (local `docs/reference/centers-map/province-compact-osm-pan.png`), fallback (local `docs/reference/centers-map/province-compact-regional.png`) and grouping (local `docs/reference/centers-map/province-compact-map.png`). A regression test at 180 dp map height first failed because the credit overlapped the map. The southern clinic (local `docs/reference/centers-map/province-compact-south.png`) now receives taps above a separate attribution row. Physical devices and API 26 were not exercised.

Gradle passed all 79 debug unit tests, debug app and test APK assembly, release Kotlin compilation, release resource processing and both lint tasks. The APK included the packaged geometry and credit. Lint found zero errors and 33 debug and 27 release warnings. Each variant had two additional warnings. UseKtx recommends Canvas.withClip in CenterMapView.kt. Overdraw flags the background on the reusable map layout in view_center_map.xml.

## B1.03 Search area

Use an isolated API 37 emulator with com.rabicheck.app and its debug test APK. The regular CenterListTest cases seed the town picker and Centers with synthetic records. SupabaseTownTest reads the live directory separately. No phone location, patient details or clinic writes are required.

- Open the search area (local `docs/reference/center-area/en-area-default.png`) from either Centers view. Choose a town from the picker, navigate back and check the original filters and visible selection. Choose a new town with the system keyboard, rotate and Apply. Confirm the query and Home town are unchanged.
- Tap the crosshair for the explanation (local `docs/reference/center-area/en-area-permission.png`). Decline in Rabi and check manual selection (local `docs/reference/center-area/en-area-denied.png`). Open the offline picker, dismiss it and use View all. The empty directory and the map remain reachable without location.
- For disabledDeviceLocationKeepsDraftAndManualPicker only, grant the test app coarse permission and turn off location on the disposable emulator. Pass disabledLocation=true. Check the unavailable state (local `docs/reference/center-area/en-area-unavailable.png`) and change the draft manually. Restore simulator settings afterward.
- Unit tests cover the matcher, timeout, a successful lookup, a late result, the retry path and filters after changing area. The old screen went straight to the town sheet. The new Back assertion failed on that version, then passed with Search area. The crosshair test failed before consent was wired and passed after the dialog was connected.

### Android permission and town lookup on API 37

On 2026-12-29 the Android prompt (local `docs/reference/center-area/en-android-approximate.png`) offered approximate access only. Denying access (local `docs/reference/center-area/en-android-denied.png`) left the 48 public cities and towns (local `docs/reference/center-area/en-live-towns.png`) accessible. Selected Alaminos City (local `docs/reference/center-area/en-manual-alaminos.png`) manually. Retried with Only this time. With no location fix, the 20-second timeout (local `docs/reference/center-area/en-android-lookup.png`) kept the selection.

Supplied a synthetic point through the disposable emulator's fused test provider. The real Android geocoder and town repository returned Dagupan City (local `docs/reference/center-area/en-android-mock.png`). Applying the suggestion (local `docs/reference/center-area/en-android-applied.png`) changed the Centers chip and showed the empty directory. Removed the test provider, restored the mock setting and revoked the test permission. No physical device or live patient location was used.

The live map regression test now waits until the street layer shows the pin after recentering. The first run checked the pin during the camera animation. The test still checks selection before and after simulated disconnection.

### B1.03 emulator results on 2026-12-29

API 37 passed 25 of 25 checks at 402 × 874 dp with English, light mode and standard text. This included live OpenStreetMap rendering, recovery after simulated disconnection, public directory reads, the permission dialog in onboarding and Centers navigation. The verified clinic count was zero, so map selection and filtering used test records. The separate location-disabled check passed with approximate permission granted.

All five focused tests passed at 320 × 640 dp with Filipino, dark mode and 1.5× text. See Search area (local `docs/reference/center-area/fil-area-default.png`), the permission dialog (local `docs/reference/center-area/fil-area-permission.png`) and keyboard search (local `docs/reference/center-area/fil-area-search.png`). A failing visibility check on this configuration led to a scroll container that measures the permission panel at its actual available width. Both permission buttons are completely visible.

The final build passed all 82 unit tests with no skips, assembled the debug and test APKs, compiled release Kotlin and processed release resources. APK inspection confirmed coarse-only location, MapLibre and bundled Pangasinan map files. Lint reported zero errors and 34 debug and 28 release warnings. Compared with the previous checks, both variants gained one possible Overdraw warning on fragment_center_area.xml. Search area uses the Centers background (#F9FAFC in light mode) over the activity's onboarding background (#FCFCFD). The colors match in dark mode.

### Search area restoration after code review

The review found an initialization problem if Android rebuilds the navigation stack with Search area in front of Centers. Two instrumentation tests rebuild that stack before the first Centers start. Before the fix, applying a different town and choosing View all both produced the saved Home town. The screen now reads the Home preference before initializing the temporary selection. The directory still loads from Centers. This checks the initialization order by rebuilding the stack on a fresh model. It does not simulate killing a running OS process.

After the fix, all eight focused English tests and six compact Filipino tests passed on API 37. The province picker kept the search query and selected ABTC filter after Apply. San Carlos City in English (local `docs/reference/center-area/en-area-long.png`) and Filipino at 150% text (local `docs/reference/center-area/fil-area-long.png`) show the longer name. In the compact case the picker label wraps and the actions remain reachable by scrolling. The first rerun lost focus to a system dialog during emulator startup. Both final runs completed without interruption.

## B1.04 Clinic Search

**2026-12-29 · R04** · The first focused Espresso test reached the original inline editor and failed to find the sheet query. After the sheet landed, three tests passed. The compact layout clipped the Filipino hint and the first insets pass measured a zero-height root. An additional test caught the clipped hint. Smaller inner padding and a new insets request after layout fixed the hint and restored the exposed backdrop.

The API 37 emulator used synthetic clinics and active filters. The English light run of CenterListTest reported 31 tests with zero failures. 26 exercised their assertions. The disabled-location fixture, three live OSM tests and the live Supabase read skipped on assumptions. The four new tests cover the field, keyboard Search, reopening, recreation, Back, close, Clear, Clear filters, Home isolation, offline retry and an empty directory. The full class also covers list-to-map filtering. The first cold boot lost focus to a System UI dialog. The rerun with the app focused produced the intended pre-change failure.

| Device layout | No matches | Match preview | Passing checks |
| --- | --- | --- | --- |
| English light, 402 × 874 dp | Empty search (local `docs/reference/center-search/en-light-none.png`) | Results (local `docs/reference/center-search/en-light-results.png`) | 26 including all four search checks |
| English dark, 402 × 874 dp | Empty search (local `docs/reference/center-search/en-dark-none.png`) | Results (local `docs/reference/center-search/en-dark-results.png`) | 2 focused |
| Filipino light, 402 × 874 dp | Empty search (local `docs/reference/center-search/fil-light-none.png`) | Results (local `docs/reference/center-search/fil-light-results.png`) | 2 focused |
| Filipino dark, 320 × 640 dp, 150% text | Empty search (local `docs/reference/center-search/fil-compact-none.png`) | Results (local `docs/reference/center-search/fil-compact-results.png`) | 4 focused |

The native keyboard reserves space below Show results. On compact screens, scroll the panel to see the full feedback and reset button. The content of the keyboard depends on the device. Fresh JVM tests passed 82 of 82. Both debug APKs built, release Kotlin compiled and release resources processed. Lint reported 0 errors with 34 debug and 28 release warnings. Physical devices, API 26, TalkBack, OS process death and live directory contents were not verified in this run.

### B1.04 review fixes

Two synthetic cases failed on the original sheet. A tap eight dp above it left the dialog open because the padded root owned the exposed strip. A failed refresh under Open now hid every row and offered Clear filters instead of Try again. The full root now handles outside taps and refresh failures have priority. Both regression checks passed. A subsequent run showed that Android can consume the first Back to close the keyboard on recreation. The test now sends a second Back only if the sheet is still visible, then verifies the original query and matching clinic.

The final English light CenterListTest run on API 37 reported 32 cases, 27 passed and 5 skipped on the same assumptions as above, with no failures. The locale screenshots and compact run above precede the two behavior fixes. The tests exercise Activity recreation. Search filters remain in memory for the lifetime of the navigation graph.

The sheet retains a separate full-window parent for outside taps. A local UselessParent exception documents the two touch regions. Both lint variants returned to baseline after this tools-only metadata change, with 34 debug and 28 release warnings, zero errors. All 82 local tests passed again.

## B1.05–07 Centers options

The first check of the previous build reached the platform dialog and failed on the missing close control. After the new screens were connected, seven focused checks passed on API 37. The review added a case with Home set to North and the Centers filter set to South, plus a check of the province-wide caption. The former passed and the latter failed on the town-only wording. The caption now names Pangasinan when the search spans the province.

The tests simulate a disconnected device and a provider failure separately. They exercise retry with and without a connection, local First aid and Back, stale addresses, Location options, dismissing and restoring the service picker, the province and town links, URL escaping, and the missing-handler message. An ActivityMonitor captures outgoing intents so the tests never send the synthetic areas or clinic searches to Google. The area, service and fixed province/country are the only search inputs.

At commit 05699cc, the English light CenterListTest run reported 37 cases. 32 passed and 5 were skipped by assumptions for the disabled-location configuration, live Supabase and three live OpenStreetMap scenarios. The original fixed URL in CheckerTest.correctionAndPublicLinksPreserveTheDraft passed. The offline and information flows passed again in each of the four additional configurations. The 402 × 874 dp captures use default text size. The compact run allows the body to scroll with Close pinned below it. This run used a disposable emulator. It did not exercise a physical device or a live Maps provider.

| API 37 | Offline | About | Services |
| --- | --- | --- | --- |
| English light | offline (local `docs/reference/center-options/en-light-offline.png`) | about (local `docs/reference/center-options/en-light-about.png`) | services (local `docs/reference/center-options/en-light-services.png`) |
| English dark | offline (local `docs/reference/center-options/en-dark-offline.png`) | about (local `docs/reference/center-options/en-dark-about.png`) | services (local `docs/reference/center-options/en-dark-services.png`) |
| Filipino light | offline (local `docs/reference/center-options/fil-light-offline.png`) | about (local `docs/reference/center-options/fil-light-about.png`) | services (local `docs/reference/center-options/fil-light-services.png`) |
| Filipino dark | offline (local `docs/reference/center-options/fil-dark-offline.png`) | about (local `docs/reference/center-options/fil-dark-about.png`) | services (local `docs/reference/center-options/fil-dark-services.png`) |
| Filipino dark, 320 × 640 dp, 150% text | offline (local `docs/reference/center-options/fil-compact-offline.png`) | about (local `docs/reference/center-options/fil-compact-about.png`) | services (local `docs/reference/center-options/fil-compact-services.png`) |

Final Gradle checks on 05699cc built the debug and test APKs, compiled release Kotlin, processed release resources and passed all 82 local tests. Lint reported zero errors, 33 debug warnings and 27 release warnings. The 40 code comments in the changed Kotlin and XML files each contain three or four words. The working tree and whitespace checks were clean.

## B2.01–06 Clinic details

**2026-12-30 · R04** · Open a clinic from the directory or a map pin. The tests provide synthetic directory records, a fixed Manila clock and intercepted Android intents. No real call, patient data, provider request or server write is involved. The earliest runs failed on the missing public phone and missing detail screen. The checks cover hours, report expiry, unconfirmed supply, missing contact, withdrawal on resume, missing dialer and Maps handlers, public-only destinations, cancellation, and the return path to a filtered list or selected map pin.

The compact screen exposed a split Filipino Directions label at 150% text. Stacking the actions keeps the label intact. The Back checks wait for the destination view before reading the filters or selected clinic. The review also covered restoring an open pin after an offline retry, all-day hours and clearing dialer errors when a number disappears.

| API 37 | Limited | Available | Closed | No stock | RHU | Missing phone |
| --- | --- | --- | --- | --- | --- | --- |
| English light | limited (local `docs/reference/clinic-details/en-light-limited.png`) | available (local `docs/reference/clinic-details/en-light-available.png`) | closed (local `docs/reference/clinic-details/en-light-closed.png`) | no stock (local `docs/reference/clinic-details/en-light-no-stock.png`) | rhu (local `docs/reference/clinic-details/en-light-rhu.png`) | contact (local `docs/reference/clinic-details/en-light-contact.png`) |
| English dark | limited (local `docs/reference/clinic-details/en-dark-limited.png`) | available (local `docs/reference/clinic-details/en-dark-available.png`) | closed (local `docs/reference/clinic-details/en-dark-closed.png`) | no stock (local `docs/reference/clinic-details/en-dark-no-stock.png`) | rhu (local `docs/reference/clinic-details/en-dark-rhu.png`) | contact (local `docs/reference/clinic-details/en-dark-contact.png`) |
| Filipino light | limited (local `docs/reference/clinic-details/fil-light-limited.png`) | available (local `docs/reference/clinic-details/fil-light-available.png`) | closed (local `docs/reference/clinic-details/fil-light-closed.png`) | no stock (local `docs/reference/clinic-details/fil-light-no-stock.png`) | rhu (local `docs/reference/clinic-details/fil-light-rhu.png`) | contact (local `docs/reference/clinic-details/fil-light-contact.png`) |
| Filipino dark | limited (local `docs/reference/clinic-details/fil-dark-limited.png`) | available (local `docs/reference/clinic-details/fil-dark-available.png`) | closed (local `docs/reference/clinic-details/fil-dark-closed.png`) | no stock (local `docs/reference/clinic-details/fil-dark-no-stock.png`) | rhu (local `docs/reference/clinic-details/fil-dark-rhu.png`) | contact (local `docs/reference/clinic-details/fil-dark-contact.png`) |
| Filipino dark, 320 × 640 dp, 150% text | limited (local `docs/reference/clinic-details/fil-compact-limited.png`) | available (local `docs/reference/clinic-details/fil-compact-available.png`) | closed (local `docs/reference/clinic-details/fil-compact-closed.png`) | no stock (local `docs/reference/clinic-details/fil-compact-no-stock.png`) | rhu (local `docs/reference/clinic-details/fil-compact-rhu.png`) | contact (local `docs/reference/clinic-details/fil-compact-contact.png`) |

The eligible ABTC action provides local preparation guidance. C03 incident storage, queue registration and the full B3 directions flow are separate milestones. A physical device, live directory, dialer and Maps provider remain outside this run.

The full API 37 CenterListTest run on the reviewed implementation completed 40 checks successfully. Five checks were skipped for the live directory, live OSM and disabled device location. English dark passed all five capture tests. After resuming a dialog, the Filipino runs sometimes queried the activity window behind the sheet. The test now matches the dialog window explicitly. The affected case passed again in Filipino light, dark and compact dark. No device was used for the final switch to the existing AppCompat drawable loader.

The debug app and test APKs built, release Kotlin and resources compiled, and all 87 JVM tests passed. Lint found zero errors, 33 debug warnings and 27 release warnings. The Clinic Details background adds a potential overdraw warning because the activity uses a different light background. Reusing the navigation icon removed its unused-resource warning. All 85 code comments across the changed Kotlin and XML files use three or four words.

## B3.01–05 Directions

**2026-12-30 · R04** · Implementation `7fcafb8`. Inspected the [20 frames](DESIGN_SYSTEM.md#b30105-directions) in the Mobile App editor and verified all 80 prototype actions via Figma. Tested a read-only Pixel 8 API 37 emulator with synthetic directory data and intercepted the Google Maps link. The overlay uses the current clinic behind it and Android draws the gesture bar.

| Configuration | Limited | Available | Closed | No stock | RHU | Long name | No handler |
| --- | --- | --- | --- | --- | --- | --- | --- |
| English light | limited (local `docs/reference/directions/en-light-limited.png`) | available (local `docs/reference/directions/en-light-available.png`) | closed (local `docs/reference/directions/en-light-closed.png`) | no-stock (local `docs/reference/directions/en-light-no-stock.png`) | rhu (local `docs/reference/directions/en-light-rhu.png`) | long (local `docs/reference/directions/en-light-long.png`) | error (local `docs/reference/directions/en-light-error.png`) |
| Filipino light | limited (local `docs/reference/directions/fil-light-limited.png`) | available (local `docs/reference/directions/fil-light-available.png`) | closed (local `docs/reference/directions/fil-light-closed.png`) | no-stock (local `docs/reference/directions/fil-light-no-stock.png`) | rhu (local `docs/reference/directions/fil-light-rhu.png`) | long (local `docs/reference/directions/fil-light-long.png`) | error (local `docs/reference/directions/fil-light-error.png`) |
| English dark | limited (local `docs/reference/directions/en-dark-limited.png`) | available (local `docs/reference/directions/en-dark-available.png`) | closed (local `docs/reference/directions/en-dark-closed.png`) | no-stock (local `docs/reference/directions/en-dark-no-stock.png`) | rhu (local `docs/reference/directions/en-dark-rhu.png`) | long (local `docs/reference/directions/en-dark-long.png`) | error (local `docs/reference/directions/en-dark-error.png`) |
| Filipino dark | limited (local `docs/reference/directions/fil-dark-limited.png`) | available (local `docs/reference/directions/fil-dark-available.png`) | closed (local `docs/reference/directions/fil-dark-closed.png`) | no-stock (local `docs/reference/directions/fil-dark-no-stock.png`) | rhu (local `docs/reference/directions/fil-dark-rhu.png`) | long (local `docs/reference/directions/fil-dark-long.png`) | error (local `docs/reference/directions/fil-dark-error.png`) |
| Filipino dark at 150% | limited (local `docs/reference/directions/fil-compact-limited.png`) | available (local `docs/reference/directions/fil-compact-available.png`) | closed (local `docs/reference/directions/fil-compact-closed.png`) | no-stock (local `docs/reference/directions/fil-compact-no-stock.png`) | rhu (local `docs/reference/directions/fil-compact-rhu.png`) | long (local `docs/reference/directions/fil-compact-long.png`) | error (local `docs/reference/directions/fil-compact-error.png`) |

The regular configuration is 402 × 874 dp. The compact screen is 320 × 640 dp. Initially two checks failed because the old dialog showed the street address instead of the town. The new sheet shows the public name and town. The link matches these fields plus Pangasinan and Philippines. An updated name containing an ampersand and a number sign stays in one search parameter. Tests also exercise recreation, a failed refresh, withdrawal, close controls, an unavailable handler and return to the selected pin.

The initial emulator boot blocked touches with an Android System UI dialog. After recovery, the compact run showed that enlarged text could leave no tappable background outside the sheet. Directions now leaves at least 48 dp below the status bar for dismissal. Balanced text wrapping keeps Google Maps together on the compact Filipino button. Android also rejected a test tap under a closing window after resuming Contact. The missing dialer and missing Maps cases now each start from the clinic details screen.

The debug app and test APKs built, release Kotlin and resources compiled, and 87 JVM tests passed. Lint reported zero errors, 33 debug warnings and 27 release warnings. No warning pointed to a changed file. No live clinic data, actual Google Maps result, physical device, TalkBack or API 26 test was part of this verification.

The full CenterListTest run passed 43 of 49 cases on the first attempt. Five cases were skipped because they need live services or a different device location setting. The remaining map selection test looked for Open now while the search window was still visible. It passed on its own without changes to the map or search code. The full suite was not repeated.

After review, `f87580d` added explicit checks that Back and Cancel never launch Maps. All nine focused Directions and Contact tests passed on the final test build. Six screenshot cases also passed in each of the other four configurations.
