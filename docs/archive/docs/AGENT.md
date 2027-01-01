> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Working on Rabi

Use this guide for every Android change. [AGENTS.md](former-instructions.md) points here so there is only one workflow to maintain. Give the project owner concise Taglish updates. Keep technical documents and code identifiers in English. Ship user-facing text in English and Filipino.

## Before editing

1. Read the requested outcome, [phase plan](PLAN.md) and current milestone ([Roadmap.md](Roadmap.md)). Identify the requirement ID in `docs/PRD.md` and its scenarios in `docs/Testing.md`. For a narrow fix, open only the other guides it touches.
2. Inspect current files and local changes. Run `git status --short` if the folder is under version control. Keep unrelated edits. Do not initialize a repository, publish builds or change remote services as a side effect of an Android task.
3. For screens, inspect the relevant Rabiiii frame and `docs/DESIGN_SYSTEM.md`. Check both themes, both languages and exits. If design access is missing, use the documented behavior and identify any unverified visuals.
4. For data, follow `docs/Data.md`, `docs/Security.md` and the proposed `docs/API.md`. For patient guidance, follow clinical review ([ClinicalSafety.md](ClinicalSafety.md)). Flag unresolved decisions in the roadmap and continue with unaffected work.

## How to resolve a conflict

- The current user request sets the task. The proposal defines project scope. Use the newest approved product decision when older notes disagree.
- The project files establish what actually exists. The approved Figma Mobile App page governs visual hierarchy, component states and layout. A scripted prototype cannot establish a backend contract or clinical rule.
- A change to consent, access, clinical content or queue transitions needs matching contract and test updates. When approval is missing, use a safe fallback and synthetic test cases. Never invent approved wording, provider behavior or a successful transaction.

## Implementation rules

- Keep the single `:app` module, Kotlin, XML Views, AndroidX, Material and the checked-in wrapper. Preserve `com.rabicheck.app` and min SDK 26. Add dependencies to the version catalog only when the current slice uses them.
- Follow `docs/ARCHITECTURE.md`. Keep Fragments small. Let the ViewModel receive actions and expose immutable state. Inject repositories and clocks. Keep decisions out of layouts, adapters and Activity callbacks.
- Preserve Android Studio comments and existing contributor comments. Write Kotlin for beginners. Use one line of simple English per new comment, with three to seven words describing only its purpose. Avoid symbols, column names and unnecessary technical terms.
- Name files by behavior, for example `ReferralReviewFragment.kt`, `ReferralReviewViewModel.kt` and `fragment_referral_review.xml`. Use descriptive resource names like `referral_send` and `error_phone_length`.
- Use string resources, format arguments and plurals. Keep server codes locale-independent. Provide visible labels, keyboard handling, accessible touch targets and a working Back path.
- Never make the user finish registration, a chat, a timer or a permission dialog to access urgent help. Keep AI drafting, saving locally and sending to a clinic as separate decisions.
- Never copy Figma patient examples, fixed dates, fake queue progress, topic-matching chat responses or placeholder clinic contacts into production. Put fakes in test source sets or explicitly labeled debug-only builds.
- Avoid adding speculative abstractions, empty packages or unrelated upgrades. Never edit generated build outputs, SDK caches, IDE configuration or another project to address an app defect.

## Finish one change

- Exercise the happy path, a failure and the way back. Add a regression test for each fixed decision or state error. For UI changes check EN/FIL, day/night, small width, large text and keyboard behavior.
- Run relevant checks from `docs/Testing.md`. Separate compilation, local tests, lint, device tests and actual API verification in the result. State what still needs a device, server or reviewer.
- Review the diff for unexpected files, logs, untranslated copy, stale loading states and accidental demo data. Update only documents whose facts changed. Keep the milestone status in `docs/Roadmap.md` accurate.

### Handoff format

```text
Requirement and outcome
Files and design frames touched
Checks run and outcomes
Untested paths or decisions still open
Next smallest task
```
