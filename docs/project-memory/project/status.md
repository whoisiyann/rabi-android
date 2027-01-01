# Status

2027-01-01 · Source snapshot on main at 9dc026c plus local Sauron setup.
See [README](../../../README.md) and `docs/Roadmap.md`.

## Android

- One activity hosts XML Fragment navigation. Onboarding records completion and town.
  AppCompat stores language. Home, town selection and first aid share navigation.
- Guide, wash timer, Health Office posts and topic readers are present. Ask Rabi keeps
  draft text in AskDraftViewModel. Debug overrides expose checker and wound-care steps.
- Centers includes search, list, map, clinic details, dialer and driving directions.
  Location is optional. Route and street services need connectivity. A listing can lack a pin.

## Data and evidence

- PublicClient uses Supabase PostgREST. Towns read the towns table. Centers, posts and
  guides use list_centers, list_posts and list_guides. No Android staff portal here.
- `docs/Testing.md` recorded 75 listings and 30 pins on 2026-12-31.
  These are historical observations. Recheck before quoting live availability.
- The local setup has nine selected skills and nine agent definitions each for Codex, Claude
  Code and OpenCode. Gemini loads GEMINI.md and AGENTS.md. Caveman defaults to full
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
