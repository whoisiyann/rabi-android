> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# R04 · B1.03 Location Options

Use the four existing 402 × 874 Rabiiii frames on Mobile App. Inspected the Figma editor via Find on 2026-12-29. EN light 100:5901, FIL light 100:6231, EN dark 100:6561 and FIL dark 100:6891. Keep a centered heading and Back control, location status with crosshair, a city or town chooser and two bottom actions. Use Android insets, scroll for larger text and omit bottom navigation here.

Enter from the town filter or region label. Keep directory info separate. The existing searchable town sheet edits a temporary choice. Apply changes only the area filter, preserving mode, query, type, hours and any still-visible selection. View all Pangasinan centers clears the filters. Back cancels. Neither action writes the Home preference.

Only an explicit crosshair action may request approximate foreground access. Reuse Android permission handling, the existing town matcher and a cancellable lookup. No automatic request or device coordinates in app storage. An unavailable result, denied permission or offline town service must leave manual selection or the province fallback accessible. No new provider or credentials.
