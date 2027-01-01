> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.03 Location Options Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans and track each checkbox.

**Goal** — Choose a temporary area for List or Map, even without location access.
**Architecture** — Reuse the shared CenterListViewModel, a fragment-scoped LocationViewModel and the town sheet. Commit a draft only on explicit action.
**Tech Stack** — Kotlin, Android XML, Navigation, StateFlow, JUnit, Espresso.
**Spec** — [Location Options](../specs/2026-12-29-location-options-design.md)

## Global Constraints

API 26+, EN/FIL light and dark, 48 dp controls. Foreground coarse location only on request. Preserve the saved Home town, MapLibre fallback and external search confirmation.

## Review Focus

- 1. A late lookup cannot replace a manual town.
- 1. Applying Pangasinan preserves unrelated filters while View all clears them.
- 2. Back from Map restores Map and retains a visible selected pin.
- 2. Long town names and large Filipino text leave both actions reachable.
- 3. Denial, unavailable location and missing town data leave a working exit.

### Task 1: Temporary selection
- [x] In LocationViewModelTest and CenterListViewModelTest verify manual choice, lookup, cancellation and shared filter boundaries. Run :app:testDebugUnitTest and observe failure.
- [x] Add chooseTown(Town?) and selectedTown to LocationViewModel. Keep Centers filter application in CenterListViewModel.
- [x] Run :app:testDebugUnitTest to green and commit.

### Task 2: Search area and navigation
- [x] Add CenterListTest coverage for the town entry, Back, recreation, Apply and View all. Run against the current app to demonstrate the missing destination.
- [x] Add CenterAreaFragment, fragment_center_area.xml, EN/FIL strings and navigation. Bind the existing town picker and keep the info button separate.
- [x] Build debug and test APKs, verify on the API 37 emulator and commit.

### Task 3: Optional location and verification
- [x] Add a failing CenterListTest for the crosshair, explanation, denial and manual exit.
- [x] Bind the coarse permission, scoped copy, lookup and retry in CenterAreaFragment. Stop pending work when leaving.
- [x] Run Centers instrumentation in English and focused Filipino dark checks at 320 dp and 1.5× text. Inspect captures. Check public town lookup separately.
- [x] Run :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease and git diff --check. Commit and review.
