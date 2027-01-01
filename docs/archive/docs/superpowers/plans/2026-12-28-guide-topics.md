> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Guide Topics Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox syntax for tracking.

**Goal:** Read ADVICE and MYTHS independently and from linked posts.
**Architecture:** Share the public release client and repository. Render current validated content in one Kotlin Fragment with XML layouts.
**Tech Stack:** Kotlin, XML Views, StateFlow, JUnit and Espresso.
**Spec:** docs/superpowers/specs/2026-12-28-guide-topics-design.md

## Global Constraints
Use Android API 26+, EN/FIL, both themes, existing assets. Use only public reads and emulator-5574. Keep preview content in debug. Work on feature/m02-m03-guide-topics.

## Review Focus
- Missing translations, expired or withdrawn releases cannot leak.
- A linked ID must never silently switch to another guide.
- Broken myth/fact pairs never display.
- Back, retry and recreation preserve the entry route.
- Large type must leave the map and first-aid options reachable.

### Task 1: Current topic releases
**Files:** app/src/main/java/com/rabicheck/app/data/{model/HealthPost,remote/SupabasePostsSource,repository/PostsRepository}.kt, viewmodel/posts/PostsViewModel.kt and their tests.
**Interfaces:** PostsRepository.guide(locale, topic, id: String?) returns HealthGuide? in server order. PostsViewModel exposes a cancellable topic flow with expiry.
- [x] Test optional titles, language, ID matching, paging, invalid instructions, expiry and offline.
- [x] Run :app:testDebugUnitTest and observe missing behavior.
- [x] Validate topics and expose loading, available, missing and error states. Run the JVM suite and commit when green.

### Task 2: Android reading screens
**Files:** app/src/androidTest/java/com/rabicheck/app/{PostsTest,OnboardingTest}.kt, ui/{guide,posts}, app/src/main/res/{layout,navigation,values,values-b+fil}, debug preview resources.
**Interfaces:** GuideFragment and PostsFragment navigate to GuideTopicFragment with topic and optional guide ID. Collect the flow on STARTED.
- [x] Exercise both topic entries, linked detail and Back, invalid data, retry, preview, recreation and exits. Verify the current UI fails.
- [x] Implement the eight variants and accessible states. Update the local evidence. Commit the Android changes.
- [x] Run :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:compileReleaseKotlin :app:processReleaseResources :app:lintDebug :app:lintRelease. Expect success. Run targeted instrumentation and inspect both themes and languages and compact text.
