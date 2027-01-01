# Status

2027-01-01 · Local documentation review against Android `8359b2b` and the
separate [portal checkout](../../web/PLAN.md#folder-structure) at `2c495ac`.

- The [PRD](../../PRD.md) defines objectives, roles and acceptance criteria for both clients.
  Setup can skip the town. Manual selection needs a loaded list but no GPS.
  R03 remains partial. The full wash steps are debug only.
- The portal has clinic publication, Admin access controls and staff phone and supply updates.
  Staff hours, guide editing and intake still lack portal controls.
- [Gemini access](../../ASK_RABI.md#release-decision) is blocked pending approval.
- The three [rabi-design](../../../.agents/skills/rabi-design/SKILL.md) copies matched
  and passed static validation. Runtime discovery remains unverified.
- Visual checks used local snapshots and Android resources. Live Figma access, hosted
  behavior and deployment were unverified. No builds or live tests ran for this review.

## Earlier tool checks

- The original Sauron setup selected nine skills and nine agent definitions for Codex,
  Claude Code and OpenCode. Gemini loads GEMINI.md and AGENTS.md. Caveman defaults to full
  with concise, natural Taglish for project chat.
- The Rabi workflow in root AGENTS.md routes work by scope and risk. OpenCode loaded
  all nine customized prompts. In a read-only Codex CLI smoke test, all nine agents
  answered role-specific prompts. Gandalf needed a fresh-context retry. A new Codex
  session recognized Caveman Full. End-to-end feature work and live delegation
  in other tools remain unverified.
- Selective Git rules allow the shared agent setup and eight memory notes.
  Private sessions, installation state and backups remain local.
- Gradle resolved all five Android verification tasks in a dry run. No compilation,
  tests, lint, device checks or live data verification were performed for this setup.
