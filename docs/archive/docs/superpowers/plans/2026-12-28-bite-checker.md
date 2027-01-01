> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Bite Checker Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Implement the approved R02 questionnaire and non-classifying exits.
**Architecture:** One debug navigation destination hosts a shared sheet and an assessment view. Retain a draft in a fragment ViewModel. Render from immutable state.
**Tech Stack:** Kotlin, XML, AndroidX, Material, JUnit and Espresso.
**Spec:** docs/superpowers/specs/2026-12-28-bite-checker-design.md

## Global Constraints
API 26+, English and Filipino in light and dark. Keep all new question text in debug. No clinical rules or new persisted data. Test with synthetic input on emulator-5574 only.

## Review Focus
- A changed animal, contact or saliva answer must invalidate dependent details.
- Other animals and mucosal contact must bypass area and any category.
- Back after recreation, help or external actions returns to the right screen.
- A 320dp viewport at 150% text must allow access to every action.
- The debug questionnaire and its copy must be absent in release.

### Task 1: Questionnaire state
**Files:** app/src/debug/java/com/rabicheck/app/viewmodel/checker/CheckerViewModel.kt and app/src/testDebug/java/com/rabicheck/app/viewmodel/checker/CheckerViewModelTest.kt.
**Interfaces:** CheckerViewModel.state is StateFlow<CheckerState>. choose(answer: Answer) is limited to current choices. back(): Boolean returns false on animal. restart() clears the session.
- [x] Exercise D01–D07, saliva, unknown contact, restart, stale input and Back. Expect Answer.MUCOSAL to yield Step.MUCOSAL and no area.
- [x] Run :app:testDebugUnitTest and observe missing behavior.
- [x] Preserve same-parent choices and invalidate children on change. Verify all unit tests and commit feat(checker).

### Task 2: Checker UI and navigation
**Files:** app/src/debug/java/com/rabicheck/app/ui/checker/BiteCheckerFragment.kt and CheckerViews.kt, debug layouts and translations, navigation/bite_checker.xml, main navigation/onboarding.xml, HomeFragment.kt, GuideTopicFragment.kt and QuickActionsDialog.kt. Test app/src/androidTest/java/com/rabicheck/app/CheckerTest.kt and PostsTest.kt.
**Interfaces:** Render CheckerViewModel.state. openScreen(R.id.bite_checker) from the enabled Home and Guide actions. Keep the standard first-aid route in release.
- [x] Assert enabled Start check and actual D01 instead of the topic placeholder. Run the emulator test and confirm failure.
- [x] Match the seven Figma states and render an unclassified assessment, separate mucosa and unsupported animal exits. Test navigation, urgent actions and activity recreation.
- [x] Verify the emulator using EN/FIL light and dark and compact 320dp at 150%. Check release exclusions. Update evidence and commit.
- [x] Run :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease. Expect build success and zero lint errors.
