> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Clinic Directions Implementation Plan

> Execute with Superpowers executing-plans and test-driven-development.

**Goal** Confirm the selected clinic from B2 before leaving Rabi.

**Architecture** Use the existing clinic action dialog and the current CenterListViewModel state. Bind the B3 destination row separately and reuse the Maps search helper.

**Tech stack** Kotlin, XML Views, AndroidX, Espresso.

**Spec** [Directions](../specs/2026-12-30-directions-design.md)

## Global constraints

Keep min SDK 26, English and Filipino, light and dark modes, simple three to seven word Kotlin comments and synthetic tests. Keep the existing contact path.

## Review Focus

- All five clinic states use the selected record.
- Cancel, Close, Back and recreation never launch Maps.
- Special characters in clinic names cannot add query parameters.
- Missing handlers leave an exit. A stale or removed clinic cannot open Maps.
- Long names and enlarged Filipino text keep actions reachable.

### Task 1: Confirm the clinic and open Maps

Files under app/src include androidTest CenterListTest.kt, main ClinicActionDialog.kt, dialog_clinic_action.xml, view_clinic_directions.xml and both clinic_details.xml translations. Use the existing tryOpenCenterMap(String, String?) helper and ClinicDetails.

- [x] Extend the five clinic scenarios, check destination updates, withdrawal and safe URLs. Run assembleDebug and assembleDebugAndroidTest then run CenterListTest with AndroidJUnitRunner. Expect missing town text and the previous street query.
- [x] Bind the pin, name and formatted town. Keep the heading, buttons, inline recovery and contact state. Share the existing Maps link encoding. Check the current record before launching.
- [x] Run the focused tests again and compare EN and FIL screenshots in both themes and on a compact screen. Expect correct names, controls, errors and return paths.
- [x] Run Gradle JVM tests, debug and release checks, lint and the full Centers test class. Record results in Testing, PLAN, Roadmap, DESIGN_SYSTEM and README. Review and commit the feature locally.
