> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# RabiCheck Android development plan

**Scope** · The patient or guardian uses Rabi on Android in Pangasinan. ABTC staff and Health Office administrators use the web dashboard. Mobile reads public content and the user's authorized referral. There is no mobile staff or admin route.

**Status** · M1 includes onboarding, optional location and town selection, Home and Quick actions. M2 includes C02, the F01–F04 debug preview, G01–G04 wash timer, the M.01–M.03 feed and topic readers, and D01–D07 in debug. Step 3.5 has unclassified exits pending review of the E guidance and checker rules. Step 3.6 includes B1.01 Centers List, B1.02 Centers Map, B1.03 Location Options, B1.04 Clinic Search and B1.05–07 offline, directory information and Google Maps service selection. B2.01–06 Clinic details and contact are implemented. B3.01–05 Directions uses the selected clinic and town. Next is M4 · H01–H08 incident details. Use the [milestone log](Roadmap.md) for completion evidence, the [PRD](PRD.md) for R01–R10 and the [frame map](DESIGN_SYSTEM.md) for visual references. A Figma frame can represent a language, theme, modal, or state of an existing screen.

| Phase | Milestone | Deliverable |
| --- | --- | --- |
| 1 | M0 | Project structure, token inventory, tested mock boundary |
| 2 | M1 foundation | Shared Android XML components and responsive behavior |
| 3 | M1–M7 | Complete patient flows against synthetic data |
| 4 | M2–M8 verification | Verified integrations, QA evidence and release candidate |

## Phase 1 — Setup and Figma mapping

1. Preserve the Gradle wrapper, single `:app` module, `com.rabicheck.app`, Kotlin, min SDK 26 and compile/target SDK 37. Keep only README at the root among Markdown documents.
2. Inspect the [approved Mobile App page](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2). Inventory destinations, overlays, locales and appearance variants. Capture variables, local styles, layer overrides and missing states in [Design system](DESIGN_SYSTEM.md).
3. Enable View Binding. Establish [MVVM packages](ARCHITECTURE.md), constructor injection, a read-only StateFlow and a debug repository. Exercise the same factory using a synthetic remote adapter without a network call.
4. Start contract review now. Confirm patient access, guardian authority, directory verification, content approval, retention, clinic eligibility, queue recovery and AI processing with the owners in [Roadmap](Roadmap.md). Keep unresolved services disabled.
5. Agree on first-screen handoff, theme gaps and compact-width behavior. Keep the existing Activity and XML untouched during setup.

**Definition of Done**

- [x] Documentation links resolve and the proposed package tree matches the source sets.
- [x] Every recorded visual value traces to a variable, style or layer. Unverified variants have named open questions.
- [x] The debug build, JVM suite and lint run. Empty, offline, retry and success tests use synthetic data. Release compilation excludes debug fakes.
- [ ] The designer confirms the launch transition and open theme decisions before theme implementation.

## Phase 2 — Reusable XML components

Build components in the order below. Compare normal and alternate states against their source frames in a debug preview or test harness. Avoid shipping a component gallery.

| Order | Component | Work and evidence |
| --- | --- | --- |
| 2.1 | Theme and text | Map confirmed day/night roles, type, dimensions, EN and Filipino strings, icons and artwork. Check actual font metrics and contrast. |
| 2.2 | Buttons and selection | Primary, Back, Skip, first-aid shortcut, language selector and progress. Verify normal, pressed, disabled, focus and busy behavior. |
| 2.3 | Inputs and rows | Town search, clear action, option rows, labeled text fields, numeric inputs, errors and consent. Check IME actions and long labels. |
| 2.4 | Cards and lists | Home tiles, guide post, clinic, history, destination and receipt rows. Bind the four Y reference layouts to synthetic records. Recycle rows without carrying state. |
| 2.5 | Toolbar and navigation | Location, notifications, Settings, Back, four tabs and a separate + action. Test tab restoration, menu dismissal and system insets. |
| 2.6 | Dialogs, sheets and feedback | Town picker, privacy, confirmation, offline, empty and retry. Restore focus on close and make urgent actions persistent. |

**Definition of Done**

