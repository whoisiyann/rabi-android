> **Archive** · Historical reference only. Use the [current guides](../README.md) for decisions, safety rules and implementation status.

# RabiCheck

RabiCheck helps people in Pangasinan find first aid information and bite centers after a dog or cat bite or scratch.

Start with the [project requirements](docs/PRD.md), [development plan](docs/PLAN.md)
and [milestone log](docs/Roadmap.md). The [documentation guide](docs/README.md)
links to the design, database, implementation and testing notes.

## Project Overview

The app appears as **Rabi** on Android. You can open first aid before finishing setup. You can also choose a town without giving location access. The app supports English and Filipino, with light and dark themes.

The phone remembers whether you finished setup and which town you chose. Supabase supplies the public town list, clinic directory, Health Office posts and guides. The Android app only reads this data. It does not send your bite checker answers or Ask Rabi draft to Supabase.

## Clinic data and staff access

Use the ordered [Supabase migrations](../../supabase/migrations) to set up the current directory. The earlier full SQL and MySQL exports are historical snapshots. The Android app reads `list_centers` with a publishable key. The separate RabiCheck site has a `/portal/` entry for confirmed staff and admin accounts. Configure it with the same project using `node configure-portal.mjs <path-to-supabase.local.properties>` from the site checkout.

Public listings carry source information. A listing alone does not grant a login, confirm a vaccine report or enable referrals. Use [initial oversight](../../database/review/initial_oversight.sql) only for an approved first appointment. An operator then reviews a clinic, verifies and publishes it, and assigns an existing confirmed staff account to that ABTC. A published clinic links to an exact match on town, type and normalized name. Review aliases separately. Staff use `staff_report_vaccine` with the current clinic version. Reports expire after 24 hours. The public list never includes the reporter's identity.

Open [RabiCheck_ERD_DB.vuerd.json](../../supabase/RabiCheck_ERD_DB.vuerd.json) in ERD Editor. Run `node database/generate-erd.mjs --check` with the migrated local Docker stack to check the diagram. Omit `--check` to regenerate it. Update the positions in the generator before regenerating a custom layout. The diagram includes the Auth reference key only. Table comments preserve expression and partial index definitions that the editor cannot model directly.

Run `supabase test db` locally for the database checks. The [clinic portal tests](../../supabase/tests/database/clinic_portal.test.sql) use synthetic rows and roll back the transaction.

## Key Features

Search by filename in Android Studio to follow a feature. Most Kotlin files are under `app/src/main/java/com/rabicheck/app/`.

| Feature | What it does | Files to open |
| --- | --- | --- |
| Welcome and tour | Choose a language, take a four-step tour or skip it. | `IntroductionFragment.kt`, `TourFragment.kt` |
| First aid | Show local instructions and open Rabi Map in Centers. | `FirstAidFragment.kt`, `view_aid_steps.xml` |
| Town selection | Pick a town or match an approximate location to one published town. | `TownPickerDialog.kt`, `DeviceTownLookup.kt`, `TownMatcher.kt` |
| Home | Show the saved town, greeting, date and the first available post title. | `HomeFragment.kt`, `HomeViewModel.kt` |
| Bite centers | Search by clinic, town or address. Check sources, hours and straight-line distance. Only verified clinics can have dated vaccine reports. | `CenterListFragment.kt`, `CenterListViewModel.kt`, `Center.kt` |
| Clinic details and contact | Review the selected record, confirm the dialer and return to Centers. | `ClinicDetailsFragment.kt`, `ClinicHours.kt`, `ClinicActionDialog.kt` |
| Directions | Show a driving route from a foreground location, with a Google Maps fallback. | `ClinicActionDialog.kt`, `CenterLocation.kt`, `OsrmClient.kt`, `TripDrawing.kt` |
| Directory options | Open first aid offline, change the search area or choose a Google Maps service. | `CenterListFragment.kt`, `CenterOptionsDialog.kt` |
| Clinic map | Group nearby pins, show a local overview and load street tiles when available. | `CenterMapView.kt`, `MapLibreClinicMap.kt`, `MapSession.kt` |
| Health Office | Read posts, follow their sources and open a linked guide. | `PostsFragment.kt`, `PostGuideDialog.kt`, `GuideTopicFragment.kt` |
| Quick actions | Open emergency information, a 15-minute wash timer or a question draft. | `QuickActionsDialog.kt`, `QuickActionsViewModel.kt`, `AskRabiFragment.kt` |
| Debug previews | Try the bite questions and three wound care steps. | `BiteCheckerFragment.kt`, `CheckerViewModel.kt`, `WoundCareFragment.kt` |

