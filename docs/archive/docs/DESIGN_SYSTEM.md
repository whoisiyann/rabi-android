> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# RabiCheck Android design system

> Screenshot links open local review files. The images are outside the Git repository.

**Centers update · 30 December 2026** · Use the [R04 frame comparison](CENTERS_PARITY.md) for B1.01–20. The updated B1 sections replace the older B2 and B3 details and directions layouts described below. The directory and the routing service supply real names, pin counts and maneuvers. Public listings cannot inherit sample vaccine labels.

**Authority** · [Rabiiii › Mobile App](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2) is the visual reference. Use the current frame and its actual child layers when a local override differs from a library style. [Product requirements](PRD.md), [clinical review](ClinicalSafety.md) and [API contracts](API.md) govern rules and data. No screenshot should become a screen background.

**Snapshot** · 2026-12-26. Read directly from the linked file. The inventory includes 614 direct 402 × 874 frames in mobile page sections, counting language, theme, demo and state variants. Several frames represent one destination. Frame names and sizes were indexed. Detailed measurements are limited to the controls and layers identified below. Recheck edited nodes before coding.

**How to read the tables** · Values are Figma measurements. A dash means no matching variable was found in these two collections. Pending means no Android resource has been assigned. A recorded sample does not approve a global default. Keep the current theme unchanged until review.

## Launch references

| Screen | English | Filipino | Verified hierarchy |
| --- | --- | --- | --- |
| A01 Splash | [Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=81-3229) · [Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=290-10537) | [Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=81-3234) · [Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=290-10546) | App icon above wordmark. Light field #8B5E3C with white lettering. Dark field #0B0B0C with #D9BFA3 lettering. |
| A02 Meet Rabi | [EN](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=20-378) | [FIL](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=20-411) | [Tap-to-continue frame](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=321-11038) governs the peeking mascot in both languages. |
| A03 Welcome | [EN](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-20) | [FIL](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-419) | Wordmark and shortcut, mascot, message, language choice, tour action and Skip. |

The A section has EN and FIL versions of A02–A10. The separate dark launch section contains A01 only. The owner chose the existing Rabi dark palette for A02 through B01. Night resources supply the surface, text and accent colors. `Theme.Rabi.Launch` supplies the background at startup and in the first frame. The XML layout draws the icon and wordmark once. The system bars remain accessible by swiping.

### A01 implementation

Light (local `docs/reference/splash_light.png`) · Dark (local `docs/reference/splash_dark.png`) · [Layout](../../../app/src/main/res/layout/view_splash.xml)

In the 402 × 874 frame, the icon is 123.69 dp square with 16.49 dp above and below it. The 195.43 × 86.91 dp wordmark sits below that padded icon. Center the stack as a unit. Both locales use the same artwork. Resource qualifiers select the background and tint. Tap or wait 1,050 ms for the 200 ms dissolve into A02. A02 waits for a tap before the 360 ms entrance into A03. First aid opens A09 separately. The tour uses a 220 ms fade. A09 returns to the previous screen. Skip and Finish lead to the B01 preview. Continue on B01 opens [A08](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-286) in the selected language. Go to Home opens [C01](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-467). Replay restarts A01. Language returns to A03.

Welcome in light mode (local `docs/reference/onboarding/welcome.png`) · Dark mode (local `docs/reference/onboarding/dark.png`) · Filipino (local `docs/reference/onboarding/fil.png`) · Quick actions (local `docs/reference/onboarding/quick.png`) · Location preview (local `docs/reference/onboarding/location.png`)

### Prototype interactions

| Origin | Trigger and destination | Figma transition |
| --- | --- | --- |
| A01, all four variants | Tap or 1,050 ms → A02 in the selected language | Dissolve, 200 ms, ease out |
| A02, EN/FIL | Tap anywhere except First aid → A03 | Smart Animate, 360 ms, ease out |
| A02 and A03 shortcut | First aid → [A09 Quick Access](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-349) → Back to source | Dissolve, 220 ms, ease out |
| A03 | Language → other A03. Art or tour action → A04. Skip → B01. | Dissolve, 220 ms, ease out |
| A04–A07 EN/FIL | Back and Next move between steps. Skip and Finish → B01. First aid → A09. A07 walk-in question opens A10. | 220 ms fade between steps. A10 uses a native dialog. |

The owner requested tap-only continuation on A02, overriding the prototype timer. Respect real startup readiness and reduced motion. Do not delay urgent help to reproduce a timeout. Keep the A09 shortcut separate from C06 Emergency Help on Home.

