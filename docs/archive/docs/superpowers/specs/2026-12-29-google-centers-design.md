> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.02 Google Maps enhancement

Keep the approved List and Map flow for finding verified Pangasinan clinics. Rechecked Rabiiii Mobile App frames 98:6073, 98:6364, 98:6655 and 98:6946 in the editor. Preserve the full-width 402 × 418 reference map, bilingual caption, colored round pins, external search confirmation, filters and dock. No GPS prompt, Places, routing, custom map ID, backend changes or example clinics in production.

## Approaches

Use the standard Google Maps SDK for Android inside the existing screen with the native regional map as fallback. An external-only handoff loses the in-app filters. Replacing the regional map completely would make the screen depend on connectivity.

A restricted Android key is optional at build time. Keep it outside version control. Use the same filtered public pins and chooser. Group markers by their projected 48dp targets as the zoom changes. Render the regional map until tiles load, on missing key or services, network loss, initialization failure or timeout. Keep Google attribution visible. Refresh or re-enter to retry. No offline cache of patient or clinic data. API 26+, English and Filipino, light and dark.
