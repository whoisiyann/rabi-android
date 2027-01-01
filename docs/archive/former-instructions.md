> **Archive** · Historical reference only. Use the [current guides](../README.md) for decisions, safety rules and implementation status.

<!--
  AGENTS.md: shared agent instructions standard (https://agents.md).
  Read by Codex, Cursor, GitHub Copilot, Windsurf, Cline, OpenCode, Kiro, Zed, CodeBuddy, Pi, and omp.
-->

# Rabi

## Start a session

These instructions apply to Codex, Claude Code, OpenCode and Gemini CLI.
For project work, read [the contributor workflow](docs/AGENT.md) and the
[memory index](../project-memory/index.md). Check the short startup notes there.
Run `git status --short` before edits and preserve unrelated work.
Use the current request for scope. Memory is a dated aid, never a task queue to run automatically.
If local docs are absent, use README.md, source and tests and flag missing evidence.

## Selective Git integration

Review `git status --short -uall` and `git diff` before handoff. New untracked files
need separate review. Stage, commit or push only when the owner requests that action.
Do not force-add ignored content. Keep project config free of personal settings.
Review new agent and skill paths before adding them to the root .gitignore exceptions.
The Sauron manifest, backups and local history stay on each machine. Check
`npx sauron-ai@5.0.0 sync --dry-run` before regenerating customized files.
See the [documentation guide](docs/README.md) for shared references. Keep private
session logs, local notes and unreviewed attachments out of Git.

For Android work, match the requirement in `docs/PRD.md` to the
`docs/PLAN.md`, `docs/Roadmap.md` and tests ([Testing.md](docs/Testing.md)).
Verify behavior against current source sets. Distinguish proposals from shipped features.
Use concise Taglish with the owner and English for code and technical notes.

## Android and design

- Keep the single `:app` module, `com.rabicheck.app`, Kotlin, XML Views, View Binding,
  AndroidX Navigation and Material DayNight. Keep min SDK 26. Use the Gradle wrapper,
  full JDK 21 with jlink and `gradle/libs.versions.toml`.
- Follow `docs/ARCHITECTURE.md`. Fragments bind views and forward actions.
  ViewModels expose state. Repositories validate data and isolate I/O. Inject clocks and
  data sources for tests. Keep UI decisions out of adapters and business rules out of XML.
- Check the relevant Rabiiii Mobile App frame and design system ([DESIGN_SYSTEM.md](docs/DESIGN_SYSTEM.md)).
  For Centers use B1 parity ([CENTERS_PARITY.md](docs/CENTERS_PARITY.md)). Report unverified visuals.
  Reuse existing dimensions, styles and colors. Pair English `values` with Filipino
  `values-b+fil`. Check both themes, small widths, large text, keyboard, labels and Back.

## Safety and data

- Preserve offline first aid and manual town selection without login or location permission.
  Keep the checker and wound-care preview in debug and retain release fallbacks.
  Follow clinical review ([ClinicalSafety.md](docs/ClinicalSafety.md)) before changing guidance.
  Never derive clinical rules from mockups or enable unreviewed classification.
- Consult `docs/Data.md`, `docs/Security.md` and `docs/API.md`
  before data changes. Verify actual database contracts in `supabase/migrations/`.
  Preserve RLS and validation. Public listings do not establish staff access or stock.
  Keep drafting, local storage and sending separate.
- Keep credentials, private records and precise user locations out of logs, memory and Git.
  Use synthetic fixtures. Never ship privileged keys. Do not publish builds, modify hosted
  services or send data as a side effect of local development.

## Verify proportionally and hand off

Run from the repository root in PowerShell. Check the happy path, failure and exit.
Add regression coverage for fixed logic or state bugs.

| Change | Checks |
| --- | --- |
| Docs or instructions | Check links, named paths and consistency. No APK required. |
| Android resources or UI | `.\gradlew.bat :app:assembleDebug` and relevant UI checks |
| Kotlin behavior | `.\gradlew.bat :app:testDebugUnitTest` and debug build |
| Cross-cutting change | `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` |
| Variant boundaries | Also run `.\gradlew.bat :app:assembleRelease` and inspect release behavior |
| Instrumentation | `.\gradlew.bat :app:connectedDebugAndroidTest` on an isolated test device |
| Supabase contracts | `supabase test db` on the migrated local stack. Check relevant access and RPC cases. |

Keep live tests opt-in. Report checks actually run, failures, skipped paths and remaining
device or reviewer needs. After substantive work, follow the memory index update steps.
Review the diff and ignored local notes separately. Leave unrelated files alone.

## Sauron

- Shared Agent Skills live in `.agents/skills/<name>/SKILL.md`. See `.agents/skills/README.md`.
- Read `.agents/anti-patterns.md` before planning non-trivial work.

### Specialized skills

Load only the relevant guide. If skill discovery is unavailable, read the linked file.
Use one copy per task. Claude mirrors these under `.claude/skills/`.

- For timeout, retry, cancellation or degraded service behavior, Aragorn and Pippin
  use [resilience-guide](../../.agents/skills/resilience-guide/SKILL.md) for Supabase, OSRM and tiles.
- For suspected database latency, Aragorn uses
  [optimize-postgres-queries](../../.agents/skills/optimize-postgres-queries/SKILL.md).
  Use the Supabase guide for RLS design. Keep performance experiments local.
- For changes to assertions, test exclusions or test configuration, Legolas or Merry
  uses [review-test-changes](../../.agents/skills/review-test-changes/SKILL.md) on the diff.
  Prefer a reviewer other than the author. Distinguish existing opt-in live tests
  from new skips. Use the testing guide for test design.

## Rabi multi-agent workflow

The lead owns scope, integration, verification and the final report. Answer questions
directly. For changes, choose the smallest applicable route. Respect requested roles
and tool limits. Delegate bounded work when supported and authorized. If unavailable
(including Gemini with this configuration), perform the relevant checks locally.
Never claim an independent review or agent run that did not occur.

| Request | Order of work |
| --- | --- |
| Copy, spacing or small UI fix | frodo then legolas for the affected locales and themes |
| Bug | legolas diagnoses, frodo fixes, merry checks the regression |
| New feature | gandalf plans, aragorn designs, frodo implements, then legolas, merry and pippin review |
| Database, permissions or sensitive data | gandalf scopes, aragorn maps contracts, boromir reviews before implementation, frodo implements, merry verifies, boromir rechecks the diff |
| Requested cleanup | gimli refactors, legolas inspects, merry checks behavior |
| Review only | legolas or boromir reports findings without edits |

Apply privacy review to sensitive work even within a small fix. For clinical content
involve boromir, preserve approved fallbacks and flag any required human review.
After substantive changes, samwise records the verified outcome once.

Give each agent the goal, allowed paths, acceptance criteria and relevant evidence.
Only the lead delegates. Run independent reviews in parallel when allowed. Assign one
writer per file, including tests. Wait for implementation before reviewing its diff.
Agents return findings and blocked checks to the lead. The lead resolves conflicts,
reruns affected checks and reports remaining uncertainty. Never expand permissions.

### Role assignments

- **gandalf** — Plan Rabi features and acceptance criteria. Map the requested outcome to docs/PRD.md, docs/Roadmap.md and docs/Testing.md. Identify affected Rabiiii frames, dependencies and review gaps. Return ordered slices with success, failure and Back cases. Edit only requested planning notes.
- **aragorn** — Design Android state and Supabase contracts. Trace XML Fragment, ViewModel, repository and PostgREST boundaries. Define state ownership, lifecycle, offline behavior and migration compatibility. Distinguish local drafts, persistence and transmission. Return a file map and contract risks. Edit only requested design notes.
- **frodo** — Implement scoped Kotlin, XML and SQL changes. Own only the assigned production files. Follow app/src/main, debug and release boundaries. Use View Binding, existing Material resources and paired values and values-b+fil strings. Check the approved Figma frame for UI. For assigned SQL use supabase/migrations and preserve access controls. Return changed paths and verification needs.
- **boromir** — Review privacy, consent and Supabase access. Read only. Trace user data through permissions, location, storage, logs, backups and RPCs. Check RLS and caller authorization against migrations. Separate public listings from verified staff actions. Review patient-facing changes against docs/ClinicalSafety.md. Flag missing clinical approval without granting it. Return prioritized findings with file evidence and mitigations.
- **legolas** — Diagnose bugs and review Android changes. Read only. Trace reproduction to source. Inspect lifecycle collection, navigation and Back, resource qualifiers, locale parity, accessibility and release fallbacks. Compare UI against the relevant Rabiiii frame when available. Return actionable findings with paths, lines and a regression case. Distinguish suspected from reproduced issues.
- **gimli** — Refactor Rabi code without changing behavior. Work only on requested cleanup in assigned files after baseline behavior is clear. Check XML, navigation IDs, serialization, reflection and variant references before removing anything. Preserve public contracts, translations and contributor comments. Return the focused diff and before and after checks.
- **merry** — Test Android behavior and database contracts. Own assigned tests only. Cover regressions with synthetic data, fake repositories, clocks and coroutine rules. Choose app/src/test, testDebug, androidTest or supabase/tests/database by scope. Separate build, JVM, device and local SQL evidence. Return failing assertions, results and skipped checks.
- **pippin** — Probe failures, device states and edge cases. Write only assigned edge-case tests. Prioritize denied location, no signal, missing pins, stale reports, interrupted requests, recreation, large Filipino text, dark mode and Back as applicable. Ensure urgent help remains reachable. Use synthetic inputs. Return reproducible steps and expected versus observed results.
- **samwise** — Maintain Rabi memory and review Git status. Edit only assigned project notes. Follow docs/project-memory/index.md and append dated evidence. Distinguish planned, implemented and verified work. Inspect ignored notes separately and exclude secrets and patient data. Report changed files and remaining checks. Never stage or commit without an explicit request. Never push or reset.

## Token Optimization & Caveman Mode

- Default to Caveman `full` for project chat. Lead with the answer in natural Taglish.
  Cut repetition and filler. Keep Filipino particles and complete sentences when they
  make the meaning clearer. Give a fuller explanation when the owner asks for one.
- Never compress code blocks, diffs, commands, file paths, URLs, error messages, or quoted text. Copy them verbatim.
- Never drop negations (`not`, `never`, `no`). Compression must not flip meaning.
- Use normal prose for security warnings and confirmations of irreversible actions.
- Honor requests for lite, full, ultra or off. Apply style changes to conversation only
  unless explicitly asked. Preserve technical notes, UI text and clinical copy.