### C01 Home controls

The owner's updated reference replaces the fixed-width town control and full-width footer on Home. The town button fits the saved label and wraps within the space before Notifications. The bell and Settings stay at the trailing edge. The four destinations share a floating capsule with a separate circular +. Both surfaces use translucent day and night colors and a fine rim. Android 12 and later add backdrop blur on hardware-accelerated canvases. The last card can scroll fully above the controls.

The capsule and + are 56 dp tall. Their bottom edges sit 16 dp above the screen edge or clear the system navigation inset when it is taller. Home applies this gap once, independent of the taller onboarding inset.

## Color register

Read 19 COLOR variables from `Rabi • Onboarding` (Light, collection 15:3) and 16 from `Rabi • Home` (Mode 1, collection 29:425). The latter use a `Dark/` name prefix. IDs in parentheses omit `VariableID:`. Values use sRGB hex. Record layer opacity separately.

| Figma suffix | Onboarding | Home · Dark/ | Android ID |
| --- | --- | --- | --- |
| paper | #FCFCFD (15:4) | — | Pending |
| bg | #F9FAFC (15:5) | #0E0E0E (29:426) | `rabi_bg` |
| surface | #FFFFFF (15:6) | #181818 (29:427) | `rabi_surface` |
| ink | #111827 (15:7) | #FFFFFF (29:428) | `rabi_ink` |
| sub | #596470 (15:8) | #B5BBC3 (29:429) | `rabi_sub` |
| accent | #CBAE92 (15:9) | — | Pending |
| base | #9B7B5D (15:10) | — | Pending |
| brown | #795134 (15:11) | #E7C7A8 (29:431) | Pending |
| soft | #F6EEE6 (15:12) | #383029 (29:432) | Pending |
| track | #E6E9EC (15:13) | #343434 (29:440) | Pending |
| panel | #F2F4F5 (15:14) | #212121 (29:433) | Pending |
| line | #DFE3E6 (15:15) | #303030 (29:430) | `rabi_line` |
| gold | #FDBF77 (15:16) | — | Pending |
| mint | #E7F3E9 (15:17) | #21372A (29:434) | Pending |
| green | #3C734E (15:18) | #A5D5AE (29:435) | Pending |
| ice | #E6F0FB (15:19) | #1F3147 (29:436) | Pending |
| blue | #305F95 (15:20) | #9DCBFF (29:437) | Pending |
| butter | #FFF1CD (15:21) | #3C321F (29:438) | Pending |
| ochre | #93610D (15:22) | #F4CB7B (29:439) | Pending |
| bubble | — | #151515 (29:441) | Pending |

The five paired roles marked with resource IDs and the separate splash background and wordmark tint are defined in `values/colors.xml` and `values-night/colors.xml`. They are not applied to Theme.Rabi. Check each component for local overrides, including error, disabled, pressed, scrim and focus colors. The dark line variable is #303030. Do not substitute old guide values or infer missing pairs.

## Typography register

Local text styles under `Rabi /`. Numbers are size, line height and tracking in Figma px. Tracking is rounded to two decimals to remove storage precision noise. Preserve per-layer overrides, for example the confirmation title at 144:9283 is 23/29 Bold. Verify font files, licensing, weight and fallback before shipping. Android letter spacing uses em, so divide tracking by text size before testing.

| Style | Family and style | Size / line | Tracking |
| --- | --- | --- | --- |
| display | Roboto Bold | 32 / 38 | -0.8 |
| title | Roboto Bold | 26 / 32 | -0.55 |
| heading | Roboto Bold | 22 / 28 | -0.35 |
| body | Roboto Regular | 16 / 24 | 0 |
| action | Roboto Bold | 16 / 22 | 0 |
| caption | Roboto Regular | 14 / 20 | 0 |
| control | Roboto Bold | 14 / 20 | 0 |
| mini | Roboto Bold | 12 / 16 | 0.65 |
| row | Roboto Medium | 16 / 22 | 0 |
| Home / nav | Roboto Regular | 12 / 16 | 0.12 |
| Home / meta | Roboto Regular | 12 / 16 | 0.38 |
| Home / greeting | Roboto Regular | 25 / 31 | -0.52 |
| Home / friend | Roboto Bold | 25 / 31 | -0.52 |
| Home / label | Roboto Bold | 18 / 23 | -0.27 |
| Home / detail | Roboto Regular | 13 / 18 | 0 |
| Home / name | Roboto Bold | 13 / 18 | 0.1 |
| Home / tile | Roboto Bold | 17 / 22 | -0.2 |

