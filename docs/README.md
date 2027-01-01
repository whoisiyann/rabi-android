# RabiCheck development guide

Start with the [project proposal](proposal/Y2S2_Project_Proposal.pdf) and [product requirements](PRD.md). Use the [delivery plan](PLAN.md) for milestones and [folder structure](PLAN.md#folder-structure). Pick a platform below. Dependencies shared by both teams have [S-prefixed task IDs](TASKS.md).

## Choose your workspace

| Development need | Android app | Web dashboard |
| --- | --- | --- |
| Audience | Patient or guardian | Health Office, Admin or assigned ABTC staff |
| Requirements | [R01–R08](PRD.md#mobile-app) | [W01–W02](PRD.md#web-dashboard) |
| Setup | [Run Android](../README.md#run-android) | [Run the separate portal](web/PLAN.md#run-locally) |
| Code and folder structure | [Mobile plan](mobile/PLAN.md) | [Web plan](web/PLAN.md) |
| Work and dependencies | [Mobile tasks](mobile/TASKS.md) | [Web tasks](web/TASKS.md) |
| Screen behavior | [Android navigation](mobile/SCREENS.md) | [Portal screens](web/SCREENS.md) |
| Verification | [Device and JVM cases](mobile/TESTING.md) | [Browser and role cases](web/TESTING.md) |

## Shared references

- **Code and contracts.** Trace [architecture](ARCHITECTURE.md), [database ownership](DATABASE.md) and [API calls](API.md) before changing a field, permission or queue event.
- **UI.** Use the [design system](DESIGN_SYSTEM.md) and [rabi-design skill](../.opencode/skills/rabi-design/SKILL.md). Figma is a visual reference. Actual routing comes from the platform tables.
- **Release decisions.** Read [privacy](SECURITY.md), [clinical safety](CLINICAL_SAFETY.md) and [Ask Rabi](ASK_RABI.md#release-decision) before changing care instructions, AI or intake.
- **Handoff.** Follow the [contributor workflow](AGENT.md), [agent rules](../AGENTS.md) and [verification commands](TESTING.md). Use [project memory](project-memory/index.md) for dated evidence.

## Use the design skill

Ask the coding assistant to use `rabi-design` and name the platform, task and state you want to verify. If the tool cannot discover it, point to the [skill file](../.agents/skills/rabi-design/SKILL.md).

> Use rabi-design for Android M04. Review the clinic card with a long Filipino name, missing pin and no connection. Show which actions remain safe, where Back goes and which XML resources to reuse.

> Use rabi-design for portal WQ1. Design the assigned clinic queue at desktop width and high zoom. Include empty, access denied and session expired states.

## Example handoff

For an hours change, start at W02 and WC1. Verify the assigned staff write in [web contracts](API.md#web-contracts), then check the public response and R04 details in Android. Record the observed hours, missing-hours behavior and a denied cross-clinic edit with synthetic data.

The [archive](archive/) holds [old plans](archive/docs/superpowers/plans/), [specs](archive/docs/superpowers/specs/), [research](archive/docs/reference/) and [database notes](archive/docs/database/). Treat prior commands, flows and test results as history. Only the proposal PDF is shared. Other reference PDFs, screenshots and private notes stay local.
