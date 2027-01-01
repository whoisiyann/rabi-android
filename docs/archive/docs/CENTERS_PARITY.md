> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# R04 · Centers design comparison

Pre-implementation review on 30 December 2026 using the [live Mobile App page](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2), design context, interactions and screenshots. B2 and B3 are hidden archives. B1A, B1C and B1D replace those flows. B1B supplies street references. Android owns the keyboard, system bars, permissions and live map. Only verified records can show supply, live hours or intake.

| Figma frame and node | Android surface | Difference at cc12de9 | Target change |
| --- | --- | --- | --- |
| B03–04 55:1764, 71:3301 | TownPickerDialog | Existing shared town picker | Retain all 48 towns and cancel |
| B1.01 98:5041 | view_center_header, item_center | Dense data, no direct Call, no 24 h | Count, town first, type badge, 12-hour schedules, three actions, keep Open now |
| B1.02 98:6073 | fragment_center_list, view_center_map | Map below entire list header | Full street surface, floating controls, Dagupan default, compact access to filters |
| B1.03 100:5901 | fragment_center_area | Existing temporary choice | Retain draft and explicit Apply |
| B1.04 99:7181 | dialog_center_search | Three matches after tall count block | Tappable address rows above keyboard, preserve empty and retry |
| B1.05 100:5954 | view_center_offline | Existing first aid and retry | Keep offline exits and stale addresses |
| B1.06 100:6019 | dialog_center_options | Google Maps only | Open Rabi Map, retain external search |
| B1.07 101:6180 | view_center_map | Centered prose with source | Compact left-aligned card, separate directions and call |
| B1.08 450:9158 | fragment_clinic_details | Archived full page | Sheet with contact fields, provenance, map and call |
| B1.09 458:17503 | Map area chooser | Missing | Group real mapped sites by town with counts |
| B1.10 458:17504 | MapLibreClinicMap | Static overview at minimum zoom | Interactive province, clusters and return |
| B1.11 514:19025 | view_center_map | Route summary appended to card | Preview header, time and distance, follow, steps and call |
| B1.12 514:19044 | Route steps | Missing | Numbered OSRM maneuvers with road names and distances |
| B1.13 514:19063 | CenterLocation | Direct prompt | On-demand rationale and distinct route consent |
| B1.14 514:19064 | MapLibreClinicMap | Recenter can miss first fix | Center on foreground fix, allow exit |
| B1.15 514:19083 | CenterLocation | Message in tall header | Recoverable denied, unavailable and off states |
| B1.16 514:19084 | dialog_clinic_action | Archived contact layout | Compact confirmation with dialer action |
| B1.17 514:19085 | dialog_clinic_action | Missing contact ambiguous | Explain unavailable number, safe dismissal |
| B1.18 514:19086 | ClinicActionDialog | No direct address fallback on card | Explicit no pin, call or external address search |
| B1.19 514:19087 | CenterListFragment | Buried route failure | Retry and external map, preserve destination |
| B1.20 514:19088 | TripState, MapLibreClinicMap | Static route | Follow location and current maneuver, end and clear |

The route origin and road names come from a permitted fix and provider reply. No scripted directions or vaccine examples are used. Unconfirmed hours are informational. For empty towns offer nearest mapped alternatives with permission and municipal health office guidance.


## Implementation review

The later map references refine B1.02, B1.07, B1.10 and B1.14. Rounded floating controls leave the roads visible. A white rim frames each teal medical marker. The destination uses a larger red pin. Names avoid other names, markers and the location button, with the selected clinic placed first. A numbered pin opens the clinic chooser where sites are too close to separate. Zooming out keeps the province overview free of clinic names.

The blue location dot has a white edge and a directional gradient. A reliable rotation sensor supplies the direction while the map is active. Heading stays on the device. The map remains north-up.

On the unfiltered street map, the first in-province fix starts camera tracking. Dragging the map pauses the camera while the blue dot and distances keep updating. My Location resumes tracking. Selecting a clinic or browsing a town keeps that destination in view. The offline map shows the province overview.

The locator requests foreground updates every 500 ms. Providers determine the actual interval. Discard out-of-order fixes and readings older than five seconds. Keep listening during a slow first fix. The marker, camera and preview respect the system animation setting. A new position alone must leave the current preview open without replaying its entry animation.

The later owner brief replaces the previous basemap controls with an edge-to-edge day or night vector map and one scrollable filter row. The preview, details and list share a vaccine badge. Only a current report from the verified data model can supply a stock state. Location access is optional for browsing. A location prompt offers a route to settings or permissions on entry to the map and when requesting nearby results.

[Side-by-side captures and device notes](reference/locator/README.md) pair the current Figma frames with Android. The device owns the keyboard and status area. Search results sit above the keyboard. The shared home navigation retains its existing styling. The location and Open now controls stay available from the list and the map filters. The published 24-hour filter does not grant live status.

The map uses MapLibre with OpenStreetMap attribution. Street detail depends on available tiles. The geographic fallback retains the facility coordinates. Provider instructions and test coordinates differ from the mock drive. No simulated destinations or phone numbers are bundled with the directory. A facility pin may identify grounds rather than a gate. Confirm the entrance directly.

Each listing links to its source. An unavailable phone leads to an explanation. Directions without a pin use an explicit public address search. A road request needs consent and a precise foreground fix. Public listings do not expose supply, referral or queue actions. The existing verified-clinic branches remain separately covered by test fixtures.
