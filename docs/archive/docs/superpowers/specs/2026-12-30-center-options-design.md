> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.05–07 Centers offline and directory options

## Intent
R04 should keep first aid reachable when the directory cannot load. The user chose the Figma screens and the concise Kotlin/XML style of B1.04. Keep all code comments in touched files to three or four keywords.

## Approaches
A generic error card and platform alert dialogs lose the offline first aid exit and service selection. Use a dedicated offline panel and a two-page child dialog so that a swap replaces About rather than stacking dialogs. Native navigation, the floating dock and local first aid remain shared. Use the live directory only through the existing loader.

## Behavior
Follow the twelve EN/FIL light/dark frames in Rabiiii section 107:6177. Show B1.05 only when a failed load has no cached directory and lacks connectivity. Keep stale rows and the existing map fallback. Retry the current load. Info opens B1.06, with the area picker, Maps, Close and outside dismissal. B1.07 shows the active town or Pangasinan and opens an encoded Google Maps search only after choosing ABTC or RHU. No typed query, GPS, patient or record data in this handoff. Preserve map credits and missing-handler feedback. No changes to remote services.
