# RabiCheck

RabiCheck helps people in Pangasinan find first aid information and nearby care after a dog or cat bite or scratch. The Android app appears as **Rabi**. Patients and guardians can open First aid before setup, search for a clinic and contact it without sharing their location.

**In development** · Android 8.0+ (API 26) · English and Filipino · Light and dark themes

> **For possible exposure, seek medical care immediately.** Do not wait for the checker, timer, chat or a queue number. RabiCheck cannot diagnose an injury, prescribe vaccines or replace clinical assessment. See [clinical safety and sources](docs/CLINICAL_SAFETY.md#immediate-help).

**Explore** · [Features](#key-features) · [Current limits](#current-limitations) · [Usage](#usage) · [Web dashboard](#web-dashboard) · [Privacy and safety](#privacy-and-safety)

**Develop** · [Tech stack](#tech-stack) · [Run Android](#run-android) · [Architecture](#architecture) · [Supabase](#how-the-app-talks-to-supabase) · [Testing](#testing) · [Debugging](#debugging-guide) · [Documentation](#documentation) · [Defense questions](#possible-defense-questions)

## Project overview

| Who uses RabiCheck | What they need | Where to look |
| --- | --- | --- |
| Patients and guardians | Get immediate help, find an Animal Bite Treatment Center (ABTC) or Rural Health Unit (RHU), and read public guides. | [Android app](app/src/main/) |
| Municipal or city Health Office and system administrators | Verify clinic information, maintain guidance and control staff access. | [Web dashboard plan](docs/web/PLAN.md) |
| Assigned ABTC staff | Keep clinic details current and eventually review submissions and manage arrivals. | [Portal workflows](docs/web/SCREENS.md) |

This repository contains the **Android app**, **Supabase migrations and tests**, and **development guides** for both platforms. The authenticated web portal lives in a separate checkout. The [project proposal](docs/proposal/Y2S2_Project_Proposal.pdf) defines the scope. The [requirements and acceptance criteria](docs/PRD.md#feature-status) track what exists in source.

## Key features

### Android app

Open a linked file to follow a feature in the code. Most Kotlin files live under [com.rabicheck.app](app/src/main/java/com/rabicheck/app/).

| Feature | What it does | Files to open |
| --- | --- | --- |
| Welcome and tour | Choose a language, take a four-step tour or skip it. | [`IntroductionFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/IntroductionFragment.kt), [`TourFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/TourFragment.kt) |
| First aid | Show a local prompt to seek care and open Rabi Map in Centers. Full washing steps are a debug preview. | [`FirstAidFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/FirstAidFragment.kt), [`view_aid_steps.xml`](app/src/main/res/layout/view_aid_steps.xml) |
| Town selection | Choose a town from a loaded list or use optional location matching. | [`TownPickerDialog.kt`](app/src/main/java/com/rabicheck/app/ui/towns/TownPickerDialog.kt), [`DeviceTownLookup.kt`](app/src/main/java/com/rabicheck/app/data/location/DeviceTownLookup.kt), [`TownMatcher.kt`](app/src/main/java/com/rabicheck/app/data/location/TownMatcher.kt) |
| Home | Show the saved town, greeting, date and the first available post title. | [`HomeFragment.kt`](app/src/main/java/com/rabicheck/app/ui/home/HomeFragment.kt), [`HomeViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/home/HomeViewModel.kt) |
| Bite centers | Search by clinic, town or address. Check sources, hours and straight-line distance. Only verified clinics can have dated vaccine reports. | [`CenterListFragment.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterListFragment.kt), [`CenterListViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt), [`Center.kt`](app/src/main/java/com/rabicheck/app/data/model/Center.kt) |
| Clinic details and contact | Review the selected record, confirm the dialer and return to Centers. | [`ClinicDetailsFragment.kt`](app/src/main/java/com/rabicheck/app/ui/centers/ClinicDetailsFragment.kt), [`ClinicHours.kt`](app/src/main/java/com/rabicheck/app/ui/centers/ClinicHours.kt), [`ClinicActionDialog.kt`](app/src/main/java/com/rabicheck/app/ui/centers/ClinicActionDialog.kt) |
| Directions | Request an in-app driving route or open the destination in Google Maps. | [`ClinicActionDialog.kt`](app/src/main/java/com/rabicheck/app/ui/centers/ClinicActionDialog.kt), [`CenterLocation.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterLocation.kt), [`OsrmClient.kt`](app/src/main/java/com/rabicheck/app/data/remote/OsrmClient.kt), [`TripDrawing.kt`](app/src/main/java/com/rabicheck/app/ui/centers/TripDrawing.kt) |
| Directory options | Open first aid offline, change the search area or choose a Google Maps service. | [`CenterListFragment.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterListFragment.kt), [`CenterOptionsDialog.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterOptionsDialog.kt) |
| Clinic map | Group nearby pins, show a local overview and load street tiles when available. | [`CenterMapView.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterMapView.kt), [`MapLibreClinicMap.kt`](app/src/main/java/com/rabicheck/app/ui/centers/MapLibreClinicMap.kt), [`MapSession.kt`](app/src/main/java/com/rabicheck/app/ui/centers/MapSession.kt) |
| Health Office | Read posts, follow their sources and open a linked guide. | [`PostsFragment.kt`](app/src/main/java/com/rabicheck/app/ui/posts/PostsFragment.kt), [`PostGuideDialog.kt`](app/src/main/java/com/rabicheck/app/ui/posts/PostGuideDialog.kt), [`GuideTopicFragment.kt`](app/src/main/java/com/rabicheck/app/ui/guide/GuideTopicFragment.kt) |
| Quick actions | Open emergency information, a 15-minute wash timer or a question draft. | [`QuickActionsDialog.kt`](app/src/main/java/com/rabicheck/app/ui/home/QuickActionsDialog.kt), [`QuickActionsViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/home/QuickActionsViewModel.kt), [`AskRabiFragment.kt`](app/src/main/java/com/rabicheck/app/ui/home/AskRabiFragment.kt) |
| Debug previews | Try the 3-Tap Checker and the interactive wound care steps. No exposure category is assigned. | [`BiteCheckerFragment.kt`](app/src/debug/java/com/rabicheck/app/ui/checker/BiteCheckerFragment.kt), [`CheckerViewModel.kt`](app/src/debug/java/com/rabicheck/app/viewmodel/checker/CheckerViewModel.kt), [`WoundCareFragment.kt`](app/src/debug/java/com/rabicheck/app/ui/guide/WoundCareFragment.kt) |

### Current limitations

| Feature | Status | What users see today |
| --- | --- | --- |
| 3-Tap Bite & Scratch Checker | Debug preview | Choose an animal, contact and body area. The checker can ask for clarification. DOH Category I, II and III results require clinical review. |
| Step-by-step first aid | Partial | The release path shows a care prompt. The [full washing steps](app/src/debug/res/layout/view_aid_steps.xml) are in debug. A separate wash timer is available from quick actions. |
| Clinic information | Partial | Some listings lack confirmed hours, phone numbers or pins. A visible listing alone does not establish accreditation, stock or online intake. |
| AI Incident Summary | Planned | A clinic may show a [preparation checklist](app/src/main/java/com/rabicheck/app/ui/centers/ClinicDetailsFragment.kt). There is no summary editor, generator or saved report. |
| Pre-registration and queue tracking | Planned on Android | The database has submission and receipt functions. **My queue** shows an explanation. The app cannot submit a report, issue a ticket or track a position. |
| Ask Rabi | Local draft only | Examples and typed questions stay on the device. Send shows an unavailable notice. [Gemini access is blocked pending approval](docs/ASK_RABI.md#release-decision). Chat never creates an incident. |
| Setup shortcuts | Pending | **Find a bite center** and **Rabies guide** show a notice on Getting Started. Use Centers and Guide from Home. |
| Notifications and Settings | Disabled | Both Home controls are inactive. |
| Daily pet check-ins | Preview only | The observation option in the debug guide shows a notice. A pet diary is outside the confirmed scope. |

### Web dashboard

The companion site has a Supabase-backed `/portal/` workspace for [authorized staff](#clinic-data-and-staff-access). Its `/login/`, `/admin/` and `/staff/` demo pages use sample data in browser storage. Never enter real credentials or patient details in a demo.

| Role | Implemented in the portal source | Remaining work |
| --- | --- | --- |
| Health Office and Admin | Review listings, create drafts, verify clinics, publish or withdraw them and view supply reports. | Edit and publish reviewed first aid guides and observation tips. |
| Admin only | Assign, disable or restore an existing confirmed work account for a clinic. | Resolve whether the Health Office may also manage assignments. |
| Assigned ABTC staff | Update their clinic’s phone number and report vaccine availability. | Edit hours, review confirmed summaries, verify arrival and manage the queue. |

These are source-level capabilities. The deployed portal version and live clinic data have not been verified.

## Tech stack

| Part | What the project uses |
| --- | --- |
| Screens | Kotlin, XML Views, AndroidX Fragments, View Binding, Material Components and RecyclerView |
| Navigation and state | AndroidX Navigation, ViewModel, SavedStateHandle, coroutines and StateFlow |
| Phone storage | SharedPreferences for setup and town selection, AppCompat for language |
| Public data | Supabase PostgreSQL, PostgREST, Ktor and Kotlin serialization |
| Location and maps | Android LocationManager and Geocoder, MapLibre, OpenStreetMap, a bundled overview and OSRM driving routes through OkHttp |
| Build and tests | Gradle wrapper, Android Gradle Plugin, JUnit, coroutine tests, Espresso and Android Lint |
| Companion portal | HTML, CSS, JavaScript, Supabase Auth and PostgREST |

See the [version catalog](gradle/libs.versions.toml) for library versions and the [app build file](app/build.gradle.kts) for dependencies.

## Installation and setup

### Run Android

1. Open the folder containing [settings.gradle.kts](settings.gradle.kts) in Android Studio. The project has one module, `:app`.
2. Install **Android SDK Platform 37** and select a full **JDK 21** with `jlink` for Gradle. The compile and target SDK are 37. Java source and target compatibility are 11.
3. For a first look, leave Supabase unconfigured. Sync Gradle, select **debug** and build from the project root in PowerShell.

   ```powershell
   .\gradlew.bat :app:assembleDebug
   ```

4. Select **app** and **Run** on an emulator or device with API 26 or later. Open **Rabi** and try **First aid now**. You can finish setup without choosing a town.

### Connect public data

To load towns, clinics, posts and guides, use an approved Supabase project with the [ordered migrations](supabase/migrations/). If no local file exists, copy [supabase.local.properties.example](supabase.local.properties.example) to `supabase.local.properties` in the project root. Keep the tracked example blank.

| Setting from the example | Value to use |
| --- | --- |
| `SUPABASE_URL` | The project’s HTTPS root address ending in `.supabase.co`, without an API path |
| `SUPABASE_PUBLISHABLE_KEY` | The project’s publishable key starting with `sb_publishable_` |

Use both values from the same project or leave both empty. Gradle rejects a missing partner or an invalid format. Sync and rebuild after changes. The app reads these values from `BuildConfig`, so only the publishable key belongs here. Never commit local settings or put database passwords, service-role keys or Gemini credentials in the APK.

## Usage

### First launch and Home

1. **Start the app.** After the splash screen, tap anywhere on the Meet Rabi screen to continue. Pick English or Filipino. Tap **Take a quick tour** or **Skip tour**. **First aid now** is available during setup.
2. **Choose your area.** On **Location & disclaimer**, tap **Allow location**, choose a city or town manually, or tap **Continue** without choosing. On **You’re all set!**, tap **Go to Home**. Future launches go from the splash screen to Home.
3. **Change your saved town.** With the directory loaded, tap the town on Home. Open search and type the first letters of a name to search. Choose **All of Pangasinan** before opening search to clear the saved town.

The phone remembers setup completion and the selected town. The first load of the town list requires a connection. Manual selection does not require GPS. If the list is unavailable, tap **Continue** and choose a town later.

### Find a clinic

1. **Find a clinic.** Tap **Centers**. In List or Map, search a name, town, barangay or address. Tap a result for the map card or the clinic details if no pin is available. **Show results** keeps the full filtered list or map. Clear filters to search the whole province. Public listings show their source and date. A listing alone cannot show a vaccine status or receive referrals.
2. **Try another area.** Tap the town filter, the region heading or **ⓘ → Location options**. Choose a town or use the location button. **Apply selected area** changes the Centers filter. **Back** discards the pending choice. **View all Pangasinan centers** clears all Centers filters. Your Home town stays the same.
3. **Use the map.** Tap a pin or numbered group. Use **Find nearest clinics** to sort by straight-line distance among mapped results. Clinics without pins remain in the list. A blue outline marks the nearest pin or group. Tap the crosshair to center on your location, or use the province button to see the region. You can still search and call without location access.

**Contact a clinic.** Tap the phone row or **Contact**. Review the number, then tap **Open dialer**. The phone app waits for you to place the call. If the number is unavailable, check the local health office directory. **Map** returns to Centers. If a clinic is closed or reports no stock, check the other centers shown.

**Get directions.** From a pin or clinic details, read the notice before choosing **Show driving route**. OSRM receives your precise location and the clinic point to calculate the road, distance and estimated driving time. If you move away from the road, Rabi requests an updated route. **Clear route** stops sharing. **Open in Google Maps** shares only the destination. For clinics without pins the search uses the available public address, name and town. Check the result before leaving.

An eligible ABTC with an available vaccine report can show **Prepare a nurse summary**. This version shows a preparation checklist. It cannot save a summary, register a patient or join a queue.

### Guides and quick actions

1. **Read a guide.** Open **Guide** and choose **Do’s and don’ts**, **Myths vs facts** or **Health Office posts**. The Health Office card on Home also opens the feed. A post opens its own linked guide.
2. **Use quick actions.** Tap **+** for **Ask Rabi**, **Wash timer** or **Emergency help**. Tap **Start timer** to begin the countdown. The timer uses elapsed time, so switching apps does not pause it. Finishing the timer does not answer the wash question.

### Offline behavior and build variants

| Situation | What to expect |
| --- | --- |
| First launch without internet | Open the local care prompt, skip the tour and continue without a town. The public directory and feed need a connection. |
| Clinic refresh fails | Previously loaded addresses may remain in memory with a warning. Pins are hidden and hours and supply are unconfirmed. Retry when online. |
| Street tiles fail | The bundled regional overview is still available. Live routes need a connection. |
| Debug build | **Start check** opens the checker. Back allows corrections. Changing an earlier answer clears dependent answers. **Wound-washing guide** opens the interactive preview. |
| Release build | Home’s checker button is disabled. The [release checker fallback](app/src/release/java/com/rabicheck/app/ui/checker/FirstAidFallback.kt) and [main wound care graph](app/src/main/res/navigation/wound_care.xml) lead to First aid. |

## Privacy and safety

- The current Android client reads public Supabase data. Checker answers and Ask Rabi drafts stay in memory. There is no patient submission flow in this build.
- Clinic search and area filters run on the phone. Optional location matching can use a network geocoder. Street tile requests can reveal the viewed area. In-app routing shares coordinates as described above.
- Future registration requires a confirmed summary, one eligible recipient and explicit consent. Changing the recipient or reviewed details requires fresh consent. No patient should delay care to join a queue.

Read [security and privacy](docs/SECURITY.md), [clinical review](docs/CLINICAL_SAFETY.md) and [Ask Rabi restrictions](docs/ASK_RABI.md) before extending these flows.

## Clinic data and staff access

Follow the [companion portal setup](docs/web/PLAN.md#run-locally) from the separate site checkout. Use the same approved Supabase project for the portal and directory. The Android project does not contain the portal server or pages.

1. **List a facility.** Published source records show their source and review date. They do not confer staff access, confirm vaccine availability or enable referrals.
2. **Verify and publish.** An authorized operator checks the clinic record. Publishing can link a listing by town, type and normalized name. Review aliases separately.
3. **Assign staff.** Admin can assign a confirmed work account to a published ABTC. The server checks the active role and clinic assignment. The [initial oversight script](database/review/initial_oversight.sql) is reserved for an approved first appointment.
4. **Report availability.** Assigned staff use `staff_report_vaccine` with the current clinic version. Reports expire after 24 hours. Public reads omit the reporter’s identity. A report cannot guarantee stock on arrival.

**Directory sources.** [Reviewed CSV](database/review/centers.csv) · [Generator](database/review/generate_centers.py) · [Sourced directory](supabase/migrations/20261230060000_list_sourced_centers.sql) · [Initial load](supabase/migrations/20261230060100_load_sourced_centers.sql) · [Hospital gate correction](supabase/migrations/20261230093500_correct_villaflor_gate.sql). For later releases, generate a new migration. Never edit a deployed migration. See the [publication rules](supabase/migrations/20261231120000_secure_clinic_publication.sql) for current checks.

### Routing and map credits

The default routing server is `https://router.project-osrm.org`. To use a compatible HTTPS driving service, pass `-POSRM_BASE_URL=https://your-routing-host.example` to Gradle and replace the example host. The app shows the host before sharing coordinates. Requests have a 15-second call timeout, no automatic retries and at least one second between calls. Confirm service capacity and privacy terms before deployment.

Street map credit © OpenStreetMap contributors. Overview roads come from Natural Earth. The Pangasinan outline was adapted from NAMRIA, PSA and OCHA Philippines via geoBoundaries (2020, CC BY 3.0 IGO). See [boundary attribution](app/src/main/resources/pangasinan-credit.txt).

## Architecture

The app uses a single activity. Fragments bind XML views and handle Android actions. ViewModels expose screen state. Repositories validate data from preferences or remote sources. See [architecture](docs/ARCHITECTURE.md) for the boundaries between Android, the portal and Supabase.

```mermaid
flowchart TD
    App["Rabi on Android"] -->|Works offline| Local["Care prompt and wash timer"]
    App -->|Public reads| API["Supabase PostgREST"]
    App -->|Optional driving directions| Route["OSRM routing service"]
    Portal["Staff web portal"] -->|Sign in| Auth["Supabase Auth"]
    Portal -->|Role-checked requests| API
    API --> DB[("PostgreSQL")]
```

For example, an assigned staff member can confirm a new clinic phone number in the portal. Android sees the published number the next time it refreshes the directory. The patient does not need a staff account.

### Folder structure

| Path | Contents |
| --- | --- |
| [app/src](app/src/) | Android application, build variants and tests |
| [gradle](gradle/) | Gradle wrapper and dependency catalog |
| [supabase/migrations](supabase/migrations/) | Ordered PostgreSQL schema, access policies and functions |
| [supabase/tests/database](supabase/tests/database/) | Local database checks |
| [database](database/) | Diagram tooling, field guide, generated types and source review files |
| [docs/mobile](docs/mobile/) and [docs/web](docs/web/) | Platform plans, tasks, screens and test cases |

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
├── release/                         # First aid fallback for the checker
├── test/                            # Local unit tests
├── testDebug/                       # Tests that use debug code
└── androidTest/                     # Device and emulator tests
```

### Startup flow

1. [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml) starts [`MainActivity.kt`](app/src/main/java/com/rabicheck/app/MainActivity.kt). View Binding connects the activity to [`activity_main.xml`](app/src/main/res/layout/activity_main.xml).
2. The layout holds a `NavHostFragment`, the container that switches screens. It reads `res/navigation/onboarding.xml` and opens [`IntroductionFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/IntroductionFragment.kt).
3. [`IntroductionViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/onboarding/IntroductionViewModel.kt) starts at the splash screen. A tap or a 1,050 ms delay advances it. The Fragment checks `OnboardingPreferences.completed` when it reaches the Meet phase.
4. If setup is complete, the app opens Home. Otherwise it shows Meet Rabi, then Welcome after a tap. The tour and Skip paths both lead to location setup.
5. Tapping **Go to Home** in [`GettingStartedFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/GettingStartedFragment.kt) saves completion. `openScreen()` in [`OnboardingViews.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/OnboardingViews.kt) removes setup screens from the Back history.

### Who handles each screen?

Use this table to trace the state behind a screen. A dash means the screen handles that part directly.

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

[`PublicClient.kt`](app/src/main/java/com/rabicheck/app/data/remote/PublicClient.kt) builds one client the first time a request needs it. It reads the two settings from `BuildConfig` and installs PostgREST, the part that sends database requests. Missing values cause an `IOException` with the message `Supabase is not configured`.

An **RPC** (remote procedure call) lets the app run a database function by name. The app sends the inputs. PostgreSQL runs the function and returns JSON, a text format for lists and named values. For towns, the app asks a table directly for two columns.

### Follow one request through Centers

1. **Open the screen.** When [`CenterListFragment.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterListFragment.kt) starts, it reads the Home town from `TownPreferences` and calls `model.open(preferences.selected)`.
2. **Start the load.** In [`CenterListViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt), `open()` applies any change to the saved town and calls `refresh()`. The ViewModel marks the screen as loading and starts a coroutine. It ignores a second refresh while one is running.
3. **Request the first page.** The default loader is `CenterRepository.load()`. It starts at offset `0` and calls `SupabaseCenterSource.page(0)`. An offset counts how many rows to skip.
4. **Send the request.** [`SupabaseCenterSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabaseCenterSource.kt) calls `list_centers` with only `p_cursor`. The search text, chosen town and phone location stay out of this request.
5. **Read the database.** `public.list_centers` calls `internal.list_centers`. It combines verified clinics from `private.directory` and published source records from `private.center_listings`. A linked or matched listing is suppressed. Each row includes `listingStatus`. `LISTED` rows have no verification time, vaccine report or referral eligibility.
6. **Return a page.** The database sorts by clinic name and ID. It returns up to 50 rows in `items` plus `nextCursor`. A full page returns the next offset. A shorter page returns `null`.
7. **Build the clinic list.** The repository reads each row as a `CenterDto` and converts valid rows to `Center` objects. It skips sample and unreadable rows, keeps one clinic per ID and follows the cursor until it is `null`. A missing or incorrect cursor, or a nonempty result with no usable clinics, causes an error.
8. **Update the screen.** The ViewModel filters the list on the phone and checks hours using Manila time. It publishes `CenterListState` through `StateFlow`. The Fragment reads that state, passes rows to [`CenterAdapter.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterAdapter.kt) and shows pins for clinics with valid coordinates inside Pangasinan.

For example, with 52 matching database rows, the first request skips 0 and returns 50. The second skips 50 and returns 2. With exactly 50 rows, the second request returns an empty page. Both cases finish when `nextCursor` is `null`.

### Every Supabase call made by the Android app

| Call and Kotlin file | What the app sends | What comes back | What happens on error |
| --- | --- | --- | --- |
| RPC `list_centers` in [`SupabaseCenterSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabaseCenterSource.kt) | `p_cursor` starting at 0 | `items` with clinic details, hours, coordinates and vaccine data, plus `nextCursor` | A failed first load shows **No internet connection** when offline or **Can’t load clinics** for a service error. A failed refresh keeps previous addresses in memory, labels them as previously loaded, hides pins and marks hours and supply as unconfirmed. |
| RPC `list_posts` in [`SupabasePostsSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabasePostsSource.kt) | `p_locale` and `p_cursor` | Up to 50 posts, newest first, with text, source details and a linked guide ID | The feed offers **Try again**. A later page failure keeps posts already loaded. |
| RPC `list_guides` in [`SupabasePostsSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabasePostsSource.kt) | `p_locale`, `p_topic` (such as `ADVICE` or `MYTHS`) and `p_cursor` | Up to 50 guides, newest first, with instructions and sources | A failed request offers a retry. A successful search with no usable guide shows a missing guide message. |
| Table `towns` in [`SupabaseTownSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabaseTownSource.kt) | Select `id` and `display_name`, ordered by `display_name` ascending | Published Pangasinan towns. [`TownDto.kt`](app/src/main/java/com/rabicheck/app/data/remote/TownDto.kt) maps `display_name` to `displayName`. | Request or decoding errors reach the picker as unavailable. Blank fields or duplicate IDs also fail the load. An empty list has its own message. |

[`PostViews.kt`](app/src/main/java/com/rabicheck/app/ui/posts/PostViews.kt) chooses `fil` for Filipino and `en` otherwise. [`PostsRepository.kt`](app/src/main/java/com/rabicheck/app/data/repository/PostsRepository.kt) checks language, dates, sources and content. A full page of 50 rows allows another request. Even unreadable rows count toward the next offset. A standalone topic takes the first valid guide. For a linked post, the repository checks the guide ID on the phone. The guide ID is never part of the RPC inputs.

The RPC sources turn request failures into `IOException`. The town source also uses `IOException` for database and decoding errors. They rethrow `CancellationException` so stopping a request does not display a connection error.

### Database references

Apply migrations in order. Later migrations extend or replace earlier functions. Full SQL and MySQL exports are historical snapshots.

| SQL file | What to find |
| --- | --- |
| [`20261226145459_create_public_towns.sql`](supabase/migrations/20261226145459_create_public_towns.sql) | Readable columns and the rule for published towns |
| [`20261227080200_secure_rabicheck_operations.sql`](supabase/migrations/20261227080200_secure_rabicheck_operations.sql) | Initial public functions and internal queries |
| [`20261227101500_clarify_clinic_and_referral_schema.sql`](supabase/migrations/20261227101500_clarify_clinic_and_referral_schema.sql) | The `private.directory` and `private.releases` views |
| [`20261230060000_list_sourced_centers.sql`](supabase/migrations/20261230060000_list_sourced_centers.sql) | Combines public listings and verified clinics in the directory |
| [`20261231120000_secure_clinic_publication.sql`](supabase/migrations/20261231120000_secure_clinic_publication.sql) | Clinic publication controls, staff updates and report validity |

Open [RabiCheck_ERD_DB.vuerd.json](supabase/RabiCheck_ERD_DB.vuerd.json) in ERD Editor. Run `node database/generate-erd.mjs --check` with the migrated local Docker stack to check the diagram. Omit `--check` to regenerate it. Update the positions in the generator before regenerating a custom layout. The diagram includes the Auth reference key only. Table comments preserve expression and partial index definitions that the editor cannot model directly.

## Testing

Run the relevant checks from the project root. Use synthetic fixtures and an isolated emulator or local database. These commands describe how to verify a change.

| Check | Command |
| --- | --- |
| Debug APK | `.\gradlew.bat :app:assembleDebug` |
| JVM unit tests | `.\gradlew.bat :app:testDebugUnitTest` |
| Android Lint | `.\gradlew.bat :app:lintDebug` |
| Release build and preview boundaries | `.\gradlew.bat :app:assembleRelease` and inspect release behavior |
| Device tests | `.\gradlew.bat :app:connectedDebugAndroidTest` |
| Database tests | `supabase test db` against a migrated, isolated local stack |

For a combined build and code check in PowerShell, run the following from the repository root.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintDebug
```

This builds the debug app, runs local unit tests, compiles release Kotlin and checks the debug build with Lint. Device tests and live Supabase checks run separately.

The [clinic portal SQL tests](supabase/tests/database/clinic_portal.test.sql) use synthetic rows and roll back the transaction. Browser tests run from the companion checkout. See [Android verification](docs/mobile/TESTING.md) and [portal verification](docs/web/TESTING.md) for the expected behavior and setup.

## Debugging guide

Start with the exact message on the screen. In Android Studio, click beside a line number to set a breakpoint, then run **Debug**. Use test data and keep keys and personal details out of logs.

| Problem | Likely cause and first check | File to inspect |
| --- | --- | --- |
| Gradle cannot find the SDK or `jlink` | Check for SDK 37 and a full JDK 21. | `app/build.gradle.kts`, `gradle/gradle-daemon-jvm.properties` |
| Build fails after adding Supabase values | One value is missing or the URL or key format is wrong. Compare the setting names and rebuild. | `supabase.local.properties.example`, `app/build.gradle.kts` |
| All public data fails to load | Both settings may be blank or the device may be offline. Check the connection and whether the client can start. | [`PublicClient.kt`](app/src/main/java/com/rabicheck/app/data/remote/PublicClient.kt) |
| Welcome no longer appears | The device has the completion flag. Check `completed` when the introduction reaches Meet. | [`IntroductionFragment.kt`](app/src/main/java/com/rabicheck/app/ui/onboarding/IntroductionFragment.kt), [`OnboardingPreferences.kt`](app/src/main/java/com/rabicheck/app/data/repository/OnboardingPreferences.kt) |
| Location cannot find a town | Permission may be denied, the 20-second wait may have expired or the address may have no unique match. Try the manual picker. | [`LocationViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/towns/LocationViewModel.kt), [`DeviceTownLookup.kt`](app/src/main/java/com/rabicheck/app/data/location/DeviceTownLookup.kt), [`TownMatcher.kt`](app/src/main/java/com/rabicheck/app/data/location/TownMatcher.kt) |
| A town search finds nothing | The picker matches the start of a name. Clear the search and try the first few letters. | [`TownDirectoryViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/towns/TownDirectoryViewModel.kt), [`DirectorySearch.kt`](app/src/main/java/com/rabicheck/app/utils/DirectorySearch.kt) |
| **No matching clinics** | The directory loaded, but the current filters exclude all rows. Clear the filters. | [`CenterListViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt) |
| **No clinics listed yet** | The database returned an empty directory. Check the first page and the publication rules. | [`CenterRepository.kt`](app/src/main/java/com/rabicheck/app/data/repository/CenterRepository.kt), [`SupabaseCenterSource.kt`](app/src/main/java/com/rabicheck/app/data/remote/SupabaseCenterSource.kt) |
| **Previously loaded clinics** | Refresh failed. Retry before relying on the hours or supply display. | [`CenterListViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt), [`CenterAdapter.kt`](app/src/main/java/com/rabicheck/app/ui/centers/CenterAdapter.kt) |
| A clinic appears only in List | Coordinates may be missing or outside the province. A failed refresh also hides pins. | [`CenterRepository.kt`](app/src/main/java/com/rabicheck/app/data/repository/CenterRepository.kt), [`Pangasinan.kt`](app/src/main/java/com/rabicheck/app/data/model/Pangasinan.kt) |
| Only the overview map appears | Check connectivity. The overview stays interactive while the street layer loads and remains visible on failure or after the 45-second timeout. | [`MapSession.kt`](app/src/main/java/com/rabicheck/app/ui/centers/MapSession.kt), [`MapLibreClinicMap.kt`](app/src/main/java/com/rabicheck/app/ui/centers/MapLibreClinicMap.kt) |
| A post or guide is missing | Check the selected language, linked ID, sources and expiry date. | [`PostViews.kt`](app/src/main/java/com/rabicheck/app/ui/posts/PostViews.kt), [`PostsRepository.kt`](app/src/main/java/com/rabicheck/app/data/repository/PostsRepository.kt) |
| **Start check** is disabled | Check the build variant. The checker runs only in debug. | [`HomeFragment.kt`](app/src/main/java/com/rabicheck/app/ui/home/HomeFragment.kt), [`FirstAidFallback.kt`](app/src/release/java/com/rabicheck/app/ui/checker/FirstAidFallback.kt) |

### Practice tracing a clinic request

Set a breakpoint at `val page = fetch(offset)` in [`CenterRepository.kt`](app/src/main/java/com/rabicheck/app/data/repository/CenterRepository.kt). Open Centers and step over that line. Inspect `offset`, `items` and `nextCursor`. Then pause in [`CenterListViewModel.kt`](app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt) at the end of `render()`. Compare `directory.size` with `rows.size` after filtering. This tells you whether the records disappeared during loading or filtering.

For a repeatable example, run [`CenterRepositoryTest.kt`](app/src/test/java/com/rabicheck/app/data/repository/CenterRepositoryTest.kt) for paging and invalid data, or [`CenterListViewModelTest.kt`](app/src/test/java/com/rabicheck/app/viewmodel/centers/CenterListViewModelTest.kt) for filters and failed refreshes. These tests use sample data. The separate device test [`SupabaseTownTest.kt`](app/src/androidTest/java/com/rabicheck/app/SupabaseTownTest.kt) skips its live request unless the test argument `liveSupabase` is set to `true`.

## Documentation

| Topic | Guides |
| --- | --- |
| Product and scope | [Proposal](docs/proposal/Y2S2_Project_Proposal.pdf) · [Requirements](docs/PRD.md) · [Open questions](docs/PRD.md#open-questions) |
| Delivery | [Development guide](docs/README.md) · [Milestones](docs/PLAN.md) · [Shared tasks](docs/TASKS.md) |
| Android | [Plan](docs/mobile/PLAN.md) · [Tasks](docs/mobile/TASKS.md) · [Screens](docs/mobile/SCREENS.md) · [Tests](docs/mobile/TESTING.md) |
| Web dashboard | [Plan](docs/web/PLAN.md) · [Tasks](docs/web/TASKS.md) · [Screens](docs/web/SCREENS.md) · [Tests](docs/web/TESTING.md) |
| Engineering | [Architecture](docs/ARCHITECTURE.md) · [Database](docs/DATABASE.md) · [API](docs/API.md) · [Testing](docs/TESTING.md) |
| UI and UX | [Design system](docs/DESIGN_SYSTEM.md) · [Rabi design skill](.agents/skills/rabi-design/SKILL.md) |
| Safety and privacy | [Clinical safety](docs/CLINICAL_SAFETY.md) · [Security](docs/SECURITY.md) · [Ask Rabi](docs/ASK_RABI.md) |
| Contributing | [Contributor workflow](docs/AGENT.md) · [Agent instructions](AGENTS.md) · [Project memory](docs/project-memory/index.md) · [Archive](docs/archive/) |

## Possible defense questions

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

Pass a fake repository or a function that returns sample rows. [`TownDirectoryFactoryTest.kt`](app/src/testDebug/java/com/rabicheck/app/di/TownDirectoryFactoryTest.kt) uses [`FakeTownRepository.kt`](app/src/debug/java/com/rabicheck/app/data/repository/FakeTownRepository.kt) to test ready, empty and offline results.

**Does the timer prove that the user washed the wound?**

No. It only measures elapsed time. The debug guide records a duration only when the user selects an answer.