Street map credit © OpenStreetMap contributors. Overview roads come from Natural Earth. The Pangasinan outline was adapted from NAMRIA, PSA and OCHA Philippines via geoBoundaries (2020, CC BY 3.0 IGO).

### What is not yet working

| Feature | Status | Current behavior | Where to check |
| --- | --- | --- | --- |
| Sending messages and receiving replies | **not yet working** | Ask Rabi accepts a draft or sample prompt. Send shows a notice and keeps the text. | `AskRabiFragment.kt` |
| Summary, sharing a report and live queue tracking | **not yet working** | The tour explains sharing. Summary has no screen and My queue shows a fixed message. | `HomeNavigationView.kt`, `view_home_cards.xml`, `QueueDialogFragment.kt` |
| Notifications and Settings | **not yet working** | Both Home buttons are disabled. | `view_home_header.xml` |
| Find a bite center and Rabies guide during setup | **not yet working** | These two shortcuts show a notice. Use Centers and Guide after reaching Home. | `GettingStartedFragment.kt` |
| Daily pet check-ins | **not yet working** | The debug 14-day pet observation option shows a notice. | `GuideFragment.kt` |
| Automatic exposure classification | **not yet working** | The debug checker offers next steps without assigning a risk category. | `CheckerViewModel.kt`, `CheckerViews.kt` |

## Tech Stack

| Part | What the project uses |
| --- | --- |
| Screens | Kotlin, XML Views, AndroidX Fragments, View Binding, Material Components and RecyclerView |
| Navigation and state | AndroidX Navigation, ViewModel, SavedStateHandle, coroutines and StateFlow |
| Phone storage | SharedPreferences for setup and town selection, AppCompat for language |
| Public data | Supabase PostgreSQL, PostgREST, Ktor and Kotlin serialization |
| Location and maps | Android LocationManager and Geocoder, MapLibre, OpenStreetMap and a bundled map |
| Build and tests | Gradle wrapper, Android Gradle Plugin, JUnit, coroutine tests, Espresso and Android Lint |

`gradle/libs.versions.toml` lists library versions. `app/build.gradle.kts` shows which libraries the app uses.

## Installation and Setup

1. Open the project folder containing `settings.gradle.kts` in Android Studio. The project has one module named `app`.
2. Install **Android SDK Platform 37** in SDK Manager. Both the compile and target SDK are 37. Use a full **JDK 21** for Gradle and the Java toolchain. The Java source and target settings are both 11.
3. For live data, use a Supabase project with the tables and functions described below. Make a private copy of `supabase.local.properties.example` in the project root. Remove only the final `.example` from the copy’s name. If you already have a copy, keep it. Leave the tracked example blank.
4. Fill in the two values below using the same Supabase project. Sync Gradle and rebuild after changing them. Gradle puts the values in `BuildConfig` when it builds the app.
5. Select the **debug** build variant. Run **app** on an emulator or device with **API 26 or higher**. Look for **Rabi** on the launcher.

| Setting from the example | Value to use |
| --- | --- |
| `SUPABASE_URL` | The project’s HTTPS root address ending in `.supabase.co`, without an API path |
| `SUPABASE_PUBLISHABLE_KEY` | The project’s publishable key starting with `sb_publishable_` |

Keep real values out of Git. Use only a publishable key in the app. You can leave both values empty to try setup and local features. Public data will be unavailable. Supplying just one value or an invalid format fails the Gradle check.

