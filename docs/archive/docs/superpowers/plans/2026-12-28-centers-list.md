> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Centers List Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal** · Open B1.01 from the floating navigation and find verified centers without GPS.
**Architecture** · Read public pages with Supabase and filter in a graph ViewModel. Render XML with View Binding and a RecyclerView.
**Tech Stack** · Kotlin, AndroidX, Material, JUnit, Espresso.
**Spec** · docs/superpowers/specs/2026-12-28-centers-list-design.md

## Global Constraints

API 26+, English and Filipino, light and dark, synthetic tests on emulator-5574 only. No real patient data, writes, sample contacts or new dependencies. Paths below are relative to com/rabicheck/app in the named source set.

## Review Focus

- A full page can be followed by an empty page. Never present partial results as complete.
- Manila midnight, lunch breaks and expired reports must change status while visible.
- A failed refresh must not imply yesterday's status is current.
- Clear filters and recreation must leave the saved town untouched.
- At 320dp and 150% text the last action must clear the navigation.

### Task 1: Directory and time
**Files** · main/data/model/Center.kt, data/remote/SupabaseCenterSource.kt, data/repository/CenterRepository.kt and test/data/repository/CenterRepositoryTest.kt.
**Interface** · CenterRepository.load() returns List<Center>. Center.statusAt(Instant) derives the current row status.
- [x] Test verified rows, duplicate IDs, bad cursors, empty final page, unknown hours, 24:00 and stale or expired vaccine data.
- [x] Run :app:testDebugUnitTest and observe missing behavior.
- [x] Implement list_centers paging, validation and time rules. Run the JVM suite and commit.

### Task 2: List state
**Files** · main/viewmodel/centers/CenterListViewModel.kt and test/viewmodel/centers/CenterListViewModelTest.kt.
**Interface** · CenterListViewModel.state emits CenterListState. open(Town?), refresh(), search(String), chooseTown(Town?), toggleType(CenterType), toggleOpen(), clear(), select(String) and tick() update the state.
- [x] Test saved town, combined filters, clearing, selection by ID, time rollover, failure, retry and empty refresh.
- [x] Observe red with :app:testDebugUnitTest. Implement immutable state with an injected clock, then rerun and commit.

### Task 3: Screen and navigation
**Files** · androidTest/CenterListTest.kt, main/ui/centers/CenterListFragment.kt and CenterAdapter.kt, ui/home/HomeNavigationView.kt, ui/towns/TownPickerDialog.kt, res/navigation/onboarding.xml, layout/view_home_navigation.xml, fragment_center_list.xml, item_center.xml, header and state layouts, values and drawables.
**Interface** · Bind R.id.centers and center list state to B1.01 and Y. Reuse the existing public map action.
- [x] Prove the tab is inactive before wiring it. Exercise data rows, clear, failed reads, retry, Back, +, recreation and scrolling.
- [x] Implement XML, adapter, strings and navigation. Run CenterListTest with am instrument. Expect zero failures.
- [x] Compare EN/FIL day/night and compact screenshots. Run :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease. Expect successful builds and no lint errors. Record evidence, commit and review.
