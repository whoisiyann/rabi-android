> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B3.01–05 Directions

Implement R04 from the [Mobile App sheet designs](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=107-6207). All five examples share a layout. The selected public clinic supplies the name and town. The details screen retains the street address. Confirming opens a Google Maps search for the name, town, Pangasinan and Philippines. Never send GPS, search history or patient information. Keep B1 service search separate.

## Approaches

Reuse the clinic dialog and give Directions its own XML content and simple Kotlin functions. This keeps the current selection, cancellation, loading checks and contact handling together. A second dialog duplicates lifecycle and inset code. One layout per sample would hardcode directory data.

## Display and behavior

Use the shared sheet heading, 40 dp pin tile, left aligned destination and map reminder, primary action and Cancel. Match the 451 dp baseline at 402 by 874 dp. Support both languages and themes with scrollable content for compact devices. Keep the clinic visible behind the sheet. Back, Close, outside tap and Cancel preserve details. Show an inline error if the link cannot open. Refresh the displayed destination when the clinic changes. Close the sheet when it becomes stale or is removed.

Use existing Android XML Views, Kotlin, View Binding and min SDK 26. Use one line per new Kotlin comment in simple English with three to seven words. Use synthetic records and intercept external launches in device tests.