Run the project checks in PowerShell from the project root.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintDebug
```

This builds the debug app, runs local unit tests, compiles release Kotlin and checks the debug build with Lint. Device tests and live Supabase checks run separately.

## Usage

1. **Start the app.** After the splash screen, tap anywhere on the Meet Rabi screen to continue. Pick English or Filipino. Tap **Take a quick tour** or **Skip tour**. **First aid now** is available during setup.
2. **Choose your area.** On **Location & disclaimer**, tap **Allow location**, choose a city or town manually, or tap **Continue** without choosing. On **You’re all set!**, tap **Go to Home**. Future launches go from the splash screen to Home.
3. **Change your saved town.** Tap the town on Home. Open search and type the first letters of a name to search. Choose **All of Pangasinan** before opening search to clear the saved town.
4. **Find a clinic.** Tap **Centers**. In List or Map, search a name, town, barangay or address. Tap a result for the map card or the clinic details if no pin is available. **Show results** keeps the full filtered list or map. Clear filters to search the whole province. Public listings show their source and date. Call before going. A listing alone cannot show a vaccine status or receive referrals.
5. **Try another area.** Tap the town filter, the region heading or **ⓘ → Location options**. Choose a town or use the location button. **Apply selected area** changes the Centers filter. **Back** discards the pending choice. **View all Pangasinan centers** clears all Centers filters. Your Home town stays the same.
6. **Use the map.** Tap a pin or numbered group. Use **Find nearest clinics** to sort by straight-line distance among mapped results. Clinics without pins remain in the list. A blue outline marks the nearest pin or group. Tap the crosshair to center on your location, or use the province button to see the region. You can still search and call without location access.
7. **Read a guide.** Open **Guide** and choose **Do’s and don’ts**, **Myths vs facts** or **Health Office posts**. The Health Office card on Home also opens the feed. A post opens its own linked guide.
8. **Use quick actions.** Tap **+** for **Ask Rabi**, **Wash timer** or **Emergency help**. Tap **Start timer** to begin the countdown. The timer uses elapsed time, so switching apps does not pause it. Finishing the timer does not answer the wash question.

**Contact a clinic.** Tap the phone row or **Contact**. Review the number, then tap **Open dialer**. The phone app waits for you to place the call. If the number is unavailable, check the local health office directory. **Map** returns to Centers. A closed clinic or a report of no stock offers other centers.

**Get directions.** From a pin or clinic details, read the notice before choosing **Show driving route**. OSRM receives your precise location and the clinic point to calculate the road, distance and estimated driving time. If you move away from the road, Rabi requests an updated route. **Clear route** stops sharing. **Open in Google Maps** shares only the destination. For clinics without pins the search uses the available public address, name and town. Check the result before leaving.

**Routing configuration.** The demo server at `https://router.project-osrm.org` has no uptime guarantee. Use `-POSRM_BASE_URL=https://your-routing-host.example` when building with another compatible HTTPS driving service. The host is shown before sharing. Requests have a 15-second network timeout, no automatic retries and at least one second between calls. Confirm service capacity and privacy terms before deployment.

**Directory data.** [Reviewed CSV](../../database/review/centers.csv) · [Generator](../../database/review/generate_centers.py) · [Sourced directory](../../supabase/migrations/20261230060000_list_sourced_centers.sql) · [Initial load](../../supabase/migrations/20261230060100_load_sourced_centers.sql) · [Hospital gate correction](../../supabase/migrations/20261230093500_correct_villaflor_gate.sql). For later releases, generate a new migration. Never edit a deployed migration. Only the official clinic workflow can establish verification, intake and vaccine reports.

An eligible ABTC with an available vaccine report can show **Prepare a nurse summary**. This version shows a preparation checklist. It cannot save a summary, register a patient or join a queue.

**When offline.** If the clinic list has never loaded in this session, tap **Open first aid** to read the local steps. Go back and tap **Try again** when connected. If a refresh fails, previously loaded addresses remain visible with a warning. The regional overview works without street tiles.

**Debug and release differ.** In debug, tap **Start check** on Home. Back lets you change an answer. Changing an earlier answer clears the answers that depend on it. Closing the checker discards the draft. In Guide, **Wound-washing guide** opens a three-step preview. In release, Home’s check button is disabled and the Guide routes for the checker and wound care open **First aid**.

## Architecture

### Folder Structure

The app combines `main` with either `debug` or `release`. Start in `app/src/`.

