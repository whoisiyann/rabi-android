# Locator review · R04

> Screenshot links open local review files. The images are outside the Git repository.

## Restored screen colors and vector map

The screen palettes match the original app. Open the [directory](final-dark/hosted.png), [map](final-dark/streets.png), [selected clinic](final-dark/hosted-pin.png), [clinic sheet](final-dark/details.png), [province](final-dark/overview.png) or [search](final-dark/results.png) to review the connected English dark-mode run. The directory contains 75 public listings and 30 mapped facilities. The app makes no stock claim on these listings.

The compact Filipino run uses 320 dp width and 130% font size. The [directory](final-compact/directory.png), [pin](final-compact/preview.png), [stock example](final-compact/limited.png) and [permission step](final-compact/permission.png) use test fixtures. No order or call was made.

Compare the [light list](final-light/directory.png), [live vector tiles](final-light/osm.png) and [regional fallback](final-light/regional.png) with the original screen palettes. The [dark onboarding step](final-dark/province.png) and [permission dialog](final-dark/permission.png) show the shared icon treatment.

## Earlier Figma comparisons

The comparison images show the current [Rabiiii Mobile App](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2) frame on the left and an Android emulator on the right. Raw screenshots remain alongside this file. Public directory names come from Supabase. Example Clinic and test contacts appear only in instrumented test fixtures. No call was placed.

| Frame | Side-by-side review | What to look for |
| --- | --- | --- |
| B1.01 | [List](comparison/B1.01-hosted.png) | Public data, three card actions, published hours and an extra Open now control. No vaccine badge on a listing. |
| B1.02 | [Map](comparison/B1.02-streets.png) | The map occupies the screen behind the controls. Real OpenStreetMap tiles, clinic names, count and map attribution vary. |
| B1.03 | [Area](comparison/B1.03-area.png) | The temporary town selection is independent of Home. |
| B1.04 | [Search](comparison/B1.04-empty.png) | The device IME provides the keyboard. Show results remains above it. A matching query produces tappable rows. |
| B1.05 | [Offline](comparison/B1.05-offline.png) | Retry and First aid work even without a directory. This is simulated connectivity loss. |
| B1.06 | [Options](comparison/B1.06-about.png) | Rabi Map and location options plus a separate external service search. |
| B1.07 | [Selected pin](comparison/B1.07-hosted-pin.png) | Clinic type, Details, public address, schedule, Call and Directions. The larger red pin remains selected. Distance appears only after a location fix. |
| B1.08 | [Details](comparison/B1.08-details.png) | A screen with a sheet-style heading and bottom actions. Source and accreditation are specific to a public listing. |
| B1.09 | [Mapped towns](comparison/B1.09-areas.png) | Counts are calculated from available pins. The full province picker still includes uncovered towns. |
| B1.10 | [Province](comparison/B1.10-overview.png) | Zoomable map with clusters. The regional fallback preserves pin selection when street tiles fail. |
| B1.11 | [Route](comparison/B1.11-location-road.png) | Real OSRM response for synthetic origin and destination. Time excludes live traffic. The extra clear action stops tracking. |
| B1.12 | [Steps](comparison/B1.12-steps.png) | The scrollable sheet uses returned maneuvers and road names. |
| B1.13 | [Location request](comparison/B1.13-locate.png) | An explanation appears before any Android permission prompt. |
| B1.14 | [Recenter](comparison/B1.14-centered.png) | A simulated fix drives the dot and nearest sort. The phone heading controls the blue beam. |
| B1.15 | [Location denied](comparison/B1.15-location-denied.png) | The map retains the selected clinic and displays recovery actions. This capture starts from directions. |
| B1.16 | [Phone](comparison/B1.16-call.png) | Contact confirmation shows the published number. Android opens the dialer only after a second action. |
| B1.17 | [No phone](comparison/B1.17-no-phone.png) | Synthetic missing number. Dismissal returns to the existing destination. |
| B1.18 | [No pin](comparison/B1.18-no-pin.png) | Synthetic missing point and number. A public address search remains available without a device location. |
| B1.19 | [Route unavailable](comparison/B1.19-location-offline.png) | A simulated offline trip exercises the recovery panel. Retry and external navigation remain available. |
| B1.20 | [Follow](comparison/B1.20-follow.png) | A live route with a simulated position. The displayed maneuver depends on the geometry. End removes the route. |
| B03 | [All towns](comparison/B03-picker.png) | The shared picker reads the 48 public towns. |
| B04 | [Town search](comparison/B04-picker-search.png) | Android supplies the keyboard for the town query. |

[Search matches](results.png) · [Map filters](filters.png) · [Location sharing](share-notice.png) · [Nearest](nearest.png) · [Off-route update](rerouted.png) · [Compact Filipino layout](fil-compact/hosted.png) · [Source and phone review](../../CENTERS_CALL_LIST.md)

## Display checks

| Locale and display | Street map | Selected clinic | Town list | Route consent |
| --- | --- | --- | --- | --- |
| English light | [Map](streets.png) | [Pin](hosted-pin.png) | [Areas](areas.png) | [Consent](share-notice.png) |
| English dark | [Map](en-dark/streets.png) | [Pin](en-dark/hosted-pin.png) | [Areas](en-dark/areas.png) | [Consent](en-dark/share-notice.png) |
| Filipino light | [Map](fil-light/streets.png) | [Pin](fil-light/hosted-pin.png) | [Areas](fil-light/areas.png) | [Consent](fil-light/share-notice.png) |
| Filipino dark, 320 dp, 130% font | [Map](fil-compact/streets.png) | [Pin](fil-compact/hosted-pin.png) | [Areas](fil-compact/areas.png) | [Consent](fil-compact/share-notice.png) |

## Current vector map

The Android app loads a bundled theme from assets and requests vector streets from [OpenFreeMap](https://openfreemap.org/) with [OpenMapTiles](https://openmaptiles.org/) and [OpenStreetMap](https://www.openstreetmap.org/copyright) data. The province overview uses bundled geography. Earlier comparison images below and above this section are historical.

## Map interactions

The latest visual references guide the round search and filter controls, white-edged medical pins and red destination. The default street layer uses OpenStreetMap through MapLibre. The labels try both sides of a marker, then above or below. Labels without enough room disappear until the map settles at a better zoom. An occupied area includes other names, marker targets, the position dot and the location control. The selected clinic gets first choice. Crowded points open a numbered chooser with street addresses.

[Current position](centered.png) · [Heading example](blue-dot.png) · [Regional fallback](map.png)

The test emulator uses a synthetic GPS location. The heading example sets a test direction of 295° in instrumentation. In the app a rotation sensor and the screen orientation control the beam. With an unavailable or unreliable heading the dot remains visible by itself. Verify compass accuracy on a physical phone and confirm facility entrances with the clinics.
