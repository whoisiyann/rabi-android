# Contributor workflow

## Before coding

1. Check the current request, `git status --short` and [project memory](project-memory/index.md). Preserve unrelated changes.
2. Find the [requirement](PRD.md#feature-status), its acceptance criteria and the [delivery milestone](PLAN.md#delivery-order). Choose [Android work](mobile/TASKS.md) or [portal work](web/TASKS.md). Check [shared dependencies](TASKS.md) before assuming the other client is ready.
3. Read the relevant source, variant, migration and test. Use the proposal for scope and code for present behavior. Record conflicts under [Open questions](PRD.md#open-questions). A demo or SQL function alone cannot establish a working feature.
4. For UI, use [rabi-design](../.agents/skills/rabi-design/SKILL.md) and the [platform screen table](DESIGN_SYSTEM.md#target-flow). Identify the entry, success, failure and exit before adding a control. Figma supplies visual details only.

## During a change

- Follow [Android architecture](ARCHITECTURE.md) or the [portal boundary](web/PLAN.md#implementation-boundaries). Do not make the public website a dependency of offline care.
- Read [privacy](SECURITY.md) before collecting data and [clinical review](CLINICAL_SAFETY.md) before changing guidance. Keep unapproved paths closed. Update [contracts](API.md) and tests together for access, consent and queue changes.
- Preserve contributor comments. Use simple English for code and docs. New Kotlin comments should describe one purpose in three to seven words. Pair Android copy in English and Filipino. Use synthetic data and label demos clearly.

## Handoff

Run the [relevant checks](TESTING.md). Review the diff and new files for private data, stale links, untranslated copy and stuck states. On Windows, use `git -c core.ignorecase=false status --short -uall` to spot case-only renames before sharing links. Update only affected guides and [memory](project-memory/index.md). Report the task ID, changed paths, actual results, skipped checks and pending decisions. Never publish or change remote services as a side effect of local work.