## Layout and component measurements

Use these dimensions for the reference comparison. Treat heights as minimums where text may wrap. Use ConstraintLayout constraints, chains or guidelines for relationships. Convert geometry to dp and text to sp at the agreed reference scale. Verify actual screenshots and font metrics. Never scale the entire phone image.

| Source | Observed in Figma | Android decision or work still needed |
| --- | --- | --- |
| [Primary](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-4) and [Welcome CTA](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-61) | 202 × 54 master, 354 × 54 instance. Radius 20, accent fill, ink label, action text. Shadow #9B7B5D, x 0, y 5, blur 0. | `Widget.Rabi.PrimaryButton` holds initial minimum height, radius and text appearance only. Constrain width to content edges. Confirm pressed edge, disabled color and font. |
| [Back](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-6) and [Skip](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-8) | Back 140 × 54, radius 18. Skip 64 × 48. | Verify different label lengths and back-stack behavior. |
| [First aid](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-10) | 152 × 48, radius 20, 20 × 20 icon, gap 7, control text, soft fill and brown text. | Keep the shortcut accessible during entry and language changes. |
| [Language](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-53) and [Selected option](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-14) | Group 294 × 56, radius 20, gap 4. Selected 141 × 48, radius 16, check 19 × 19. | Announce selection. Check both languages and idle, focus and pressed states. |
| [A03 Welcome](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=17-20) | At 402 width, header and CTA inset 24. Art region 402 × 268. Message width 344, internal gap 10. Language row width 294. Gap 12 between the primary and secondary actions. | Preserve order and artwork aspect. Reduce flexible gaps first. Scroll short windows instead of clipping the CTA. |
| [Town search](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-3590) and [Town picker](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=55-1766) | Field 362 × 52, radius 16, gap 12. Sheet top corners 28. | Native keyboard, list viewport, clear and no-results. Capture focused, error and disabled input specs separately. |
| [Home toolbar](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=52-1511) and [Cards](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=52-1543) | Header 362 × 48. Content inset 20, card gap 12. Checker, queue and post radii 24, 22 and 23. | Use role-specific shapes and content height. Avoid a universal card radius. |
| [Bottom navigation](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=52-1580) and [Quick action](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=30-435) | 378 × 75 destination row, four 75 × 63 slots then a 62 × 62 action slot. Plus face 56 × 56. Gesture example 30 high. | Four tabs and a separate menu action. Distribute width responsively. Replace the gesture example with system insets once. |
| [Confirm deletion](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=144-9273) | Top corners 29, handle 42 × 5. Confirm action 362 × 54, radius 19 and shadow offset 4. | Preserve the difference from Primary. Verify Cancel, outside tap, Back and restored focus. |
| [Suggested question](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-52) | 354 × 68, radius 20, horizontal padding 16/14, gap 10, chevron 22. | Let the row grow with text. Make the entire row one accessible action. |
| [Y data layouts](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=163-8751) | CenterListItem, ReferralDestination, ReferralReceipt and HistoryRow. Width 362, radius 22. | Plan `item_center.xml`, `view_referral_destination.xml`, `view_referral_receipt.xml` and `item_history.xml`. Check missing, long and stale fields. |

### C02 First-aid guide

[English light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-624) · [Filipino light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-1102) · [English dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-1582) · [Filipino dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-2062)

Keep the heading and subtitle above the scrolling list. The 402 dp reference has 20 dp side margins, a 116 dp immediate-care panel with the existing `@drawable/rabi_first_aid_kit` vector in the 96 dp illustration slot (113:9144), then five 78 dp rows separated by 10 dp gaps. Each row has a 44 dp badge, a 22 dp icon or 24 dp calendar, two wrapping labels and an 18 dp chevron. Heights grow with content. The owner selected the C01 floating glass bar for both tabs. Native system bars follow the device insets.

On narrower screens, the illustration uses 80 dp at 360–399 dp and 64 dp below 360 dp so the instructions have room to wrap. The debug preview labels the pending clinical review below the list. The wound row opens F01 in debug. Release keeps First aid with an optional timer. The hidden resume-observation variant needs a real active log.

### F01–F04 Wound care

