> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.02 Google Maps Implementation Plan

> Use superpowers:executing-plans task by task with TDD.

**Goal** · Pan and zoom verified clinics with a working offline fallback.
**Architecture** · One screen with a local map under the same filters and selection as the optional Google MapView.
**Tech stack** · Kotlin, XML, Maps SDK for Android, JUnit, Espresso.
**Spec** · docs/superpowers/specs/2026-12-29-google-centers-design.md

## Global Constraints

API 26+, EN/FIL, both themes. No new location prompt, committed keys, custom map ID or server writes. Paths below are relative to app/src and com/rabicheck/app in each Kotlin source set.

## Review Focus

Missing key or Play services, late callbacks after timeout, loss of connectivity, overlapping markers during zoom and stale results after refresh. Keep the dock and list accessible in each case.

### Task 1: Share projected marker grouping
- [x] Test zoom-dependent grouping and exact tap boundaries in test/ui/centers/MapViewportTest.kt. Run :app:testDebugUnitTest and observe a missing projection function.
- [x] Extract groupPins from main/ui/centers/MapViewport.kt for both maps. Expect coincident IDs together and 48px offsets separate at mdpi. Rerun JVM tests and commit.

### Task 2: Gate the street map and keep the regional fallback
- [x] Add test/ui/centers/MapSessionTest.kt for availability, load success, timeout, retries, teardown and obsolete callbacks. Observe red with :app:testDebugUnitTest.
- [x] Implement main/ui/centers/MapSession.kt with a cancellable load and network events. Reveal only after loaded. Run JVM tests and commit.

### Task 3: Integrate the Google SDK and verify
- [x] Extend androidTest/CenterListTest.kt for the provider switch, pin selection, recovery, lifecycle and real SDK packaging. Observe failure before implementation using :app:assembleDebugAndroidTest.
- [x] Add the version catalog entry, app build configuration and manifest metadata. Wire main/ui/centers/CenterListFragment.kt, GoogleClinicMap.kt and res/layout/view_center_map.xml to the session. Use the existing pin chooser. Keep the regional map until the SDK reports loaded.
- [x] Run :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease. Run the isolated API 37 suite, check EN/FIL and small screens. Verify keyless and configured paths separately. Document live checks and limitations. Commit and review.
