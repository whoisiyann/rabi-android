---
name: rabi-design
description: Design, implement or review RabiCheck Android XML screens and staff web portal UI. Use for Rabiiii Figma comparisons, layout, typography, color, navigation, forms, clinic maps, consent, queues, localization and accessibility, including when Figma is unavailable.
---

# RabiCheck UI and UX

Help a worried patient find the next safe action quickly. Help staff see which clinic and record an action affects. Use calm language, warm neutrals, readable labels and predictable controls.

## Start with the task

1. Match the request to a [requirement](../../../docs/PRD.md#feature-status) and role. Select the [Android](../../../docs/mobile/SCREENS.md) or [web](../../../docs/web/SCREENS.md) screen table. Identify the entry, main action, destination and Back behavior.
2. Inspect the nearest working component. Reuse existing resources, assets and states. Use [Rabiiii](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii) for appearance only. Ignore prototype links and example clinical or clinic data. If inaccessible, use the recipes below and [documented snapshots](../../../docs/DESIGN_SYSTEM.md#visual-baseline). State which visual details remain unverified.
3. Write down the information order and failure path before styling. Add only controls with a real action or clearly mark them as proposed in a design spec. Never make a blocked feature appear live.

## Android visual language

Use Kotlin, XML Views, Material DayNight and existing View Binding. Inspect [colors](../../../app/src/main/res/values/colors.xml), [accents](../../../app/src/main/res/values/onboarding_colors.xml) and [night resources](../../../app/src/main/res/values-night/). The following are reference values. Use resource names in layouts.

| Resource after `rabi_` | Day | Night | Use |
| --- | --- | --- | --- |
| `bg` / `surface` | #F9FAFC / #FFFFFF | #0E0E0E / #181818 | Page and card |
| `ink` / `sub` | #111827 / #596470 | #FFFFFF / #B5BBC3 | Headings and supporting text |
| `line` / `panel` | #DFE3E6 / #F2F4F5 | #303030 / #212121 | Dividers and quiet controls |
| `brown` / `soft` | #795134 / #F6EEE6 | #E7C7A8 / #383029 | Brand icon and warm tile |
| `green` / `mint` | #3C734E / #E7F3E9 | #A5D5AE / #21372A | Positive cue with a label |
| `blue` / `ice` | #305F95 / #E6F0FB | #9DCBFF / #1F3147 | Information and guide tile |
| `ochre` / `butter` | #93610D / #FFF1CD | #F4CB7B / #3C321F | Tip or caution with plain text |

- **Type.** Reuse [onboarding styles](../../../app/src/main/res/values/onboarding_styles.xml). Sans-serif size/line height in sp is 32/38 display, 26/32 title, 22/28 heading, 16/24 body and 14/20 caption. Reserve 12/16 bold labels for short metadata. Allow two or more lines for long actions. Avoid fixed text heights.
- **Spacing.** Start with the closest layout. [Home cards](../../../app/src/main/res/layout/view_home_cards.xml) use 20dp outer gutters and 12dp between groups. [Center rows](../../../app/src/main/res/layout/item_center.xml) use 16dp padding. Reuse `bg_home_surface` for a 22dp corner. Group related rows in one surface with quiet separators.
- **Actions.** The [primary dimensions](../../../app/src/main/res/values/dimens.xml) use 54dp minimum height, 20dp radius and 16/22sp type. Preserve the tan `rabi_accent` face, darker `rabi_base` edge and `rabi_button_ink` label where the raised action is used. Use a neutral secondary action. Keep at least 48dp touch targets and allow stacked buttons at large text sizes.
- **Movement.** Reuse existing pressed states, sheet transitions and progress feedback. Keep focus on the result of an action. Avoid decorative loops, automatic page changes or motion required to understand a warning. Respect reduced motion.

## Android recipes

- **Home.** Place town and utilities above the greeting. Let the supplied dog artwork overlap the warm band without covering text. Follow with the main help card, paired actions, then smaller service rows. Keep content above the [bottom navigation](../../../app/src/main/res/layout/view_home_navigation.xml) and system insets.
- **First aid and checker.** Lead with the action or question. Show one step, readable progress, a way to correct the last answer and an immediate care exit. Use approved copy only. The timer is optional. Keep unreviewed categories out of release.
- **Locator.** Pair a list with the map. Keep search, selection and current area stable. Show facility type, name, address and supported actions in that order. For missing pins retain the address. For expired supply say it is stale. Never infer accreditation or available care from color.
- **Patient details and review.** Use a small step banner, persistent field labels and grouped editable rows. Explain corrections inline. Show the actual recipient and summary before an unchecked consent control. An edit invalidates prior consent. Keep submission distinct from preview and stop double taps.
- **Receipt.** Put clinic, ticket with clinic date, position, last update and next safe action on one readable surface. Label stale information. Do not imply that a person should wait before seeking care.
- **Ask Rabi.** Separate local topics and the question from incident entry. Keep First aid visible above the keyboard. Follow the [Gemini block](../../../docs/ASK_RABI.md#release-decision). Never turn a chat into a report.

## Web portal recipes

Use the authenticated [portal source](../../../docs/web/PLAN.md#folder-structure). Match `dist/portal/portal.css` before adding a token. The current CSS uses Geist 16px/1.5, page #F8FAF7, white surfaces, ink #172921, quiet #50665A, accent #7C4B30, soft #F2EEE6 and line #E0E5DF. Main content is at most 1160px wide with 20px gutters, 24px grid gaps and 12px action gaps.

- For a dashboard design, use a light rail with a warm selected item, a compact section label, clear heading and one dark brown primary action. Group filters above a clean white table. Use short column headings and a dot plus text for status. Do not assume this rail already exists in the portal.
- Keep clinic identity and role visible. Put patient details behind authorized case selection. On narrow screens move secondary data into details while keeping the dated ticket, state and action legible. Never copy test names or credentials.
- Provide visible keyboard focus, table headers, labelled fields, a dialog title, Escape to cancel and focus return. Lock repeat saves while pending. Confirm a change only after the server acknowledges it. Clear private views on lost access.

## Review before handoff

Check loaded, empty, loading, error, offline, denied and interrupted states as relevant. Verify contrast, non-color cues, focus order, Back or Escape and long text. Localize Android strings in `values` and `values-b+fil`. Test day and night with narrow width, keyboard and larger fonts. Check portal zoom and keyboard-only use. See [test procedures](../../../docs/TESTING.md).

For clinical or intake screens read [clinical safety](../../../docs/CLINICAL_SAFETY.md) and [privacy](../../../docs/SECURITY.md). Never invent advice, clinic data, role rights or test outcomes. Report the requirement, reused components, intentional differences, evidence and untested states.
