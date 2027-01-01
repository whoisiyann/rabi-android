> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# R04 B1.02 Centers Map

Patients can compare published Pangasinan clinics geographically and return to the same filtered list, with no location request. Follow the approved Mobile App frames 98:6073, 98:6364, 98:6655 and 98:6946. Keep the heading, info, Google Maps search, List/Map switch, edge-to-edge map, pin guidance and shared floating navigation. Retain English, Filipino, light, dark, scalable text and a working Back path.

A regional overview with an offline Natural Earth basemap keeps searches private and requires no provider account or tile service. The alternative of a live street SDK adds network, key and policy requirements. This overview is approximate. Preserve the existing confirmed Google Maps search for street-level verification. Directions, GPS, B1.03 and B2 are separate work.

Use only public list_centers coordinates, which the server masks unless verified. Reject malformed and out-of-area pairs without losing the address. Never copy prototype pins or infer clinic locations from towns. Use the list's query, filters and selected ID. Group overlapping markers and allow choosing each clinic. Selection reveals name and address and survives switching layouts. Hide pins after failed refresh. Distinguish loading, offline, empty, no matches and missing coordinates. Keep the list and help accessible throughout.