- [ ] Component names, states, layer links and screenshot comparisons are recorded in the design checklist. Any intentional platform differences have approval.
- [ ] ConstraintLayout adapts from compact phones to the reference and wider screens. Long Filipino copy, large text, keyboard, TalkBack, both themes and system bars leave actions reachable.
- [ ] Shared visuals use resources and View Binding. Reusable controls expose actions to the caller and own no patient data or network requests.

## Phase 3 — Screen-by-screen prototype

Use the frame codes below to open the matching [Figma sections](DESIGN_SYSTEM.md). Build each row from left to right. Keep one destination per task and render visual variants from state. Treat the two A-series languages and dark splash as separate references. Never require onboarding, permission, registration, a timer or chat before urgent help.

| Step | Requirement | Screen sequence | Verify before moving on |
| --- | --- | --- | --- |
| 3.1 | M1 · R01 | A01 Splash → A02 Meet Rabi → A03 Welcome and language. Wire the first-aid shortcut to A09 Quick Access from A02 onward, with Back to the originating step. | One launch handoff, no duplicate splash. Test first run, offline entry, language change and Back. Unapproved clinical copy remains debug-only. |
| 3.2 | M1 · R01 | A04 Checker tour → A05 Locator → A06 Summary and consent → A07 Quick actions. A07 walk-in help opens the A10 queue information overlay. A08 Getting started provides replay and Home shortcuts. Skip or Finish → B01 Location and disclaimer → B02 optional permission → B03 picker → B04 search. | Allow, deny, skip GPS, no matches, clear, retry and continue without a town. Never infer a town from permission alone. |
| 3.3 | M1 · R01 | C01 Home → C04 quick actions → C06 emergency help. Wire Guide, Summary and Centers tab roots, Settings and referral updates as their flows land. | Returning launches bypass setup. Back closes overlays first. Hide inactive queue data. Unfinished destinations stay in debug. |
| 3.4 | M2 · R03 | C02 Guide → F01–F04 care steps with G01–G04 optional timer → actual washing history. M.01 posts → M.02 do’s and don’ts → M.03 myths and facts. | Reviewed offline fallback, direct exits, interrupted timer, separate reported history, expired post and empty feed. |
| 3.5 | M2 · R02 | D01 animal → D02 contact → conditional D03 clarification → D04–D07 affected-area branches → E01–E07 reviewed result, uncertainty, other animal and exposure guide. | Back clears incompatible answers. Separate mucous-membrane route. Require [clinical review](ClinicalSafety.md) before enabling rules. |
| 3.6 | M3 · R04 | B1.01 list ↔ B1.02 map → B1.03 location → B1.04 search → B1.05–07 offline, directory info and external maps. B2.01–06 details and contact → B3.01–05 directions, sourced listings, nearest search and in-app OSRM routes. | One shared query, filter and selected ID. Test stale directory, unavailable GPS, missing map/dialer and manual selection. Each clinic uses the same detail layout. |
| 3.7 | M4 · R05 | H01–H08 incident, relationship, time and wash details → P.01–07 answer review and corrections → Q.01–05 concerns, uncertainty, help and draft failure → I01–I03 prepare, edit and confirm a manual summary. | Unknown stays unknown. Manual completion survives failure. A confirmed version can be shown without sending it anywhere. |
| 3.8 | M4 · R10 | C03 saved incidents → O.01 detail → O.02 nurse card → I05 privacy → I06 delete one → O.03–04 clear history → O.06 active referral. | Empty first run, save four, reopen by ID, cancel and confirm deletion. O.05 models a prototype limit only. Preserve pet logs and submitted referrals. |
| 3.9 | M5 · R06 | X.01 referral hub → J.01 center choice, J.01b no eligible center, J.01c access → J.02 patient details, X.02 guardian and Q corrections → J.03 review, X.03 privacy → J.04 explicit send → X.04 sending → J.05 recovery. | J.00 is a walkthrough fixture. Test infant, minor, adult, invalid phone, revoked eligibility, consent reset after edits, repeated tap and lost response. |
| 3.10 | M5 · R07 | K.01 receipt → K.06 My Queue → K.02 received and K.02b position update → K.03 arrived → K.04 closed or K.05 unconfirmed. Link C updates, Home and O.06. | Render the authorized snapshot even when intermediate steps are absent. A refresh reads the same record. A late response cannot reverse a terminal status. Ticket and position remain distinct. |
| 3.11 | M6 · R05, R08 | Add opt-in drafting to H/I with Q.05 fallback. Separately, + → C05 Ask Rabi → R.01–04 topics, help, composition and loading → S/T responses and recovery → U conversation, suggestions and keyboard states. | No invented clinical content or automatic sharing. Preserve edits on failure. Chat can open without creating an incident. Test timeout, retry and direct access to help. |
| 3.12 | M7 · R09 | N.01 setup → N.02 date → N.03 daily check-in → N.04 report change or N.05 review → N.06 reset. | Use an injected Manila clock. Test missed days, rollover, duplicate and future dates, day 14 and separate deletion. Require veterinary review. |
| 3.13 | M7 · R01 | C08 Settings → V.01 appearance, language, town and tour replay → V.02–04 deletion states → V.05 privacy → V.06 About. Review W.01–08 accent variants separately. | Persist approved choices, preserve destination on recreation and return from replay. Custom color editing needs a scope and contrast decision. |

