> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Android architecture

**Current code** · One `:app` module, [MainActivity](../../../app/src/main/java/com/rabicheck/app/MainActivity.kt), [activity_main.xml](../../../app/src/main/res/layout/activity_main.xml), Material DayNight and the [splash layout](../../../app/src/main/res/layout/view_splash.xml). The Activity inflates `ActivityMainBinding`. During A01, system bars are hidden and can be revealed by swiping. A02 restores the system bars. The [navigation graph](../../../app/src/main/res/navigation/onboarding.xml) hosts the introduction, tour, first aid, queue dialog, B01, A08, Home, Guide, Quick actions and Ask Rabi. Guide sits above Home on the back stack. The wound_care navigation graph defaults to First aid with a timer shortcut. Its debug override opens WoundCareFragment. WoundCareViewModel saves only the page, keeping the reported washing duration in memory until the guide closes. F01 starts the QuickActionsViewModel countdown in the existing dialog. OnboardingPreferences stores one completion flag locally. HomeViewModel derives the date and greeting from an injectable clock. The two ViewModels expose the current phase or step through SavedStateHandle and StateFlow. AppCompat stores the language choice. The introduction updates its text and language selection in place. MainActivity handles the locale, layout direction and screen layout flags reported together on the first language switch. Other destinations recreate on a locale change. Timing runs only while the introduction is resumed. Home and onboarding share the town picker. Inspect [the catalog](../../../gradle/libs.versions.toml) before adding a library.

**Proposed direction** · Single Activity, XML Fragments, View Binding, Navigation Component, ViewModels, Kotlin coroutines and Flow. Start with constructor injection and a small application container. Introduce a use case only for shared or complex rules. [Supabase Postgres](SUPABASE.md) is the selected database. The hosted public towns read is verified. Private endpoints and account access are pending.

## Dependency direction

```text
User action → Fragment → ViewModel → use case when needed → repository
                 ↑           ↑                                  ↓
            render state ← UiState                     local or remote source
```

1. The Fragment owns widgets, focus, navigation, permission launchers and external intents. It forwards user actions and renders state.
2. The ViewModel owns screen state and coordinates work. Expose a read-only `StateFlow<UiState>`. Keep mutable state private. Use immutable data classes, typed actions or named methods, and explicit loading, empty, ready, stale and failure cases where relevant.
3. Pure Kotlin rules handle branching, validation and status projection. Their inputs are domain values and injected clocks. Keep Android classes and localized strings out of these rules.
4. Repositories own reads, writes, conflicts and freshness. Map network DTOs and storage rows into domain types at this boundary. Keep raw exceptions, transport codes and provider output away from views.