| Screen | English day | Filipino day | English night | Filipino night |
| --- | --- | --- | --- | --- |
| F01 | [EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-2440) | [FIL Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-2668) | [EN Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-2896) | [FIL Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-3124) |
| F02 | [EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-6900) | [FIL Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7125) | [EN Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7350) | [FIL Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7575) |
| F03 | [EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-6950) | [FIL Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7175) | [EN Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7400) | [FIL Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7625) |
| F04 | [EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7000) | [FIL Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7225) | [EN Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7450) | [FIL Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-7675) |

The 402 × 874 dp reference has a 48 dp Back control, 20 dp side margins and 24 dp insets for the step headings. The three progress segments are 6 dp high with 6 dp gaps. The instruction card starts at 265 dp high and grows with the text. Use the 42 dp droplet tile on F01, the 112 dp first-aid kit on F02 and F03, and the shared Home portrait and bubble on F04. The four response rows start at 55 dp. Keep the center action visible below scrolling content.

The owner requested existing XML vectors only. Use the app's primary button, native system bars and a debug clinical review notice. F01 opens the live countdown on request. Next step works without a timer. The four F04 choices represent reported washing. Show the current choice with a check while H04 is pending. The clinic button opens the existing public map search until Centers is ready.

### Home quick actions

[C04](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=33-1170) uses a 302 dp wide card above the floating plus. The close control shares the plus button’s 56 dp size, end margin and bottom inset. Leave 25 dp above that control, align the card’s end edge to it and let the 72 dp rows grow or scroll for large text. The Home screen stays visible under a 39% navy scrim.

[C05](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=33-1244) replaces the menu with Ask Rabi. [C06](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=64-2253) and [G01](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=64-2263) switch to centered dialogs. Closing any of these returns to Home.

### M.01 Health Office posts

[English light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-9066) · [Filipino light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-9577) · [English dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-10088) · [Filipino dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-10599).

The pinned header leads back to Guide. Reuse the floating navigation with Guide selected. The feed uses 20dp side margins, 12dp gaps and a 22dp card radius. Each card contains the publisher, a topic banner, released body, matching guide action and an external action per source. Use the message, droplet, check and calendar icons for MYTHS, WOUND_CARE, ADVICE and PET_TIPS. Other topics retain a generic guide action. Titles, paragraphs and source labels can wrap.

### D01–D07 bite checker

Use the [Mobile App checker section](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5048) for the seven sheets in each of the four language and theme rows. The sheet is bottom-aligned with a 28dp top radius, 24dp side padding, a pull handle, close button and three progress segments. A row with a detail line is 68dp minimum. Other rows start at 54dp. Let the content grow and scroll with large text. A check marks a previous selection when going Back.

D03 stays on segment two. D04–D07 share the same body parts and change the hint. Use the [E04–E06 layouts](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5049) for the separate rinse, assessment and other-animal exits. During clinical review the preview identifies itself, leaves out category claims and links to the WHO source. Center search, emergency help and checking again remain available without a nurse summary.

One D06 copy adjustment matters for editing. The prototype says to choose “Not sure” after noticing broken skin. That option answers the body area. The app instead points to Back so D03 can be corrected. The help dialog uses a scrollable body to avoid truncating rinse guidance.

### M.02 and M.03 guide topics

The [Guide and Health Office section](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=115-8405) has four rows, English light, Filipino light, English dark and Filipino dark. The second and third frames in each row are the readers. At 402 × 874 the heading is centered beside a 48dp Back target. Keep 20dp margins and rounded 22dp surfaces. Keep the header visible and let the cards and actions scroll together on smaller screens.

M.02 groups instructions under DO and AVOID. Use the shared check and message vectors in 38dp mint and butter tiles. Preserve optional titles, detail text, dividers and external source links. M.03 uses a separate card for each ordered MYTH and FACT pair with ochre and green labels. Follow the English and Filipino frame labels, including Gawin at iwasan and TOTOO. Published guides retain every source link even when the sample frame omits them. Design fixtures show an extra clinical review label. In debug both readers open D01. Release keeps the first-aid action.

### G01–G04 Wash timer

The [timer section](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5051) has four states in each locale and theme. Open the timer from Quick actions or First aid. The debug F01 timer button starts the countdown directly. Outside tap, Back, Stop and Close return to the screen below the overlay.

