> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Android milestone log

> Screenshot links open local review files. The images are outside the Git repository.

**Current position** · M2 includes C02 Guide, the F01–F04 debug preview, G01–G04 Wash timer, M.01 Health Office posts, M.02–M.03 readers and the D01–D07 debug checker. Step 3.5 still needs clinical and language review for the E guidance and classification rules. M3 follows the [updated B1.01–20 locator](CENTERS_PARITY.md). The two new facility pins bring the 75 public listings to 30 pins across 24 municipalities and cities. Source review and entrance confirmation continue. [Coverage](CENTERS_DATA.md) · [Checks](Testing.md#sourced-centers-and-routes). Next is M4 · H01–H08 incident details. Record results here and use the [development plan](PLAN.md) for build order.

## Milestones

| Stage | Requirement | Deliverable | Exit evidence | Status |
| --- | --- | --- | --- | --- |
| M0 | Setup | Project baseline, guides, contracts and smoke checks | [Template result](Testing.md) | Setup under review |
| M1 | R01 | Theme, resources, shell, splash and welcome, first-aid shortcut, manual town choice and Home | Launch, Skip, Back, recreation, bilingual and theme checks | Onboarding through C01 landing |
| M2 | R02, R03 | Checker, safe exits, approved care guide, timer and posts | Reviewed decision fixtures, offline fallback and timer tests | C02, D01–D07 and F01–F04 previews, G01–G04 timer and M.01–M.03 posts and readers |
| M3 | R04 | Directory, shared list/map filters, optional foreground location and handoff | Verified public data, denied-permission and missing-app tests | B1.01–20, including in-app routes and explicit handoffs. Facility, gate and provider verification remains open |
| M4 | R05, R10 | Manual nurse summary, review, compact card and protected history | Persistence review, deletion tests, empty first run | Planned |
| M5 | R06, R07 | Patient form, consent, idempotent registration, reconciliation and tracking | Staff and Android agree against the same test server | Planned |
| M6 | R05, R08 | Optional AI drafting and Ask Rabi with safe manual fallback | Bilingual safety review and failure tests | Planned |
| M7 | R09, R01 | Pet diary and remaining preferences, replay, privacy and About | Calendar, accessibility, deletion and preference tests | Planned |
| M8 | R01–R10 | Integration, hardening and release candidate | Reviewed clinical copy, privacy sign-off, device matrix, verified clinic data and signed build | Planned |

Start API and content review alongside M1. The manual summary comes before AI assistance so an unavailable service never blocks a nurse card. The team can test UI with synthetic repositories while external decisions are open.

## Launch and onboarding · M1.1

**Outcome** · Replace Hello World with a branded, accessible entry screen that can open first aid without asking for location or patient information.

- [x] Inspect the [splash](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=81-3229) and [assets](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15952). Export the icon, wordmark and welcome art. Check transparent bounds in the Android preview (local `docs/reference/mobile_assets.png`).
- [x] Render the A01 light (local `docs/reference/splash_light.png`) and dark (local `docs/reference/splash_dark.png`) splash. Tap and timeout open A02. Meet Rabi waits for an explicit tap before A03, including after returning from First aid.
- [x] Implement [semantic colors and typography](DESIGN_SYSTEM.md), day/night resources and English default plus Filipino `values-b+fil` strings.
- [x] Use the enabled View Binding feature and add only the required navigation dependencies. Keep a single Activity. Establish one owner for system bar and keyboard insets.
- [x] Implement the splash handoff, Meet Rabi, Welcome, language switch and a reachable first-aid route using approved content. While copy is under review, use clearly labeled test-only content for development. Keep the build out of patient use.
- [x] Test Back, rotation, both languages and themes, large font and absent network. Run [the Gradle checks](Testing.md) and record results.

**Then** · M1.2 includes the four steps, Skip, Finish and the location explanation. The location milestone below covers the picker and optional foreground permission. M1.3 includes the Home landing screen, returning-user route and Quick actions. The other tabs are pending. Keep unfinished destinations visibly limited to development builds.

## Decisions to close

| Decision | Responsible review | Needed before |
| --- | --- | --- |
| Current DOH rules, safe fallback, EN/FIL copy, observation eligibility and dates | Health Office, clinical and veterinary reviewers | Enabling respective patient guidance |
| How a patient or guardian obtains and recovers access | Product, backend and privacy leads | Sending or fetching private data |
| Minimum patient fields, guardian authority, data retention and deletion process | Clinic and privacy lead | Real data or persistent records |
| Storage protection, migrations, backup and device transfer exclusions | Android and security reviewers | Persistent history or recovery handle |
| Server routes, eligibility, expiring keys, concurrent requests, ordering, no-show and closing rules | Backend, ABTC Staff and Android leads | Live registration and tracking |
| Directory verification, stale threshold, mapping provider, restricted keys and terms | Health Office and Android lead | Live centers and directions |
| AI gateway, provider retention, allowed sources, translation review and limits | Backend, privacy and clinical reviewers | Remote drafting or chat |
| Official Android distribution channel, signing custody and website link | Project lead and release owner | Public download |

## Setup evidence

**2026-12-26 · M0** · Documentation moved under this folder. [Design system](DESIGN_SYSTEM.md) records live frame groups, variables, text styles and component samples. MainActivity inflates the template layout with View Binding. Town search, retry and filtering run in the ViewModel. Debug build, release Kotlin compilation and Android test compilation passed. All ten project JVM tests and the restored Android Studio sample passed. Debug lint had 13 warnings and no errors. See [setup evidence](Testing.md). Open items include dark onboarding, platform splash behavior, state treatments and compact layout approval. No screen, device or API acceptance is implied.

**2026-12-26 · R01 artwork** · Preview (local `docs/reference/mobile_assets.png`) covers 49 VectorDrawables rendered at two sizes with Android Studio tooling. Verified 49 in the debug APK and 45 in the linked release resources. The sample map and three system indicators stay in debug. Gradle passed `assembleDebug`, `testDebugUnitTest` (11 passed), `compileReleaseKotlin`, `processReleaseResources` and `lintDebug` (61 unused resources, two dependency updates, no vector warnings or errors). Screen placement and on-device rendering remain open.

**2026-12-26 · M1.1 · R01** · A01 is available for visual review in both system themes. The owner chose to hold it on screen. Implement the 1,050 ms or tap handoff and 200 ms dissolve with A02. See [verification](Testing.md#a01-splash-verification).

## Recording work

For each milestone update status, add the date or commit, describe evidence and list outstanding checks. Record an approved decision with its reason and the documents it replaces. A design review, a test against a fake, and a live integration pass are separate results.

**2026-12-26 · M1.1–M1.2 · R01** · The owner activated launch transitions and selected the Rabi dark palette for screens without separate dark frames. Welcome, all four tour steps, queue information, urgent help and the B01 preview are connected. See [onboarding verification](Testing.md). Clinical review, location actions and Home remain open.

**M1.3 · R01** · B01 Continue opens A08. Go to Home saves completion locally and opens C01. Returning users reach Home after the splash. See [device checks](Testing.md) and [Supabase setup](SUPABASE.md). Location, center search, guide, other Home actions, clinical review and live data remain pending.

**R01 / R04 · Public towns** · The Android repository reads published town IDs and names from the hosted Supabase project. [Migration and setup](SUPABASE.md) · [Verification](Testing.md). The synthetic row was removed. Verified data, picker UI, clinic search and location permissions remain pending.

**R01 / R04 · B01–B04** · Published the [PSA directory](SUPABASE.md). Onboarding and the Home chip share the picker. Optional approximate location uses Android Geocoder and a matching published town. No patient data is sent to the directory. [Checks](Testing.md). Verified clinics, sorting by distance, map and physical-device review are pending.

**R01 · C01** · The town selector fits the saved name. Home uses floating glass navigation in both themes. [Checks and screenshots](Testing.md#c01-responsive-toolbar-and-floating-navigation). Other tab destinations remain pending.

**R01 and R08 · C04–C06, G** · The Home plus button opens Quick actions. Emergency help explains how to call 911 manually. The 15-minute wash timer counts elapsed time while the dialog is open, including time in the background. Ask Rabi offers in-memory drafting, prompts, sources and First aid. Chat delivery and answers await M6. Clinical review is still required.

**2026-12-28 · R01 and R03 · C02** · Home and Guide share the floating navigation chosen by the owner. Guide opens local First aid with optional access to the existing wash timer. Quick actions and Back return to the originating tab. [Design variants](DESIGN_SYSTEM.md#c02-first-aid-guide) · [Checks](Testing.md#c02-guide). The detailed care steps, articles, diary, published feed and clinical approval remain open.

**C02 artwork** · The owner requested the existing XML vectors for illustrations and icons. The care card uses the shared first-aid kit vector at the same responsive sizes. The duplicate bitmap and wrapper were removed.

**2026-12-28 · M2 · R03 · F01–F04** · [Wound care](DESIGN_SYSTEM.md#f01f04-wound-care) is available from C02 in debug. F01 starts the existing timer directly or continues without it. F04 keeps an editable response for the lifetime of the guide. H04 and Centers are pending. Show the local selection and use the existing public map search. Release retains First aid. [Verification](Testing.md#f01f04-wound-care).

Clinical review remains open. Compare the F03 title about leaving the wound open with the [WHO protocol](https://iris.who.int/bitstream/handle/10665/376632/B09018-eng.pdf?sequence=1#page=2) on tight dressings and [regional DOH advice reported by PIA](https://pia.gov.ph/features/dohs-advice-vs-rabies-after-animal-bites-wash-immediately-then-vaccinate/) on gauze before approving either translation.

**2026-12-28 · M2 · R03 · G01–G04** · The [wash timer](DESIGN_SYSTEM.md#g01g04-wash-timer) uses a single elapsed-time deadline. A visible countdown keeps the display awake and accounts for time away from the app. Stop, Back and outside tap exit. G04 reports elapsed time and leaves F04 unanswered. [Verification](Testing.md#g01g04-wash-timer). Clinical review remains open. Continue with M.01 using published posts by locale and explicit empty and offline states.

**2026-12-28 · M2 · R03 · M.01** · The Health Office feed is reachable from Home and Guide. Both languages read public Supabase releases and open the current linked guide. No live releases were available during [verification](Testing.md#m01-health-office-posts). The wash timer and feed were committed separately as `bba31dc` and `e6b834e`.

**2026-12-28 · M2 · R03 · M.02 and M.03** · Guide opens Do’s and don’ts and Myths vs facts. Posts retain the linked release ID. [Design and behavior](DESIGN_SYSTEM.md#m02-and-m03-guide-topics) · [Screenshots and checks](Testing.md#m02-and-m03-guide-readers). Commits `d9020fc`, `96aeca7` and `2603053` include the readers, withdrawal handling and restoration after an offline retry. Live EN and FIL topic lists were empty. The examples are available in debug pending clinical review. Start step 3.5 with D01 animal selection. Keep clinical decisions gated on review.

**2026-12-28 · M2 · R02 · D01–D07** · [Bite checker](DESIGN_SYSTEM.md#d01d07-bite-checker) opens from Home or either Guide reader in debug. Commits `1fea83e` and `c9a4b73` add the in-memory questionnaire, non-classifying exits and tests. Commit `ab26bab` keeps the first-aid message readable at large text sizes and clarifies how to correct a saliva answer. [Checks and screenshots](Testing.md#d01d07-bite-checker). A clinician and language reviewer must still review the rule set and both locales before enabling categories. Continue independent work with the B1.01 center list.

**2026-12-28 · M3 · R04 · B1.01** · Commits `31a154d`, `d90749e`, `512887a` and `fd52c70` implement the directory. Centers opens from Home, Guide and Health Office posts. Search and filter the public Supabase directory by saved or temporary town, ABTC/RHU and Manila hours. Expand a clinic for its address and verification date. Local filters do not overwrite the saved Home town. Follow [B1.01 verification](Testing.md#b101-centers-list) for what was exercised. B1.02 will need a map provider and verified public pins. A public search on Google Maps is available in the meantime.

**2026-12-29 · M3 · R04 · B1.02** · Commits `106d65d`, `2b9b055`, `6ade126` and `e151240` add the [Centers Map](DESIGN_SYSTEM.md#b102-centers-map). List and Map share filters and selection. Nearby verified pins open a chooser on a bundled regional map. The live directory returned zero verified rows. [Checks and screenshots](Testing.md#b102-centers-map) cover synthetic clinics and empty results. Continue with B1.03 location options.

**2026-12-29 · M3 · R04 · B1.02 enhancement** · Commits `8e8bc31`, `779ce2d`, `feb5a81` and `576d8d1` add Google Maps SDK for Android with the regional fallback. [Verification](Testing.md#b102-google-maps-enhancement) covers a real offline MapView and simulated successful loading. This integration was superseded by MapLibre. The public directory returned zero verified clinics. Next is B1.03 location options.

**2026-12-29 · M3 · R04 · B1.02 MapLibre** · Commit 5ad756f switches the embedded street layer to MapLibre and public OpenStreetMap tiles without billing or keys. Keep the Natural Earth overview for offline use and confirmed external search as a separate action. [Verification](Testing.md#b102-maplibre-and-openstreetmap) covers real tiles, pan and zoom, selected pins, simulated disconnection and the empty directory. The public read returned zero verified clinics. Recheck published pins when available. Next is B1.03 location options.

**2026-12-29 · M3 · R04 · B1.02 Pangasinan-only map** · Commits 3be4d5f, 05a0c3a and 77f55da restrict the map to Pangasinan, including Dagupan and islands. The app starts with local labels and opens live streets on zoom. One tap recenters the map. The offline map retains the current selection. Commit 1cad158 moves the attribution away from southern pins on compact screens. Addresses remain in the list when a pin falls outside the approximate border. See the [implementation plan](superpowers/plans/2026-12-29-pangasinan.md) and [emulator checks](Testing.md#b102-pangasinan-only-map). The public directory contained zero verified clinics. Recheck real pins when published. Next is B1.03 location options.

**2026-12-29 · M3 · R04 · B1.03 Location Options** · Commits 2ed33b3, c90900c and 6703beb add [Search area](DESIGN_SYSTEM.md#b103-location-options) to Centers List and Map. Choose a town or request an approximate suggestion. Apply changes the area, Back discards the draft and View all clears Centers filters. The Home town remains unchanged. The [plan](superpowers/plans/2026-12-29-location-options.md) and [API 37 checks](Testing.md#b103-search-area) cover permission denial, manual search, an emulated fix matched to Dagupan City and offline fallback. Commit 04f0d60 keeps the chosen area when Android restores the picker first. See the [additional regression tests](Testing.md#search-area-restoration-after-code-review). The public directory listed 48 cities and towns and zero verified clinics. B1.04 Clinic Search is next.

**2026-12-29 · M3 · R04 · B1.04 Clinic Search** · Commit b614aa9 opens the [clinic search sheet](DESIGN_SYSTEM.md#b104-clinic-search) from List. Type part of a town or clinic to preview matches. Show results returns to the shared list and map filters. Clear removes the query. Clear filters leaves the Home town alone. The Map shortcut still confirms an external search. See the [plan](superpowers/plans/2026-12-29-clinic-search.md) and [API 37 checks](Testing.md#b104-clinic-search). These checks used synthetic clinics. Next is B1.05 Centers Offline.

Commit 6defb89 fixes outside dismissal and preserves Open now when retrying stale hours. See [review tests](Testing.md#b104-review-fixes).

**2026-12-30 · M3 · R04 · B1.05–07 Centers options** · Through 05699cc, a failed offline load offers local First aid and retry. The information sheet opens Search area or switches to the Google Maps service picker. Only an explicit service choice opens an external search. See the [plan](superpowers/plans/2026-12-30-center-options.md), [frames](DESIGN_SYSTEM.md#b10507-centers-options) and [checks](Testing.md#b10507-centers-options). Next is B2.01 Clinic details.

**2026-12-30 · M3 · R04 · B2.01–06 Clinic details** · Through dc04eb7, both directory views open the selected public record. The details show availability, dated reports and weekly hours. Dialer and Maps handoffs require confirmation. Eligible ABTCs have local preparation help pending C03. See the [plan](superpowers/plans/2026-12-30-clinic-details.md), [frames](DESIGN_SYSTEM.md#b20106-clinic-details) and [checks](Testing.md#b20106-clinic-details). Next is B3.01–05 Directions.

**2026-12-30 · M3 · R04 · B3.01–05 Directions** · [Directions](DESIGN_SYSTEM.md#b30105-directions) opens from all five clinic states. The user confirms the clinic name and town before an external Google Maps search. Missing handlers keep the sheet open. Stale or withdrawn listings cannot launch a search. [Plan](superpowers/plans/2026-12-30-directions.md) · [Checks](Testing.md#b30105-directions). Live provider and directory checks are still open. Next is M4 · H01–H08.


**2026-12-31 · M3 · R04 · Updated locator** · The [frame comparison](CENTERS_PARITY.md) supersedes the B2 and B3 layouts. Mapped areas, published 24-hour schedules, route steps, follow and contact sheets use the shared directory. Devices can switch to the regional fallback when street tiles fail. The [hosted directory](CENTERS_DATA.md) matches the review CSV. All 75 are public listings with no intake privileges. The [call sheet](CENTERS_CALL_LIST.md) covers 45 missing points, 53 missing schedules, contact gaps and 42 pending renewals. Check the two new facility entrances before treating them as gates.

**2026-12-31 · R01 and R04** · The Android locator now uses one vector basemap with its own day and night colors, the original app palette elsewhere, an inset-aware preview and shared stock visibility. Onboarding step icons use 44 dp tiles. Live stock still requires a verified clinic report. Verify heading accuracy on physical hardware.
