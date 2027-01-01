# Android implementation plan

For patients and guardians. Start with [R01–R08](../PRD.md#mobile-app), [Android setup](../../README.md#run-android) and the [screen table](SCREENS.md). Use [mobile tasks](TASKS.md) to pick a change.

## Folder structure

Paths are relative to [app/src](../../app/src/). The package root is `java/com/rabicheck/app/` under each Kotlin source set.

```text
main/
  AndroidManifest.xml       Launcher, permissions and backup rules
  java/com/rabicheck/app/
    MainActivity.kt         Hosts navigation
    ui/                     onboarding, home, towns, guide, posts, centers
    viewmodel/              Screen state and user events
    data/
      model/                Data shared by screens and repositories
      location/             Fixes and town matching
      repository/           Validation, preferences and paging
      remote/               PostgREST and route clients
    di/                     Factories and real dependencies
  res/
    layout/                 XML screens, rows, sheets and reusable views
    navigation/             onboarding.xml and wound_care.xml
    values/                 Default English, colors, styles and dimensions
    values-b+fil/           Filipino copy
    values-night/           Dark theme overrides
debug/                      Checker and interactive care previews
release/                    Safe checker entry
test/                       JVM behavior and repository tests
testDebug/                  Debug-only behavior tests
androidTest/                Device navigation, layout and integration tests
```

Keep the single `:app` module. Add a package only when a feature needs it. Future incident and receipt features below have no implementation yet.

## Build order and ownership

1. **Access and care.** Start at [GettingStartedFragment](../../app/src/main/java/com/rabicheck/app/ui/onboarding/GettingStartedFragment.kt). The two pending shortcuts have existing destinations in [onboarding.xml](../../app/src/main/res/navigation/onboarding.xml). Opening a shortcut must preserve the unfinished tour. Test Back before changing any completion preference. Keep release and debug guidance separate.
2. **Directory and guides.** Follow the [state path](../ARCHITECTURE.md#how-a-screen-gets-data). Give the map and list the same filters and selected clinic. Open details by clinic ID. If a refreshed center disappears, clear its selection and return to results. Keep the guide readable when the feed fails.
3. **Incident review.** A proposed incident ViewModel owns entered facts and an editable summary. Treat AI output as a suggestion for the current revision. Drop late responses after editing or leaving. Show the confirmed summary locally to the nurse. Use a separate entry from Ask Rabi.
4. **Submission and tracking.** A proposed submission repository owns the [attempt and reconciliation](../API.md#sql-available-for-future-clients). The review screen owns the current consent choice. A receipt screen displays the last confirmed response and its age. Returning Home never cancels a ticket.
5. **Local education.** Keep the Ask draft scoped to its screen. Offer reviewed topics and urgent help even with no signal. Follow [the Gemini restriction](../ASK_RABI.md#release-decision) across all patient variants.

## State transitions to design before coding

| Event | Required behavior |
| --- | --- |
| User edits confirmed facts | Return to editing, invalidate approval and consent. Never mix the old summary with new details. |
| User changes recipient or notice language | Refresh the named clinic and notice. Require review again. |
| Send times out | Show “Checking submission” while reconciling. Prevent a second attempt with a new ID. Keep care accessible. |
| Process dies before send | Discard private drafts unless reviewed storage exists. Do not restore them from a Bundle. |
| Process dies after dispatch | Recover only through the approved protected handle and owner session. If unavailable, explain the uncertainty and offer clinic contact. |
| Receipt refresh fails | Keep the last confirmed time and mark it stale. Never invent a position. |

Use [Android verification](TESTING.md) before handoff. Screen designs alone cannot establish persistence or network behavior.