| Locale and theme | Start | Countdown A | Countdown B | Elapsed |
| --- | --- | --- | --- | --- |
| English light | 64:2263 | 64:2273 | 64:2284 | 64:2295 |
| Filipino light | 64:2315 | 64:2325 | 64:2336 | 64:2347 |
| English dark | 64:2367 | 64:2377 | 64:2388 | 64:2399 |
| Filipino dark | 64:2419 | 64:2429 | 64:2440 | 64:2451 |

Center the 352 × 366 dp surface with 26 dp corners over a 42% navy scrim. Use the 22 dp droplet in a 42 dp ice circle, 16 dp vertical gaps, 292 dp text column and a 302 × 52 dp soft action with 20 dp corners. Title, countdown, body and button use 22, 36, 15 and 16 sp respectively. Allow wrapping and vertical scrolling at larger font sizes.

The owner chose the original Android minutes and seconds display. Keep the Figma layout and show `15:00`, `14:59` through `00:01` on G02 and G03, then show G04. The prototype's seconds counter is an implementation detail. Use the same format as F01. Keep the display awake only while the countdown is visible. Omit the prototype instruction to use another timer. Keep the reminder to seek care immediately in both languages. The elapsed state leaves the F04 answer to the user.

## Resource map

| Responsibility | Location under `app/src/main/res` | Status |
| --- | --- | --- |
| Palette | `values/colors.xml` and `values-night/colors.xml` | Five general pairs available. A01 uses the splash background and wordmark pairs |
| Theme | `values/themes.xml` and `values-night/themes.xml` | Material 3 DayNight and a launch theme with a `values-v31` override |
| Size and text | `values/dimens.xml` and `values/styles.xml` | Initial action and primary metrics only |
| Copy | `values/strings.xml` and future `values-b+fil/strings.xml` | Existing app name. Add matching EN/FIL keys with each component |
| Components | `layout/view_*.xml`, `layout/item_*.xml`, `layout/dialog_*.xml`, `layout/sheet_*.xml` | Phase 2. Use a style when no extra layout is needed |
| Screens and navigation | `layout/fragment_*.xml`, `navigation/`, `menu/` | Phase 3. The activity hosts the A01 preview |
| State and art | `color/` for selectors, `drawable/` for shapes and assets, `font/` when licensed | [Mobile artwork](#mobile-artwork) available |

## Mobile artwork

Android preview with resource names (local `docs/reference/mobile_assets.png`) · [Approved Figma assets](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15953)

The 45 main drawables live in `app/src/main/res/drawable/`. Use `app:srcCompat` with the drawable ID. Match the frame's image bounds in the layout and preserve the aspect ratio with `fitCenter`. Intrinsic sizes are capped at 200 dp per side. Leave full-color artwork untinted.

| Artwork | Resource names | Source nodes |
| --- | --- | --- |
| Wordmark | `rabi_wordmark` | 299:16017 and 299:16020 share the outline. The default brown comes from 299:15967. |
| App artwork | `rabi_app_mark` (gold), `rabi_app_icon` (tan) | 299:15973, 299:15976 |
| Poses | `rabi_calm`, `rabi_standing`, `rabi_happy` | 299:15970, 299:15979, 299:15985 |
| First aid and directory | `rabi_first_aid_kit`, `rabi_clinic_map` | 299:15961, 299:15964 |
| Faces | `rabi_eyes`, `rabi_avatar` | 299:15982, 299:15988 |
| Interface | 35 `ic_rabi_*` icons. The preview shows their suffixes. | 299:16086 through 299:16309, excluding status indicators |

For A01 only, apply `app:tint="@color/rabi_splash_wordmark"` to the wordmark. It resolves to #FFFFFF by day and #D9BFA3 at night. The app drawer icon is unchanged.

The icons and wordmark use Figma vector geometry. The two app marks and seven mascot illustrations were traced from raster sources. The tan icon has transparent corners. Compare edges, color and clear space at the actual screen size during UI review. Icon license text is in `app/src/main/assets/licenses/`.

Only `app/src/debug/res/drawable/` contains `rabi_pangasinan_demo` (299:16023), `ic_rabi_wifi`, `ic_rabi_signal` and `ic_rabi_battery`. Keep system indicators native and use verified clinic data in the directory.

## Copy this checklist for each component or screen

| Record | Value to fill |
| --- | --- |
| Owner and evidence | Designer, reviewer, date, Figma version, URL, node ID, screenshot |
| Variants | EN and FIL, light and dark, orientation and reference widths |
| Layout | Hierarchy, parent constraints, fill/hug/fixed, edge gaps, padding, min/max size, scroll region, IME and inset owner |
| Colors | Variable ID, mode, hex, alpha, overlay, state, Android resource, measured contrast |
| Text | Style ID, family, weight, size, line height, tracking, wrapping, string key and fallback |
| Shape and assets | Corner order, stroke, shadow x/y/blur/spread, icon bounds, crop, transparency, export owner and license |
| Interaction | Entry, exit, Back, dismissal, gesture, transition duration/easing, accessibility action and reduced motion |
| States | Default, pressed, focus, selected, disabled, loading, empty, offline, stale, failure, retry and success. Mark irrelevant states with reason |
| Verification | Build, device/API, width, text scale, locale, theme, expected vs actual, screenshot link, exception owner and decision |

- [ ] Confirm how the observed launch transitions translate to platform splash and reduced motion.
- [ ] Resolve missing dark onboarding references, state palettes and component overrides.
- [x] Check the mobile icon, wordmark and mascot sources against the Android preview.
- [ ] Confirm Roboto files or system-font policy.
- [ ] Compare narrow, reference and wider layouts at normal and 200% text. Test EN/FIL, both themes, TalkBack, keyboard, system navigation, rotation and return paths.
- [ ] Verify touch areas of at least 48 × 48 dp even for smaller visual icons. Check contrast and non-color cues. Record intentional differences before approval.

## Figma section index

Links open the live file. Counts refer only to direct 402 × 874 frames. The first linked example is an entry into a section, not its prescribed start route. See [Plan](PLAN.md) for implementation order and [Testing](Testing.md) for evidence.

| Section | Frames | Sample or purpose |
| --- | ---: | --- |
| [A · Launch & onboarding](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5045) | 20 | [A01 / Splash / EN](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=81-3229) |
| [B · Location & centers](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5046) | 16 | [B01 / Location & disclaimer / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=55-1691) |
| [C · Home & preferences](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5047) | 28 | [C01 / Home / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=31-467) |
| [D · 3-tap checker](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5048) | 28 | [D01 / Animal / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=34-1370) |
| [E · Exposure guidance](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5049) | 28 | [E01 / Category I / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=82-5161) |
| [F · Wound care](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5050) | 16 | [F01 / Wound care • 1 / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-2440) |
| [G · Wash timer](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5051) | 16 | [G01 / Wash timer / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=64-2263) |
| [H · Incident helper](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5052) | 32 | [H01 / Tell Rabi / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=85-4693) |
| [I · Review & history](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5053) | 24 | [I01 / Prepare draft / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=83-4221) |
| [J · Referral & consent](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5054) | 20 | [J.01 / Choose center / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=83-5221) |
| [K · Queue & tracking](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5055) | 24 | [K.01 / Receipt / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=84-4365) |
| [L · Health Office / Web](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=90-5056) | 0 | Web reference only |
| [B1 · Center locator](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=107-6177) | 28 | [B1.01 / Bite centers • List / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-5041) |
| [B2 · Clinic details & calls](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=107-6194) | 24 | [B2.01 / Clinic details / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5385) |
| [B3 · Directions](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=107-6207) | 20 | [B3.01 / Directions / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6081) |
| [M · Guide & Health Office](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=115-8405) | 12 | [M.01 / Health Office feed / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-9066) |
| [N · Pet observation](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=115-8470) | 24 | [N.01 / Observation setup / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=113-11166) |
| [O · Incident history](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=129-7198) | 24 | [O.01 / Incident details / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=123-6998) |
| [P · Summary questions](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=129-7219) | 28 | [P.01 / Review answers / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=124-6425) |
| [Q · Summary help & validation](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=129-7232) | 24 | [Q.01 / Other concerns / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=125-6802) |
| [R · Ask Rabi · Chat controls](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=137-8350) | 16 | [R.01 / Topics / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=136-7275) |
| [S · Ask Rabi · First aid](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=137-8363) | 24 | [S.01 / First / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=136-8638) |
| [T · Ask Rabi · Care and recovery](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=137-8376) | 20 | [T.01 / Clinic / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=136-10342) |
| [U · Ask Rabi · Conversation](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=141-10882) | 24 | [EN.L / Chat • Keyboard](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=141-8342) |
| [V · Settings & privacy](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=144-12802) | 24 | [V.01 / System / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=144-9238) |
| [W · Custom app color](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=144-12815) | 32 | [W.01 / #CBAE92 / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=144-10002) |
| [X · Referral entry & patient review](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=148-9386) | 16 | [X.01 / Referral hub / EN.L.](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=147-12313) |
| [Y · Android XML / Data states](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=163-8750) | 0 | Four data boards at 402 × 1016 |
| [Z · QA / Recovery & alternate states](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=170-9371) | 4 | [Z.01 / QA / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=170-9372) |
| [A01 · Dark launch / EN + FIL](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=290-10536) | 2 | [A01 / Splash / EN / Dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=290-10537) |
| [J + K / Registration scenarios & clinic handoff](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=302-9183) | 16 | [K.02b / Place updated / EN Light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=302-9193) |

Component sources include [Artwork](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-2), [Controls](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=16-3) and [Home controls](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=30-418). [Earlier UI notes](reference/UI_NOTES.md) are retained for historical context only.

## Optional location

[B01](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=55-1691) opens [B02](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=55-1752) before the Android permission request, or [B03](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=55-1764) without location. The search row enters [B04](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=71-3301). Native permission UI, status indicators and keyboard use device settings. B02 uses the existing dark tokens. Both sheets use the design's 28 dp top corners, 52 dp field, 56 dp rows and local vector assets.

### B1.01 Centers List

Inspected the Mobile App frames in the Figma editor using Find. The connector requested reauthentication. References are [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-5041), [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-5292), [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-5543) and [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-5794). The [Y data layout](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=163-8755) and [Filipino dark variant](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=163-8857) define the card.

At 402 × 874dp the header uses 20dp side margins, a 50dp search field, 48dp minimum filter targets and the List / Map selector. The 362dp row starts at 206dp with a 22dp radius and grows for long labels. Use the app’s floating dock, native system bars, Rabi icons and color roles. The list glyph is a local vector. The prototype sample links become refresh and explicit external search. Public data replaces sample names. Show the town and type until verified distances are available. View clinic expands the address and verification time while B2 is pending.

## B1.02 Centers Map

Inspected [English light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-6073), [Filipino light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-6364), [English dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-6655) and [Filipino dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=98-6946) on the Mobile App page using Find in the Figma editor. The connector required reauthentication. The 402 × 874 reference has a 229dp top area, approximately 418dp of full-width geography and a centered caption above navigation. The native header shares the existing 20dp gutters, title, info action, search icon and segmented control. The top search row asks before handing off a general search to Google Maps. List restores the local filters.

Use the existing floating navigation. Real geography replaces the prototype illustration. Only verified directory coordinates become pins. The brown and green discs use the app pin vector. Green and the selected state indicate selection, independent of opening hours or vaccine supply. A numbered group opens a choice of clinics. Keep the selected name and address visible in the caption. Never draw sample clinic positions or infer a facility from a town label.

### B1.02 street map

The latest Android brief supersedes prior map treatments. Use a single MapLibre vector style per theme. The map extends to all edges. Apply safe insets to the header, 52 dp search pill, horizontal filters and floating card. Leave the navigation visible below the preview. Draw white-rimmed category circles at 28 dp with 48 dp hit targets, a red selected marker and a numbered choice for overlapping targets. Give the selected label priority and omit labels that cannot fit. The province overview remains available when tiles fail.

Keep the original app colors outside the map. The screen background is #F9FAFC by day and #0E0E0E at night. Card surfaces are #FFFFFF and #181818. The map has its own neutral surfaces and sand primary action. In the list, use three equal actions with 8 dp gaps and stack them on narrow layouts. Display a vaccine status badge on each row, preview and details. Treat absent, expired, unverified and stale reports as unknown.

### B1.02 province overview
The owner-approved scope replaces the initial Dagupan crop with the full Pangasinan silhouette. Keep the four original frame references for header, footer, spacing, pin artwork and palette. The province overview uses the app’s own labels with halos and collision checks, clipped roads, a thin brown outline and blue background. A 48 dp upper-right control restores the extent on live maps. Keep the clickable OpenStreetMap credit in its own row below the map to prevent overlap with southern pins at large text sizes. Zooming shows OSM streets with the surrounding area masked. An offline map preserves the same extent and pin selection without street gestures.

### B1.03 Location Options

Inspected four Mobile App frames in the Rabiiii Figma editor through Find while the connector required reauthentication. See [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-5901), [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6231), [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6561) and [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6891).

At 402 × 874 use the centered Search area heading, 48 dp Back, 20 dp gutters, 308 dp status panel, 52 dp crosshair, 16 dp gap and a 172 dp town card with a 56 dp picker. The primary and secondary actions follow the flexible gap above the navigation inset. The page scrolls for compact devices and larger text. Use the existing Rabi back, crosshair, map pin and chevron assets, native town sheet and real keyboard. The region label opens this screen and the adjacent info icon retains the directory explanation.

### B1.04 Clinic Search

Reference frames in Rabiiii are [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7181), [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7325), [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7469) and [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7613).

At 402 × 874 dp the sheet starts 74 dp below the top. Use 20 dp gutters, the 42 × 5 dp handle, a 48 dp close target, a 52 dp search row and a 250 dp minimum feedback panel. The close and search vectors use the existing Rabi artwork. Keep Show results above the real keyboard. Allow the sheet content to scroll when vertical space runs out.

The List search opens B1.04. The Map search keeps its external confirmation. Typing updates the same filters as List and Map. Clear only erases text. Clear filters also resets the area, type and Open now. The prototype shows the no-match case. When the directory has matches, show the count and the first three names with towns. Show results and keyboard Search close the sheet and reveal all matching cards.

### B1.05–07 Centers options

| Screen | English | Filipino | English dark | Filipino dark |
| --- | --- | --- | --- | --- |
| B1.05 Centers offline | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-5954) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6284) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6614) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6944) |
| B1.06 Directory information | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6019) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6349) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6679) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7009) |
| B1.07 Google Maps | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=101-6180) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=101-6269) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=101-6358) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=101-6447) |

