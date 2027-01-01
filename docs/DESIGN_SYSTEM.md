# RabiCheck design system

[Rabiiii](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii) supplies visual references only. The [PRD](PRD.md), access rules and platform conventions determine behavior. Ignore prototype links, sample data and button destinations. The [Rabi design skill](../.opencode/skills/rabi-design/SKILL.md) gives the reusable palette, component recipes and review steps.

## Visual baseline

The live file required reauthentication. Local exports were available for Home (`31:467`), patient details (`83:5352`), tracking (`84:4365`), staff (`208:537`) and Admin (`261:1200`). These are snapshots. Exact agreement with the latest frames remains unverified.

| Design choice | Android app | Web dashboard |
| --- | --- | --- |
| Hierarchy | Put the next safe action near the top. Use one clear heading, a short explanation and familiar action labels. | Show the authorized workspace and clinic first. Keep search, filters and the principal action near the data they affect. |
| Composition | Use a warm welcome area, rounded white or dark cards and small tinted icon surfaces. Reserve the mascot for orientation and support. | The snapshots use a light navigation rail, muted active section, compact toolbar and white list area. The current portal uses cards. Treat the rail as a visual target. |
| Type | Use [Android text styles](../app/src/main/res/values/onboarding_styles.xml). Let Filipino labels wrap and respect font scaling. | Reuse the portal’s Geist and system fallback. Keep text labels alongside compact status indicators. |
| Actions | Preserve access to First aid and Centers. Keep the current selection clear. Separate editing, confirmation and sending. | Keep destructive actions apart. Confirm the subject of a change and restore keyboard focus after closing a dialog. |
| Feedback | Label unavailable, stale or missing values in text. Preserve safe local actions when requests fail. | Show the last confirmed public value on conflict. Clear sensitive views when authorization is lost. |

## Target flow

The platform tables define each screen’s purpose, actions, destination, Back behavior, empty, loading, error and offline states. **New** identifies a missing screen. **Changed** explains a correction to existing behavior.

| Screen group | Entry and destination | Exit and failure rule |
| --- | --- | --- |
| [Android setup and help](mobile/SCREENS.md#screen-table) | Welcome or Home → First aid → Centers. Optional approved checker → guidance. | Back returns to the caller. Never require a network, location or chat response for urgent help. |
| [Android intake](mobile/SCREENS.md#back-and-interruption-rules) | Incident → summary → eligible ABTC → consent → receipt. Ask Rabi stays separate. | Editing resets consent. Recover an uncertain result before retrying. |
| [Web administration](web/SCREENS.md) | Authenticated role → clinic, guide or staff access review → refresh. | Cancel returns to the list. Denied actions leave server state unchanged. |
| [Web intake](web/SCREENS.md#workflow-details) | Assigned clinic → queue → case → arrival → service. | Clear details on return. Offline or revoked access blocks private work. |

## Review a design

Identify the requirement, role and platform. Compare with the closest existing component before introducing a new one. Include a normal, empty and interrupted state in review. Record the frame or source used, differences from it and why. Validate with [Android checks](mobile/TESTING.md) or [web checks](web/TESTING.md). Never declare visual parity from source inspection alone.