```text
app/src/
├── main/                            # Shared app code and resources
│   ├── AndroidManifest.xml          # Launcher and permissions
│   ├── java/com/rabicheck/app/      # Kotlin code
│   │   ├── MainActivity.kt          # Hosts the screens
│   │   ├── ui/                      # Screens and dialogs
│   │   │   ├── onboarding/          # Welcome, tour and first aid
│   │   │   ├── home/                # Home and quick actions
│   │   │   ├── towns/               # Town picker
│   │   │   ├── centers/             # Clinic list and map
│   │   │   ├── guide/               # Guide menu and topics
│   │   │   └── posts/               # Health Office posts
│   │   ├── viewmodel/               # Screen state and actions
│   │   ├── data/                    # App data
│   │   │   ├── model/               # Towns, clinics, posts and guides
│   │   │   ├── location/            # Location lookup and town matching
│   │   │   ├── repository/          # Data checks and saved preferences
│   │   │   └── remote/              # Supabase requests and responses
│   │   ├── di/                      # Town directory setup
│   │   └── utils/                   # Town name search
│   ├── res/                         # Android resources
│   │   ├── layout/                  # XML screens and reusable views
│   │   ├── navigation/              # Screen destinations and actions
│   │   ├── values/                  # English text, colors and styles
│   │   ├── values-b+fil/            # Filipino text
│   │   ├── values-night/            # Dark theme resources
│   │   └── raw/                     # Local overview map
│   └── resources/                   # Province boundary and credit
├── debug/                           # Preview screens and fake town data
├── release/                         # First aid fallback and empty previews
├── test/                            # Local unit tests
├── testDebug/                       # Tests that use debug code
└── androidTest/                     # Device and emulator tests
```

### Startup flow

1. `AndroidManifest.xml` starts `MainActivity.kt`. View Binding connects the activity to `activity_main.xml`.
2. The layout holds a `NavHostFragment`, the container that switches screens. It reads `res/navigation/onboarding.xml` and opens `IntroductionFragment.kt`.
3. `IntroductionViewModel.kt` starts at the splash screen. A tap or a 1,050 ms delay advances it. The Fragment checks `OnboardingPreferences.completed` when it reaches the Meet phase.
4. If setup is complete, the app opens Home. Otherwise it shows Meet Rabi, then Welcome after a tap. The tour and Skip paths both lead to location setup.
5. Tapping **Go to Home** in `GettingStartedFragment.kt` saves completion. `openScreen()` in `OnboardingViews.kt` removes setup screens from the Back history.

### Who handles each screen?

A Fragment shows the screen and receives taps. A ViewModel keeps the latest screen data. A repository checks or saves data. The last column shows where the data comes from. A dash means there is no separate component for that job.

| Screen | ViewModel | Repository or preferences | Data source |
| --- | --- | --- | --- |
| Introduction | `IntroductionViewModel` | `OnboardingPreferences` | Saved phase and local completion flag |
| Tour and queue explanation | `TourViewModel` for the tour | — | Saved step and XML text |
| Getting started | — | `OnboardingPreferences` | SharedPreferences |
| First aid and Guide menu | — | — | Local XML text and navigation |
| Location | `LocationViewModel` | `RemoteTownRepository`, `TownPreferences` | `DeviceTownLookup`, Android Geocoder and `SupabaseTownSource` |
| Town picker | `TownDirectoryViewModel` | `RemoteTownRepository` | `SupabaseTownSource` |
| Home | `HomeViewModel`, `PostsViewModel` | `TownPreferences`, `PostsRepository` | Device clock, saved town and `SupabasePostsSource` |
| Health Office posts and guide readers | `PostsViewModel` | `PostsRepository` | `SupabasePostsSource` |
| Centers list, clinic search and map | `CenterListViewModel` | `CenterRepository`, `TownPreferences` | `SupabaseCenterSource`, saved town, bundled map and online tiles |
| Search area | `CenterListViewModel`, `LocationViewModel` | `TownPreferences`, `RemoteTownRepository` | Saved town, current filter, location and town directory |
| Quick actions and timer | `QuickActionsViewModel` | — | Saved panel, deadline and elapsed time |
| Ask Rabi | `AskDraftViewModel` | — | Draft in memory and local prompts |
| Bite checker in debug | `CheckerViewModel` | — | Answers in memory |
| Wound care in debug | `WoundCareViewModel` | — | Saved step and manual answer in memory |

Home and the readers share one `PostsViewModel` through the activity. Centers and Search area share one `CenterListViewModel` through the navigation graph. Search area keeps a separate pending town until the user taps Apply.

## How the app talks to Supabase

`PublicClient.kt` builds one client the first time a request needs it. It reads the two settings from `BuildConfig` and installs PostgREST, the part that sends database requests. Missing values cause an `IOException` with the message `Supabase is not configured`.

An **RPC** (remote procedure call) lets the app run a database function by name. The app sends the inputs. PostgreSQL runs the function and returns JSON, a text format for lists and named values. For towns, the app asks a table directly for two columns.

### Follow one request through Centers