At 402 × 874 dp the offline screen keeps the directory title, local first aid and retry. The 614 dp information sheet opens the existing area picker or switches to the 484 dp service sheet. Both use the clinic search handle, heading and close button. A scrollable body keeps the bottom action in reach on short screens and with larger text.

The map search shows the active town or Pangasinan. Choosing a service sends an encoded query for that service and area. The map itself carries the credits for the province outline and roads. OpenStreetMap attribution stays next to the live map.

### B2.01–06 Clinic details

| State | English | Filipino | English dark | Filipino dark |
| --- | --- | --- | --- | --- |
| B2.01 Limited supply | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5385) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5834) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6283) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6732) |
| B2.02 Available supply | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5472) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5921) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6370) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6819) |
| B2.03 Closed clinic | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5563) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6012) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6461) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6910) |
| B2.04 Out of stock | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5655) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6104) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6553) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7002) |
| B2.05 Rural health unit | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-5747) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6196) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-6645) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7094) |
| B2.06 Contact | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6054) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6384) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6714) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7044) |

At 402 × 874 dp, use a centered title, 48 dp Back target, 20 dp gutters and 12 dp between the notice, contact card, hours and visit questions. Keep actions outside the scrolling clinic information. The contact sheet has a 459 dp reference height, shared heading and an explicit Close when the clinic has no published phone.

