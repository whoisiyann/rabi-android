> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# R04 B1.01 Centers List

Patients and guardians can find published Pangasinan clinics without GPS, registration or a completed checker. Open from the floating Centers tab. Preserve urgent access through + and explicit public Google Maps search. Back returns to the previous destination. Keep private drafts, coordinates and user queries away from the public service.

## Approaches

Load the small provincial directory by cursor and filter locally. This keeps the search private and provides quick filter changes, at the cost of fetching all pages. Per-keystroke RPC calls increase latency and still require local Manila schedule filtering. The Figma prototype illustrates sample navigation. Use the verified public directory and the Y data layout for actual records.

## Screen

Inspect B1.01 EN 98:5041 and FIL 98:5292, dark 98:5543 and 98:5794, Y CenterListItem 163:8755 and 163:8857. Use 20dp gutters, a title and scope help, search, town, Open now, ABTC and RHU filters, List and Map, a state surface or 22dp rounded rows, then the shared floating navigation. Let labels and height grow. A selected clinic reveals its public address inline. Provide a Maps confirmation until B1.02. No sample facility, pin, ranking, calculated distance, inline map, referral or B2 profile in this slice.

Initialize from the saved town. Local changes and Clear all leave the Home preference intact. Distinguish loading, offline or error, empty directory and no matches. Allow retry, refresh and clearing filters. Use verified rows, current Manila hours and only fresh vaccine reports with timestamps and advice to confirm. Failed refresh retains only labeled earlier address data, with no current status. Keep a single in-memory state and stable clinic IDs. Android API 26+, EN and FIL, both themes.