1. **Open the screen.** When `CenterListFragment.kt` starts, it reads the Home town from `TownPreferences` and calls `model.open(preferences.selected)`.
2. **Start the load.** In `CenterListViewModel.kt`, `open()` applies any change to the saved town and calls `refresh()`. The ViewModel marks the screen as loading and starts a coroutine. It ignores a second refresh while one is running.
3. **Request the first page.** The default loader is `CenterRepository.load()`. It starts at offset `0` and calls `SupabaseCenterSource.page(0)`. An offset counts how many rows to skip.
4. **Send the request.** `SupabaseCenterSource.kt` calls `list_centers` with only `p_cursor`. The search text, chosen town and phone location stay out of this request.
5. **Read the database.** `public.list_centers` calls `internal.list_centers`. It combines verified clinics from `private.directory` and published source records from `private.center_listings`. A linked or matched listing is suppressed. Each row includes `listingStatus`. `LISTED` rows have no verification time, vaccine report or referral eligibility.
6. **Return a page.** The database sorts by clinic name and ID. It returns up to 50 rows in `items` plus `nextCursor`. A full page returns the next offset. A shorter page returns `null`.
7. **Build the clinic list.** The repository reads each row as a `CenterDto` and converts valid rows to `Center` objects. It skips sample and unreadable rows, keeps one clinic per ID and follows the cursor until it is `null`. A missing or incorrect cursor, or a nonempty result with no usable clinics, causes an error.
8. **Update the screen.** The ViewModel filters the list on the phone and checks hours using Manila time. It publishes `CenterListState` through `StateFlow`. The Fragment reads that state, passes rows to `CenterAdapter.kt` and shows pins for clinics with valid coordinates inside Pangasinan.

For example, with 52 matching database rows, the first request skips 0 and returns 50. The second skips 50 and returns 2. With exactly 50 rows, the second request returns an empty page. Both cases finish when `nextCursor` is `null`.

### Every Supabase call made by the Android app

| Call and Kotlin file | What the app sends | What comes back | What happens on error |
| --- | --- | --- | --- |
| RPC `list_centers` in `SupabaseCenterSource.kt` | `p_cursor` starting at 0 | `items` with clinic details, hours, coordinates and vaccine data, plus `nextCursor` | A failed first load shows **No internet connection** when offline or **Can’t load clinics** for a service error. A failed refresh keeps previous addresses in memory, labels them as previously loaded, hides pins and marks hours and supply as unconfirmed. |
| RPC `list_posts` in `SupabasePostsSource.kt` | `p_locale` and `p_cursor` | Up to 50 posts, newest first, with text, source details and a linked guide ID | The feed offers **Try again**. A later page failure keeps posts already loaded. |
| RPC `list_guides` in `SupabasePostsSource.kt` | `p_locale`, `p_topic` (such as `ADVICE` or `MYTHS`) and `p_cursor` | Up to 50 guides, newest first, with instructions and sources | A failed request offers a retry. A successful search with no usable guide shows a missing guide message. |
| Table `towns` in `SupabaseTownSource.kt` | Select `id` and `display_name`, ordered by `display_name` ascending | Published Pangasinan towns. `TownDto.kt` maps `display_name` to `displayName`. | Request or decoding errors reach the picker as unavailable. Blank fields or duplicate IDs also fail the load. An empty list has its own message. |

`PostViews.kt` chooses `fil` for Filipino and `en` otherwise. `PostsRepository.kt` checks language, dates, sources and content. A full page of 50 rows allows another request. Even unreadable rows count toward the next offset. A standalone topic takes the first valid guide. For a linked post, the repository checks the guide ID on the phone. The guide ID is never part of the RPC inputs.

The RPC sources turn request failures into `IOException`. The town source also uses `IOException` for database and decoding errors. They rethrow `CancellationException` so stopping a request does not display a connection error.

To follow the SQL, look under `supabase/migrations/`. The files below define the Android reads.

| SQL file | What to find |
| --- | --- |
| `20261226145459_create_public_towns.sql` | Readable columns and the rule for published towns |
| `20261227080200_secure_rabicheck_operations.sql` | The three public functions and their internal queries |
| `20261227101500_clarify_clinic_and_referral_schema.sql` | The `private.directory` and `private.releases` views |

## Debugging Guide

Start with the exact message on the screen. In Android Studio, click beside a line number to set a breakpoint, then run **Debug**. Use test data and keep keys and personal details out of logs.

