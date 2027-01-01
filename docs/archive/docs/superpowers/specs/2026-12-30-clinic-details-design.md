> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B2.01–06 Clinic details and contact

## Approved design
Use Rabiiii section 107:6194 for R04. Five clinic states share the same native layout. The service heading identifies limited supply, available supply, closed, no stock and RHU. The sixth frame shows missing contact information. Match mobile spacing, colors, chips, fixed actions, contact sheet and return paths in both languages and themes.

## Scope
Open the selected public record from View clinic or the selected pin card. Keep the filter, map selection and Home town. Use published phone and eligibility from list_centers, validated clinic hours in Manila, and only fresh vaccine reports. Replace preview labels with directory facts. Hide stale claims and stop actions for withdrawn records. Present dialer and Maps confirmations using only public clinic fields. Show the B2.06 fallback for unavailable contact and a usable error if the target app cannot launch.

## Decisions
The existing graph ViewModel already has the public fields and refresh path. A new query per frame or six independent screens would duplicate state. Key the detail by clinic ID, keep it separate from visible filters, and share the handoff sheet. The C03 summary feature is a later milestone. Give eligible users local preparation guidance and state its availability honestly. Never collect or send a summary, call a number or claim a queue entry here.
