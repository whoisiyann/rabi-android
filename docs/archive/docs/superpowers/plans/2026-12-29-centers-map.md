> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Centers Map Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal** · B1.02 shows verified public pins for the filtered B1.01 results.
**Architecture** · Shared CenterListViewModel and RecyclerView. Native map with a compact Natural Earth extract.
**Tech Stack** · Kotlin, Android XML, JUnit and Espresso.
**Spec** · docs/superpowers/specs/2026-12-29-centers-map-design.md

## Global Constraints

API 26+, EN/FIL, both themes, no new permissions, keys, tracking or clinic writes. Synthetic clinics only in tests. Kotlin paths below start at com/rabicheck/app under the indicated source set.

## Review Focus

- Malformed or missing points must preserve list entries.
- Filtering, returning and recreation must preserve the same clinic ID when visible.
- Nearby or coincident clinics must each be selectable.
- Failed refresh and withdrawal must remove unreliable pins.
- The dock must leave actions reachable at 320dp with 150% text.

### Task 1: Read public points

**Files** · main/data/model/Center.kt, data/remote/SupabaseCenterSource.kt, data/repository/CenterRepository.kt, test/data/repository/CenterRepositoryTest.kt.
**Interface** · Center.point is a nullable ClinicPoint(latitude, longitude).
- [x] Test optional points with assertEquals(ClinicPoint(16.04, 120.34), clinic.point) and assertNull for invalid pairs. Run :app:testDebugUnitTest and observe missing behavior.
- [x] Decode numeric public pairs in the regional extent without rejecting the row. Rerun the JVM suite, expect green and commit.

### Task 2: Share map state and fit points

**Files** · main/viewmodel/centers/CenterListViewModel.kt, main/ui/centers/MapViewport.kt, test/viewmodel/centers/CenterListViewModelTest.kt, test/ui/centers/MapViewportTest.kt.
**Interface** · showMap(Boolean), selectPin(String), state.mapMode and state.pins. MapViewport.fit(points, width, height, target) and groups(pins).
- [x] Test assertEquals(listOf("a"), pinIds), filtering, return, withdrawal, stale refresh, clustered points, orientation and edge padding. Run :app:testDebugUnitTest and observe red.
- [x] Share the selected ID and query, hide stale pins, fit the regional bounds and group overlapping 48dp targets. Run JVM tests, expect green and commit.

### Task 3: Render and verify the interactive map

**Files** · androidTest/CenterListTest.kt, main/ui/centers/CenterListFragment.kt, CenterMapView.kt, main/res/layout/view_center_header.xml, view_center_map.xml, raw/pangasinan_map.txt, colors, selectors and bilingual strings.
**Interface** · Map switches mode in place. Pins use selectPin. List and Back restore the filtered list. Only explicit external search opens confirmation.
- [x] Assert matches(isSelected()) on center_map against B1.01, expect failure. Add device tests for pin selection, shared filters, recreation, clustered points, empty and offline return.
- [x] Implement the shared header, offline map, pin choices and fallback actions. Run CenterListTest on the isolated API 37 emulator. Expect green and commit.
- [x] Compare EN/FIL light/dark and compact 150% screenshots. Run :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease and the full emulator suite with the public read. Expect no errors. Review changes and record evidence.
