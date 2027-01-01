> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.05–07 Centers Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans. Track the checklist below.

**Goal:** Complete the offline and directory information paths, including the explicit map service choice.
**Architecture:** CenterListFragment reuses the graph ViewModel. An offline layout shares the directory toolbar. CenterOptionsDialog owns About and Google Maps. First aid and Search area use existing destinations.
**Tech Stack:** Kotlin, XML, View Binding, AndroidX, Espresso.
**Spec:** [Approved frames and scope](../specs/2026-12-30-center-options-design.md)

## Global Constraints
Min SDK 26. No new dependencies. English and Filipino. Three or four keywords per comment, including existing comments in touched code. Synthetic test clinics only.

## Review Focus
- Missing network without records offers First aid and retry.
- Server errors, empty directories and stale refreshes remain distinct.
- Location preserves Home and current filters.
- A service selection uses only the visible town plus province and service.
- Recreating and dismissing the sheet cannot duplicate the map handoff.

### Task 1 — Complete Centers options

**Files:** ui/centers/CenterListFragment.kt, CenterOptionsDialog.kt, res/layout/view_center_header.xml, view_center_title.xml, view_center_offline.xml, dialog_center_options.xml, view_center_option.xml, values/centers.xml, values-b+fil/centers.xml and androidTest CenterListTest.kt.

**Interfaces:** Keep CenterListState and refresh(). Use a child dialog for both sheets. Use openScreen for area and aid. Encode Maps service and town. Preserve the fixed first-aid map shortcut.

- [x] Add failing Espresso tests for offline aid, area, dismissal, recreation and both map services. Exercise a missing handler without leaving the emulator.
- [x] Verify failure on the original APK. Implement the offline state and the two Figma sheets using the existing palette, icons and real scroll containers.
- [x] Verify 402 × 874 and compact layouts in both languages and themes, then run the Centers class and Gradle debug build, JVM tests, release compile and lint.
- [x] Check comments, update the roadmap and testing evidence, commit the scoped files and review the final branch.