| Problem | Likely cause and first check | File to inspect |
| --- | --- | --- |
| Gradle cannot find the SDK or `jlink` | Check for SDK 37 and a full JDK 21. | `app/build.gradle.kts`, `gradle/gradle-daemon-jvm.properties` |
| Build fails after adding Supabase values | One value is missing or the URL or key format is wrong. Compare the setting names and rebuild. | `supabase.local.properties.example`, `app/build.gradle.kts` |
| All public data fails to load | Both settings may be blank or the device may be offline. Check the connection and whether the client can start. | `PublicClient.kt` |
| Welcome no longer appears | The device has the completion flag. Check `completed` when the introduction reaches Meet. | `IntroductionFragment.kt`, `OnboardingPreferences.kt` |
| Location cannot find a town | Permission may be denied, the 20-second wait may have expired or the address may have no unique match. Try the manual picker. | `LocationViewModel.kt`, `DeviceTownLookup.kt`, `TownMatcher.kt` |
| A town search finds nothing | The picker matches the start of a name. Clear the search and try the first few letters. | `TownDirectoryViewModel.kt`, `DirectorySearch.kt` |
| **No matching clinics** | The directory loaded, but the current filters exclude all rows. Clear the filters. | `CenterListViewModel.kt` |
| **No clinics listed yet** | The database returned an empty directory. Check the first page and the publication rules. | `CenterRepository.kt`, `SupabaseCenterSource.kt` |
| **Previously loaded clinics** | Refresh failed. Retry before relying on the hours or supply display. | `CenterListViewModel.kt`, `CenterAdapter.kt` |
| A clinic appears only in List | Coordinates may be missing or outside the province. A failed refresh also hides pins. | `CenterRepository.kt`, `Pangasinan.kt` |
| Only the overview map appears | Zoom in. The overview also stays visible if the connection fails or the street layer takes over 12 seconds to load. | `MapSession.kt`, `MapLibreClinicMap.kt` |
| A post or guide is missing | Check the selected language, linked ID, sources and expiry date. | `PostViews.kt`, `PostsRepository.kt` |
| **Start check** is disabled | Check the build variant. The checker runs only in debug. | `HomeFragment.kt`, `FirstAidFallback.kt` |

### Practice tracing a clinic request

Set a breakpoint at `val page = fetch(offset)` in `CenterRepository.kt`. Open Centers and step over that line. Inspect `offset`, `items` and `nextCursor`. Then pause in `CenterListViewModel.kt` at the end of `render()`. Compare `directory.size` with `rows.size` after filtering. This tells you whether the records disappeared during loading or filtering.

For a repeatable example, run `CenterRepositoryTest.kt` for paging and invalid data, or `CenterListViewModelTest.kt` for filters and failed refreshes. These tests use sample data. The separate device test `SupabaseTownTest.kt` skips its live request unless the test argument `liveSupabase` is set to `true`.

## Possible Defense Questions

**Why does one activity handle many screens?**

`MainActivity` holds the navigation container. Each Fragment handles the buttons and layout for its own screen.

**What is the difference between a ViewModel and a repository?**

The repository loads and checks data. The ViewModel decides which data the screen should show. For example, `CenterRepository` reads all pages and `CenterListViewModel` applies the selected town.

**What is StateFlow?**

It holds the latest value. When the ViewModel changes that value, a screen listening to it can update the list, loading indicator or error message.

**Why use suspend and coroutines?**

A coroutine can wait for a result without freezing the screen. A `suspend` function can pause and resume. The Supabase sources use `Dispatchers.IO` for their requests.

**What do `by lazy` and `@Serializable` do?**

`by lazy` delays creating the Supabase client until the first request. `@Serializable` lets Kotlin read JSON into the marked classes.

**What is a DTO?**

A data transfer object describes the fields that arrive from the server. For example, `TownDto` reads the database name and `RemoteTownRepository` checks it before creating a `Town`.

**Why can two searches give different results?**

The town picker checks the first letters. Centers looks for text anywhere in the clinic name, town or address, including a barangay when published. Both ignore capitalization.

**Why can a clinic have an address but no pin?**

A clinic needs a facility point from a source or a separately confirmed pin. The app checks that it lies inside Pangasinan. A clinic without a pin stays in List. Its Directions button offers an address search.

**How do we test without a live database?**

Pass a fake repository or a function that returns sample rows. `TownDirectoryFactoryTest.kt` uses `FakeTownRepository.kt` to test ready, empty and offline results.

**Does the timer prove that the user washed the wound?**

No. It only measures elapsed time. The debug guide records a duration only when the user selects an answer.