Use [Android architecture recommendations](https://developer.android.com/topic/architecture/recommendations) for separation of concerns. This project uses XML Views.

## Source tree and injection

Keep a single `:app` module. Organize by layer, then use the same feature name under `ui/` and `viewmodel/`. The current directory example contains a state contract and a real ViewModel with no Fragment or layout. Introduce home, checker, guide, centers, summary, referral, chat, observation and settings when their first callers land.

```text
app/src/
├── main/
│   ├── java/com/rabicheck/app/
│   │   ├── MainActivity.kt                       View Binding host
│   │   ├── ui/onboarding/                      XML fragments and dialog
│   │   ├── viewmodel/onboarding/               Introduction and tour state
│   │   ├── ui/towns/TownDirectoryUiState.kt     observable rendering contract
│   │   ├── viewmodel/towns/TownDirectoryViewModel.kt
│   │   ├── data/
│   │   │   ├── model/Town.kt                    immutable app model
│   │   │   ├── repository/
│   │   │   │   ├── TownRepository.kt            read contract
│   │   │   │   └── RemoteTownRepository.kt      validation and mapping
│   │   │   └── remote/TownDto.kt                transport model
│   │   ├── di/TownDirectoryFactory.kt           constructor wiring
│   │   └── utils/DirectorySearch.kt             pure prefix comparison
│   ├── res/
│   │   ├── layout/{activity_main,fragment_*,dialog_queue,view_*}.xml
│   │   ├── navigation/onboarding.xml
│   │   ├── values-b+fil/
│   │   ├── values/{colors,dimens,strings,styles,themes}.xml
│   │   ├── values-night/{colors,themes}.xml
│   │   └── drawable/, mipmap-*/, xml/
│   └── AndroidManifest.xml
├── debug/res/                                  First aid preview
├── debug/java/com/rabicheck/app/data/repository/FakeTownRepository.kt
├── test/java/com/rabicheck/app/
│   ├── MainDispatcherRule.kt
│   ├── data/repository/RemoteTownRepositoryTest.kt
│   └── viewmodel/towns/TownDirectoryViewModelTest.kt
├── testDebug/java/com/rabicheck/app/di/TownDirectoryFactoryTest.kt
└── androidTest/java/com/rabicheck/app/LauncherTest.kt
```

### Bite checker

The debug navigation graph starts BiteCheckerFragment from Home or a standalone or linked Guide topic. A fragment-scoped CheckerViewModel holds only the current in-memory draft. It survives recreation and visits to help. Closing the checker releases it. Process death starts an empty questionnaire. The app never writes these answers to a Bundle, database, log or network request.

Step controls which answers are valid. Repeating the same parent retains prior selections for correction. Changing an earlier answer clears its dependents. Saliva requires clarification. Eyes, nose or mouth skip the skin-area screen. Unsupported animals exit before contact. The assessment screen never infers a category. The release graph resolves to First aid and has no checker implementation. Require clinical review before adding any classification.

### Health Office feed

Home and PostsFragment use an activity-scoped PostsViewModel with a fresh locale-specific request on screen start. PostsRepository validates the public releases and maps them to immutable post and guide models. A RecyclerView renders the cards and loading, pagination, error or empty state. The reader receives only the topic and guide ID, then resolves the current guide. No post, guide or user record is stored on disk. The first aid shortcut works independently of this request.

GuideTopicFragment collects a cold reader flow from PostsViewModel while started. The standalone route selects the first valid current ADVICE or MYTHS guide in server order for the requested language. A post passes its exact guide ID. Invalid item kinds and unpaired claims are skipped. The reader requests a fresh release on retry and foreground return, and every 60 seconds while a guide is visible. An earlier expiry removes the content even if a refresh is still pending. The optional debug preview is available only from a standalone topic when a release cannot be loaded.

### Swap the data source without changing a screen

1. The default `townDirectoryFactory()` supplies a Supabase-backed RemoteTownRepository. Tests can inject a different TownRepository. The ViewModel loads on creation. `uiState` starts in Loading and produces Ready, Empty or Unavailable. The ViewModel accepts `onQueryChanged` and `retry`. It filters the loaded directory locally and reapplies the current query after a retry. Ready with no matches differs from Empty, which means the directory itself is empty. The UI state contains only renderable data.
2. In debug or testDebug, supply `FakeTownRepository` with READY, EMPTY or OFFLINE. The fixtures use synthetic IDs. A debug composition root will provide the fake to the first actual Fragment. The splash has no data dependencies. Tests inject both variants directly.
3. The [Supabase source](SUPABASE.md) fetches only public town IDs and names on Dispatchers.IO, maps display_name to displayName and reports request and decoding failures as IOException. Cancellation propagates. The adapter rejects blank fields and duplicate IDs. It defines no URL or JSON schema and makes no call on its own.
4. Keep the actual backend binding in the appropriate build source set. Never reference debug classes from main. Keep a feature unavailable when release has no approved data source. Test identical state contracts against fakes and adapters before connecting to staging. Retain synthetic data in tests.
5. Add feature-specific contracts as needed. A submit action has different retry and consent rules from a directory read. Model these outcomes explicitly. Add `data/local/` only after storage review. Keep `utils/` limited to small, pure functions.

### XML and lifecycle

Use a single Activity and Navigation Fragments once navigation is needed. Bind each Fragment view once, render through `viewLifecycleOwner.repeatOnLifecycle(STARTED)` and release the binding at `onDestroyView`. Keep mutable state private to the ViewModel. Use named action methods. A ViewModel never retains a Context, Fragment, View or binding. Bind list items with stable IDs. See [Views architecture](https://developer.android.com/topic/architecture/views/recommendations-views), [View Binding](https://developer.android.com/topic/libraries/view-binding), [StateFlow](https://developer.android.com/kotlin/flow/stateflow-and-sharedflow) and [build variants](https://developer.android.com/build/build-variants).

B1.01 pairs `ui/centers/CenterListFragment.kt` with `viewmodel/centers/CenterListViewModel.kt` and `layout/fragment_center_list.xml`. Keep screen state in a pure Kotlin type with no widget references. Share visuals through [design resources](DESIGN_SYSTEM.md). Apply ConstraintLayout relationships and real insets instead of fixed phone dimensions. The Centers list uses ConcatAdapter to keep the search field separate from recycled clinic cards. The graph ViewModel filters the complete public directory and retains the selected ID across recreation.


## Navigation and state ownership

| Scope | State owner | Lifetime and exit |
| --- | --- | --- |
| Launch | Launch ViewModel + preference store | Read completion once. First run offers help. Finish or skip the tour goes to location. Continuing ends setup and removes it from Back. Replay returns to Settings. |
| App shell | MainActivity + NavController | One Home destination, Guide, Summary and Centers. Switch tabs without stacking duplicate roots. + opens a dismissible sheet. Hide dock on focused steps. |
| Checker → first aid → summary | Incident graph ViewModel | Keep one in-memory draft on Back and rotation. Recompute dependent answers. Confirm creates a snapshot. Discard releases the draft. Direct first aid also works without an incident. |
| Centers | Centers graph ViewModel | One query, filter set, selected ID and location choice for list and map. Return a chosen ID to a referral without exporting the patient draft. |
| Referral review | Registration graph ViewModel | Bind one confirmed revision and destination. Edits invalidate consent. Keep raw registration inputs in memory. Once dispatched, recovery belongs to the repository. |
| Tracking | Referral repository | Home, receipt and incident detail observe one versioned record by referral ID. Refresh cannot mutate server status. |
| Chat and pet diary | Independent feature state | Chat ends on explicit close. A separately saved pet log survives deletion of incident history. |

- In Fragments collect state with `viewLifecycleOwner` and `repeatOnLifecycle(STARTED)`. Clear the binding in `onDestroyView`. No Activity, View or binding references in ViewModels.
- Use the navigation back stack for return paths. Dismiss the top sheet first. Prompt before discarding meaningful edits. Preserve the urgent exit.
- Pass minimal non-sensitive routing IDs. Never pass patient objects, credentials or narratives in Bundles, URLs or navigation arguments. Avoid automatic view-state saving for sensitive inputs. Only harmless UI choices belong in saved instance state.
- Rotation must not resend, reconsent or reopen a completed dialog. Render confirmed receipts from state. Navigate once for a user action and guard against the wrong current destination.
- After process death, reopen the latest authorized receipt or reconcile a pending request. If an unsaved sensitive form is lost, explain the reset and ask for re-entry. Never silently restore consent.

## Data and service boundaries

| Boundary | Recommended first implementation | Later integration |
| --- | --- | --- |
| Preferences | AppCompat locale and night mode APIs, one source per setting | DataStore for remaining non-sensitive choices such as tour completion |
| Guidance | Reviewed bundled safety text with version | Published Health Office content with review state, version, locale and expiry |
| Centers | Public Supabase pages, optional foreground position and in-memory route | Recheck providers and routing service capacity before a wider rollout |
| Incidents and observations | In-memory data with synthetic tests | Room is a candidate after an encryption, migration and deletion plan. See [Security](Security.md). |
| Referral | Test state machine and versioned fake responses | Authorized HTTPS API with receipt lookup and retries from [API](API.md) |
| Chat and drafting | Manual summary and explicit unavailable state | Separate service interfaces behind a reviewed server gateway |

Use `viewModelScope` for screen-bound work. Keep repositories safe to call from the main thread, moving blocking I/O to an injected dispatcher. Cancel stale searches. Propagate cancellation. Never convert a cancelled referral request into a confirmed failure. Retry safe reads with bounds and user feedback. No scheduled background submission of health data.

Use a monotonic clock for elapsed washing time across rotation and backgrounding. Reconcile interruption after reboot without certifying a completed wash. Use server instants for submitted events, device locale for presentation and `Asia/Manila` for clinic schedules and diary dates. Inject clocks to test rollover.

## First implementation sequence

1. Keep the current wrapper and build settings. Use View Binding in each new Fragment. Add only the missing Navigation, Fragment and Lifecycle libraries needed by the first screens via the catalog.
2. Establish semantic themes, EN/FIL resources and one inset owner. If bottom controls start handling IME or navigation bars, remove duplicate padding at the root.
3. Wire the welcome, help shortcut, town choice and Home paths. Exercise Back, replay and recreation before adding complex flows.
4. Follow the town directory example when adding the next repository. Start with in-memory tests. Integrate persistent or remote data only when the relevant [decision](Roadmap.md) is settled.

For a significant change record the reason, affected requirement, alternatives, consequences, migration and test in the roadmap or a linked decision record. Keep the package tree and dependency list accurate as the code evolves.

## B1.02 map rendering

CenterListViewModel holds the shared filters, chosen clinic and TripState in memory. The read-only directory includes both sourced LISTED facilities and independently VERIFIED clinics. CenterRepository requires a dated HTTPS source on a listing and rejects unknown status codes. Only verified records can contribute live hours, vaccine or intake. Address search includes barangay text. Pins need a numeric pair in Pangasinan. A missing or rejected point leaves the clinic in List. A failed refresh hides pins and discards a pending route.

CenterMapView draws a local equirectangular overview, using 16°N as the standard parallel. MapViewport fits the full province and groups intersecting 48dp touch targets. TripDrawing projects the returned road geometry and the foreground position onto either map. The overview covers the whole province with or without pins. Geographic names provide orientation only. The regional data requires no tile provider, API key or location permission.

The raw resource pangasinan_map.txt contains three path layers in thousandths of a degree from 120°E, 16°N. The source is [Natural Earth](https://www.naturalearthdata.com/about/terms-of-use/), public domain, 1:10m [land 5.1.1](https://naturalearth.s3.amazonaws.com/10m_physical/ne_10m_land.zip) and [roads 5.0.0](https://naturalearth.s3.amazonaws.com/10m_cultural/ne_10m_roads.zip). The local extractor `docs/reference/centers-map/build-base.cjs` expects unzipped land/ and roads/ folders in its working directory. Run it with Node and the output path as its sole argument. It retains regional geometry, splits major highways from other roads and rounds vertices. There are no clinic locations in the basemap.

### MapLibre and OpenStreetMap

MapLibre Native for Android (OpenGL) reads a local day or night style and requests public OpenStreetMap raster tiles. The regional CenterMapView sets the section height. A resumed map session starts on a validated connection and keeps the regional map usable until the renderer has received a tile and completed a frame. The initial timeout is 12 seconds. A tile error, renderer failure or disconnection restores the fallback. Switching to List or pausing also disposes the native view. Refresh, reconnecting or reopening Map starts a fresh attempt.

Both renderers share the filtered points, 48 dp marker views, group chooser, selection and caption. MapLibre starts at an overview sized to the view. The zoom floor adapts on resize. An opaque polygon with 125 holes conceals the exterior. On idle, snap an off-land focus to the nearest outline and restore the whole province at minimum zoom. The same labeled overview covers the live street layer at that scale. Zooming reveals OSM tiles. The overlay projects and groups the visible points again when camera movement ends. Tapping a search result focuses its pin. A new route fits the returned points. The nearest group gets a blue outline. External Google Maps search remains an independent user-confirmed action.

### Pangasinan coverage

The app carries pangasinan.geojson and pangasinan-credit.txt as Java resources. The input is [geoBoundaries PHL ADM2](https://www.geoboundaries.org/api/current/gbOpen/PHL/ADM2/) from NAMRIA, PSA and OCHA Philippines (2020) under [CC BY 3.0 IGO](https://creativecommons.org/licenses/by/3.0/igo/). The extraction retains all 125 exteriors from shape 2640588B43628149657030. Shapely topology-preserving simplification at 0.00012 degrees and six-decimal precision produced 6,163 vertices. Validate all rings and territory on each update. This is a visual approximation. Borderline clinics can still be found in List.

### B1.03 Search area

CenterAreaFragment is a separate Navigation destination with a fragment-scoped LocationViewModel. It copies the current town into a temporary choice and reuses TownPickerDialog. This path has no TownPreferences writer. Apply calls CenterListViewModel.chooseTown, View all calls clear, and Back pops the destination without updating either filter. The directory retains its original list or map mode and checks whether the selected ID is still visible.

The Search area crosshair uses the existing foreground coarse permission, DeviceTownLookup and 20-second timeout. The lookup runs only on request. Missing or ambiguous matches leave the last selection intact. Opening the picker or leaving the screen cancels pending work. No background service, location history or new dependency is involved.

### Center location and routing

The directory and map never start location on entry. CenterLocation asks for foreground permissions after a tap. ClinicLocation listens while the screen is active and removes its listener when collection ends. Approximate location can sort clinics. The car route needs a precise fix within 100 metres. The user must accept the destination and provider notice for each new trip.

CenterListViewModel keeps the current position, destination and road out of saved state. It cancels requests on clear, exit, withdrawal and changes to the selected listing. RoadRoute measures straight-line distances locally. It checks the distance to each segment before rerouting. A new request requires at least 75 metres of movement and deviation greater than both 75 metres and twice the reported error.

OsrmClient reads BuildConfig.OSRM_BASE_URL, sends only coordinates and route options, disables redirects and retries, and serializes calls with one second after completion. TripDrawing renders the returned GeoJSON LineString. Route metrics come from OSRM. A failure leaves the user a retry and a Google Maps link that contains only the destination. Without a pin the same sheet offers a public address search.