**Definition of Done**

- [ ] Every approved destination has XML, View Binding and a screen or graph ViewModel where state is needed. Views send actions and render lifecycle-aware state. No business decisions in adapters.
- [ ] Each applicable loading, content, empty, stale, offline, validation, error, retry, cancel and Back path has a reproducible scenario. Check Y data references and Z recovery cases across the relevant flows.
- [ ] Capture EN/FIL, light/dark, compact and large-text comparisons. Run JVM state tests and device navigation tests covering rotation, process recreation, denial and return paths.
- [ ] Debug data is visibly synthetic. There is no live clinic submission, real patient data or simulated success in release. Record mock acceptance separately from server acceptance.

## Phase 4 — Integration, QA and final build

| Order | Work | Acceptance evidence |
| --- | --- | --- |
| 4.1 | Agree on versioned [API](API.md), [data](Data.md) and [security](Security.md) contracts. Implement HTTPS adapters, DTO validation, typed failures and build-specific injection. | Contract fixtures cover invalid payloads, unknown codes, timeouts, access expiry, throttling and cancellation. Existing screen contracts still pass. |
| 4.2 | Connect towns, centers, details and published guides. Add map handoff, freshness policy and approved bundled fallback. | Web edits appear after refresh. Inactive clinics cannot receive cases. Offline manual browsing and urgent help remain reachable as designed. |
| 4.3 | Approve identity, retention and protected storage before persistence. Integrate history, preferences and pet logs with separate deletion and recovery rules. | Verify migrations, device transfer, backup exclusions, lock/reopen, key loss and safe deletion using synthetic records. |
| 4.4 | Integrate authorized referral creation, lookup and status. Freeze the reviewed revision and request key. Reconcile uncertain outcomes before any resend. | Run [the two-client exercise](Testing.md) with Staff. One accepted ticket per request, stable identity, version-ordered updates, no cross-clinic access and no automatic resubmission. |
| 4.5 | Connect optional drafting and Ask Rabi separately through the approved backend gateway. | Test bilingual source review, omitted facts, unsafe output, opt-out, unavailable service and manual fallback. No provider credentials in Android. |
| 4.6 | Run regression and acceptance, then build and inspect a release candidate. | Validate fresh install and upgrade on API 26 and 37 plus a physical device. Review permissions, logs, accessibility, performance, release contents and rollback procedure. |

**Definition of Done**

- [ ] Every in-scope PRD scenario has a recorded result and reviewer. Resolve blocking defects or keep the affected feature disabled with explicit scope approval.
- [ ] Run `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` and `.\gradlew.bat :app:connectedDebugAndroidTest` on authorized test devices. Run `.\gradlew.bat :app:compileReleaseKotlin :app:lintRelease :app:assembleRelease :app:bundleRelease` for the release candidate. Track skipped checks separately.
- [ ] Inspect the optimized build for debug classes, endpoints, sample contacts and sensitive diagnostics. Record version, build ID, device matrix and acceptance evidence.
- [ ] Obtain clinical, privacy, QA and release-owner sign-off. Sign the chosen APK or AAB through the approved process, verify the signed artifact and document rollback. Distribution requires separate authorization.

## Evidence for each milestone

Record the date, requirement, frame link, build, locale, theme, device/API, data source, scenario, expected and actual outcome, sanitized evidence, reviewer and any open issue in [Roadmap](Roadmap.md). A design comparison, synthetic repository test and live test-server result each answer a different question.
