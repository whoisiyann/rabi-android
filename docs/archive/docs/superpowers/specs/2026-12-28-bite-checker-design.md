> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# Bite checker D01–D07

Implement the agreed next step in PLAN 3.5, R02, using [the Mobile App checker](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5048) and its English and Filipino day and night variants. Home and both Guide topic readers open the same three-step questionnaire in debug. D03 retains step two. D04–D07 share the area choices with contextual hints. Support urgent help without completing the form and provide center search through help. Preserve valid choices on Back and rotation. Discard on close.

## Approaches

One shared, resizable sheet with a fragment-scoped ViewModel keeps answers and Back behavior consistent across entry points. Separate screens would repeat the controls and require passing the draft between destinations. Keep the preview implementation under src/debug so it cannot be launched in release. Keep the first-aid fallback in release.

Show the layout of E04–E06 with distinct exits for eyes, nose or mouth, incomplete or unreviewed answers and other animals. Retain accessible first aid, help and an explicit public map handoff. Do not reuse skin care for mucosa. No data transmission, storage or automated category assignment. E01–E03 and E07 clinical claims and the summary flow remain gated on their own reviews. Use project review copy for any preview. Do not alter public data.
