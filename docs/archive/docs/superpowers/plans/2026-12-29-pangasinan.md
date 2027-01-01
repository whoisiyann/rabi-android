> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Pangasinan-only Centers Map Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans and track each checkbox.

**Goal** — Show Pangasinan alone at launch, on zoom and offline.
**Architecture** — Share one packaged province boundary across the directory, offline canvas and live MapLibre style. Native bounds, a size-dependent zoom floor and recenter keep the province reachable.
**Tech Stack** — Kotlin, Android XML Views, MapLibre OpenGL, JUnit and Espresso.
**Spec** — [Approved design](../specs/2026-12-29-pangasinan-design.md)

## Global Constraints

Android 26+, EN/FIL day/night, 48 dp targets, no billing, key, GPS, tile downloads for offline use or new dependencies. Paths below refer to com/rabicheck/app under app/src/{main,test,androidTest}/java and app/src/main/res.

## Review Focus

- 1. Border towns and islands remain on the map.
- 1. An adjacent province inside the bounding box keeps its address but has no pin.
- 2. Empty and single-clinic offline views show the entire province.
- 2. Compact screens group close pins without hiding choices.
- 3. Camera extremes, reset and disconnect preserve the selection and attribution.

### Task 1: Shared boundary and eligibility
- [x] In data/repository/CenterRepositoryTest.kt assertNull(at("16.40","120.59").point) and keep Block A. Check Dagupan and an island. Run ./gradlew.bat :app:testDebugUnitTest and observe failure.
- [x] Add data/model/Pangasinan.kt with contains(point: ClinicPoint): Boolean and rings from an attributed local GeoJSON resource. Apply in CenterRepository.kt.
- [x] Run :app:testDebugUnitTest until green and commit boundary and tests.

### Task 2: Offline province overview
- [x] In ui/centers/MapViewportTest.kt check that zero and one point project all province edges inside padded viewports. Observe the failing :app:testDebugUnitTest.
- [x] In MapViewport.kt and CenterMapView.kt fit the province, clip roads and land, draw the outline, place labels without collisions and share 48 dp grouping. Adjust map_colors.xml and synthetic group fixtures.
- [x] Run :app:testDebugUnitTest and commit the overview once green.

### Task 3: Live street map and recovery
- [x] Test coverage of the exterior and border in OsmTilesTest.kt. In CenterListTest.kt verify min zoom, pan, zoom, reset, selection and offline return. Observe failing tests before implementation.
- [x] Update OsmTiles.kt, MapLibreClinicMap.kt, view_center_map.xml, EN/FIL resources and controls. Fit and constrain after layout. Keep map session recovery and OSM credit.
- [x] Build :app:assembleDebug :app:assembleDebugAndroidTest and run CenterListTest on a read-only emulator with liveOsm and captureCenters. Check compact Filipino dark and English light images. Expect no failures.
- [x] Run :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease and git diff --check. Expect exit 0. Commit and review.

## Completion

Commits 3be4d5f, 05a0c3a and 77f55da implement the three planned steps. Review found that the clickable attribution could cover a southern clinic on short maps. The new 180 dp regression failed before the fix and passed after commit 1cad158. See [verification and captures](../../Testing.md#b102-pangasinan-only-map).

The existing Android Studio checkout keeps ignored SDK settings and local documentation. Fixed province scale avoids cropping while filtering. A native labeled overview avoids clipped street text on short screens. Detailed streets appear after zooming. The pan test uses an Android input swipe inside the measured view because a simulated drag was unreliable.

Follow-up checks could combine selected-pin reset with zoom and assert the exact exterior fill alpha. Lint suggests Canvas.withClip and flags possible background overdraw.