The Figma section labels describe the states. Replace the sample clinics and masked numbers with public directory fields. Show Manila hours and dated, unexpired reports only. Always use a clinic ID for navigation. Show the current contact before handing off to another app, and preserve the original list or map on Back.

### B3.01–05 Directions

The [Directions section](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=107-6207) has five sample destinations in four combinations of language and theme. All 20 frames use the same sheet. The prototype assigns three close actions and one Google Maps search to each frame.

| Destination | English | Filipino | English dark | Filipino dark |
| --- | --- | --- | --- | --- |
| B3.01 | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6081) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6411) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6741) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7071) |
| B3.02 | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6111) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6441) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6771) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7101) |
| B3.03 | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6141) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6471) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6801) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7131) |
| B3.04 | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6171) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6501) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6831) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7161) |
| B3.05 | [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6201) | [FIL light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6531) | [EN dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-6861) | [FIL dark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=100-7191) |

On the 402 × 874 dp reference, the sheet starts at 423 dp and measures 451 dp. Use a 42 × 5 dp handle, a 48 dp close button and a 40 dp pin tile. The 92 dp destination row contains the clinic name at 17 sp and town at 15 sp. The 15 sp reminder comes before the fixed actions. Allow the row to grow for long text and scroll the content on small screens. Leave the gesture bar to Android.

Read the name and town from the selected clinic, including after a refresh. The street address remains on the details screen. Confirming opens the public search with the same province and country as the other Centers searches. The overlay closes with Cancel, Close, Back or a tap outside.
