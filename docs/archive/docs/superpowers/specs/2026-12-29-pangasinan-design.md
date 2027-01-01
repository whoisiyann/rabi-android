> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# M3 R04 • B1.02 Pangasinan only

Approved by the owner on 2026-12-29. Open on the whole province, including Dagupan and islands. Constrain panning and zooming and hide surrounding geography. Provide a one-tap return to the overview. Keep the list, filters, clinic selection, clusters and confirmed external search.

Use the existing Rabi day/night colors, light blue water, warm land, a brown edge, legible labels, brown pins and green selection. The existing MapLibre + OSM street map stays free of keys or billing. The packaged offline view uses the same border. Preserve EN/FIL, 48 dp touch targets and Android 26+. No GPS, Home marker, offline tile downloads or satellite imagery.

A camera rectangle alone exposes neighboring places. Use a boundary mask as well as camera constraints. A faded exterior leaves other provinces visible. Only render verified in-province points and keep addresses available if coordinates are unusable. Use attributed public geographical data for display, not legal boundary decisions.
