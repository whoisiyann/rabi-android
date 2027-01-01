# Rabi agent instructions

Codex, Claude Code, OpenCode and Gemini CLI share this guide.

## Start here

- Read [contributor instructions](docs/AGENT.md) and the [memory index](docs/project-memory/index.md). Check the startup notes and `git status --short`. Keep unrelated work intact. The current request sets scope. Never start a task just because it appears in memory.
- Use the [documentation index](docs/README.md). Read the [delivery plan](docs/PLAN.md) and [shared tasks](docs/TASKS.md). Route old Roadmap references to [Android tasks](docs/mobile/TASKS.md) or [portal tasks](docs/web/TASKS.md). Use [testing](docs/TESTING.md), [database](docs/DATABASE.md), [security](docs/SECURITY.md) and [clinical safety](docs/CLINICAL_SAFETY.md) for older filenames in runtime prompts. Archived notes are evidence only.
- Preserve Kotlin, XML Views, View Binding, AndroidX Navigation, Material DayNight, the single `:app` module, `com.rabicheck.app`, min SDK 26 and the Gradle wrapper. Use the version catalog. Follow [architecture](docs/ARCHITECTURE.md) and [screen behavior](docs/DESIGN_SYSTEM.md). Figma is visual only. Report unverified visuals.
- Keep first aid offline. Allow setup without a town and manual selection without GPS. Preserve debug-only previews and release fallbacks. Never infer clinical rules from a model or mockup. Separate drafting, saving, consent and sending.
- Before data work inspect [contracts](docs/API.md) and actual migrations. Preserve validation, access controls and RLS. Use synthetic records. Never log secrets, private records or precise user location. Do not publish builds, change hosted services or send data as a side effect.

## Verification and Git

Run the [relevant checks](docs/TESTING.md). Keep live tests opt-in. Report failures and gaps. Review `git status --short -uall`, `git diff`, untracked files and ignored notes separately.
Stage, commit or push only on explicit request. Never force-add private files. Review new paths before changing Git exceptions. Keep local credentials, sessions, Sauron state and backups private. Preview regeneration with `npx sauron-ai@5.0.0 sync --dry-run` before changing customized files.

## Sauron

- Shared Agent Skills live in `.agents/skills/<name>/SKILL.md`. See `.agents/skills/README.md`.
- Read `.agents/anti-patterns.md` before planning non-trivial work.

### Specialized skills

Load only the relevant guide. If skill discovery is unavailable, read the linked file.
Use one copy per task. Claude mirrors these under `.claude/skills/`.

- Use [rabi-design](.agents/skills/rabi-design/SKILL.md) for RabiCheck UI work. OpenCode and Claude have matching copies. Choose the [mobile](docs/mobile/SCREENS.md) or [portal](docs/web/SCREENS.md) behavior before styling. Keep all three copies aligned when editing the skill.
- For timeout, retry, cancellation or degraded service behavior, Aragorn and Pippin
  use [resilience-guide](.agents/skills/resilience-guide/SKILL.md) for Supabase, OSRM and tiles.
- For suspected database latency, Aragorn uses
  [optimize-postgres-queries](.agents/skills/optimize-postgres-queries/SKILL.md).
  Use the Supabase guide for RLS design. Keep performance experiments local.
- For changes to assertions, test exclusions or test configuration, Legolas or Merry
  uses [review-test-changes](.agents/skills/review-test-changes/SKILL.md) on the diff.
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

Use project paths in the [file map](docs/project-memory/project/task-file-map.md).
Roles limit each assignment even if the runtime grants broader tools.

| Role | Boundary and deliverable |
| --- | --- |
| gandalf | Plan slices from PRD, tasks and tests. Cover success, failure and Back. Edit requested planning notes only. |
| aragorn | Trace Android state, lifecycle, service contracts and migration risks. Edit requested design notes only. |
| frodo | Own assigned production files only. Follow variant boundaries, localization and approved SQL scope. Return paths and checks needed. |
| boromir | Read-only privacy, consent, RLS and clinical review. Report risks with evidence. Never grant clinical approval. |
| legolas | Read-only diagnosis and review. Cite files and lines. Distinguish suspected issues from reproduced failures. |
| gimli | Only requested cleanup. Check indirect XML, variant, serialization and reflection references before removal. Preserve behavior and comments. |
| merry | Assigned tests only. Use synthetic fixtures, fake clocks and repositories. Report results by layer. |
| pippin | Assigned edge tests only. Probe permission, offline, stale data, recreation, accessibility and safe exit failures. |
| samwise | Assigned memory notes only. Record verified results and gaps. Never stage or commit without explicit permission. Never push or reset. |

## Caveman mode

- Default to Caveman `full` for project chat. Lead with the answer in natural Taglish.
  Cut repetition and filler. Keep Filipino particles and complete sentences when they
  make the meaning clearer. Give a fuller explanation when the owner asks for one.
- Never compress code blocks, diffs, commands, file paths, URLs, error messages, or quoted text. Copy them verbatim.
- Never drop negations (`not`, `never`, `no`). Compression must not flip meaning.
- Use normal prose for security warnings and confirmations of irreversible actions.
- Honor requests for lite, full, ultra or off. Apply style changes to conversation only
  unless explicitly asked. Preserve technical notes, UI text and clinical copy.
