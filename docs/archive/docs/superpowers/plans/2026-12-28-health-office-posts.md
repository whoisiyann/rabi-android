> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Health Office posts implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Use checkbox syntax for tracking.

**Goal:** Deliver M.01 as authorized in PLAN step 3.4.
**Architecture:** Shared public Supabase client, repository, immutable view state, Android fragments and RecyclerView.
**Tech Stack:** Kotlin, XML, supabase-kt, coroutines, JUnit, AndroidJUnitRunner.
**Spec:** docs/superpowers/specs/2026-12-28-health-office-posts-design.md

## Global Constraints
Keep the existing uncommitted timer work intact, leave changes for owner review. Use test-only examples, public reads only and target emulator-5574 for instrumentation.

## Review Focus
Check locale and expiry transitions, wrong guide matches, multiple sources, back stack, navigation overlays and unavailable data.

### Task 1: Public releases
**Files:** data/remote, data/repository, viewmodel/posts and corresponding unit tests.
**Interfaces:** PostsRepository loads a page by locale and offset and a guide by identity. PostsViewModel exposes state for Home and M.01.
- [x] Write release and state tests first. Run gradlew :app:testDebugUnitTest and observe missing behavior.
- [x] Implement list_posts and list_guides, expiry, source checks, pagination, retry and cancellation. Expect the JVM tests to pass.

### Task 2: Android feed and checks
**Files:** ui/posts, ui/home, ui/guide, navigation, layouts, localized resources and PostsTest.
**Interfaces:** Consume PostsViewModel state, resolve an exact guide, keep existing navigation.
- [x] Add tests for entry, feed, fallback and linked guide. Compile Android tests and observe missing views.
- [x] Implement both paths, light/dark bilingual cards and reader. Build debug, androidTest, release Kotlin and resources and lint. Expect clean builds and zero lint errors.
- [x] Verify on the dedicated emulator with synthetic data and public RPC reads. Check screenshots and update project notes.
