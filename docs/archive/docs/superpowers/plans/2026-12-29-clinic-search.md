> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.04 Clinic Search Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans and track the steps below.

**Goal:** Search by clinic or town in a bilingual sheet on the Centers List.

**Architecture:** CenterListFragment opens a child DialogFragment. CenterSearchDialog observes the graph's CenterListViewModel and uses its existing search, refresh and clear actions.

**Tech Stack:** Kotlin, XML, AndroidX, Material, View Binding, Espresso.

**Spec:** [Clinic Search](../specs/2026-12-29-clinic-search-design.md)

## Global Constraints

Keep API 26+, existing native keyboard, theme resources, EN/FIL text and Home preferences. No new dependencies. No sample data in product code.

## Review Focus

- The query survives recreation and reopening.
- Clear leaves the town and type active.
- Clear filters leaves Home intact.
- Empty, offline and no matches have distinct messages.
- Compact Filipino layout keeps actions reachable with the keyboard.

### Task 1 — Centers search sheet

**Files:** Add ui/centers/CenterSearchDialog.kt and res/layout/dialog_center_search.xml. Modify ui/centers/CenterListFragment.kt, res/layout/view_center_header.xml, res/values/centers.xml and res/values-b+fil/centers.xml. Exercise through app/src/androidTest/java/com/rabicheck/app/CenterListTest.kt.

**Interfaces:** Use CenterListState, search(text: String), clear() and refresh(). Bind a single child dialog to the list entry. Keep Map on external confirmation.

- [x] Add clinicSearch tests. Tap center_query. Assert a dialog with a focused editable field appears, then verify no matches, both Clear actions, results, recreation, dismissal, offline retry and empty states.
- [x] Run the first test on an API 37 emulator. Expect no dialog on the old implementation.
- [x] Use the 20dp gutters, 52dp search field, 250dp minimum panel and primary action from Figma. Scroll content as the keyboard reduces space. Use shared rows or a localized matching count for a nonempty result.
- [x] Update old inline entry tests to use the sheet. Verify the new tests plus the existing Centers tests on API 37. Inspect screenshots with both languages and themes.
- [x] Run gradlew :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin :app:lintDebug :app:lintRelease. Expect success. Record evidence and commit the scoped files.
