> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B2.01–06 Clinic details implementation plan

> **For agentic workers:** Use superpowers:executing-plans.

**Goal:** A bilingual detail screen and safe contact flow from both Centers surfaces.
**Architecture:** Reuse the navigation graph, directory and time updates. One details fragment, one confirmation dialog, shared resources.
**Tech Stack:** Kotlin, Android XML Views, AndroidX, Material, JVM tests and Espresso.
**Spec:** [Clinic details](../specs/2026-12-30-clinic-details-design.md)

## Global Constraints
Use min SDK 26 and existing dependencies. Keep Kotlin and XML comments to three or four keywords including original comments. Only synthetic clinic records in tests. Leave remote services unchanged.

## Review Focus
- Use the selected clinic ID and preserve the originating list or map on Back.
- Handle unknown hours, closed days, expiry, stale refreshes and removal correctly.
- Never dial automatically or disclose patient data to a map app.
- Expose only truthful actions on verified public data.
- Check both languages, dark mode, compact screens and large text.

### Task 1 — Clinic details and contact

**Files:** Center.kt, SupabaseCenterSource.kt, CenterRepository.kt, CenterListViewModel.kt, CenterAdapter.kt, CenterListFragment.kt, ClinicDetailsFragment.kt, ClinicActionDialog.kt, navigation/onboarding.xml, layout and localized resources, CenterListTest and related JVM tests.

**Interfaces:** Pass a public ID. Prefer the existing directory cache and refresh state. Keep card selection and viewing a clinic distinct.

- [x] Add failing tests for public contact fields, detail state and the original View clinic action.
- [x] Implement the five detail variants, hours, contact sheet, dialer and Maps confirmation.
- [x] Run Android, JVM, release and lint checks. Inspect emulator captures in both languages and themes.
- [x] Review, resolve findings, record evidence and keep changes local.
