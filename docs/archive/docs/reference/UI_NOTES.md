> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

> Historical handoff only. Use the [live Figma register](../DESIGN_SYSTEM.md) for measurements and the [plan](../PLAN.md) for scope. This earlier snapshot contains superseded color and layout guidance.

# Rabi Android UI and UX

Use this guide for patient-facing XML Views. Match the [Rabi mobile frames](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2). Borrow the calm pacing, conversational mascot and rounded surfaces of the Tarsi reference. Use Rabi artwork throughout.

## Color roles

Set semantic resources in `res/values/colors.xml` and `res/values-night/colors.xml`. Reuse the same role names in both palettes. Keep one `Theme.Rabi` family.

| Role | Light | Dark |
| --- | --- | --- |
| `rabi_canvas` | `#F9FAFC` | `#0E0E0E` |
| `rabi_intro` | `#FCFCFD` | `#0E0E0E` |
| `rabi_surface` | `#FFFFFF` | `#181818` |
| `rabi_field` | `#F2F4F5` | `#212121` |
| `rabi_outline` | `#DFE3E6` | `#343434` |
| `rabi_text` | `#111827` | `#FFFFFF` |
| `rabi_secondary_text` | `#596470` | `#B5BBC3` |
| `rabi_primary` | `#CBAE92` | `#CBAE92` |
| `rabi_on_primary` | `#111827` | `#111827` |
| `rabi_accent_text` | `#795134` | `#E7C7A8` |
| `rabi_accent_surface` | `#F6EEE6` | `#383029` |
| `rabi_error` | `#B3261E` | `#FFB4AB` |

Use brown for text links on light backgrounds. Tan is for larger fills. Include a check, label or icon for selected, urgent and error states. Use stronger focus and input boundaries when the subtle divider is insufficient. Target 4.5 to 1 for body text and 3 to 1 for essential control boundaries. Test contrast after any color customization.

## Type and spacing

Use Roboto, sentence case and reusable Material text appearances. Keep the wordmark as an image.

| Role | Size / line height in sp | Weight |
| --- | --- | --- |
| Welcome or completion | 32 / 38 | Bold |
| Tour or page title | 26 / 32 | Bold |
| Section, sheet or dialog | 22 / 28 | Bold |
| Body | 16 / 24 | Regular |
| Button or list title | 16 / 22 | Bold or medium |
| Helper and metadata | 14 / 20 | Regular |
| Short date or overline | 12 / 16 | Bold |

The reference frame is 402 × 874. Use dp for dimensions, sp for text and actual system bar and IME insets. Keep 20–24 dp side margins, reducing to 16 dp on narrow screens. Leave 8–12 dp within a group and 24–36 dp between sections. Reduce flexible space and artwork before reducing accessible content. Scroll the body above reachable bottom actions. Allow labels and buttons to grow in Filipino and at large font scales.

## Reusable controls

| Component | Starting dimensions | Behavior |
| --- | --- | --- |
| Primary action | 54 dp minimum face, 20 dp corners, 5 dp lower edge in `#9B7B5D` | Dark text on tan. One dominant action per step. Use a progress label while saving. |
| First-aid shortcut | 48 dp minimum height, 20 dp corners | Tinted surface, medical icon and visible label. Always easy to reach. |
| Option row | 68 dp minimum height, 20 dp corners | Full row responds. Check for selection, chevron for navigation. |
| Language switch | 56 dp minimum, 4 dp inset | Show checked state and accessible selection. Preserve theme and current content. |
| Card | 20–24 dp corners, 16–20 dp padding | Group related information. Reserve shadows for floating controls and overlays. |
| Sheet or dialog | 24 dp inner padding, up to 28 dp corners | Announce the title, show close or cancel, restore focus on dismissal. |
| Navigation | Four labeled tabs and separate + | Retain the selected tab under the quick menu. Change + to close. Back dismisses the menu first. |

## Screen patterns

- **Launch**. Center the tan dog icon above the wordmark. Use a brown field with white lettering in light mode and near-black with tan lettering in dark mode. Let the system splash hand off once. Keep the entrance short and skippable.
- **Welcome and tour**. Start with the clasped-paws pose. Alternate the first-aid kit and map compositions. Keep Back, Next, Skip and Finish predictable. Reserve room for “Laktawan”.
- **Home**. Town on the left, notifications and Settings on the right. Localized weekday and date above a time-aware greeting with bold “Friend!”. Use one mascot beside a speech bubble on a tan band. Give the checker, first aid and any active queue priority over posts.
- **Navigation**. Home, Guide, Summary, Centers. Ask Rabi appears only in +. Keep incident history under Summary. Keep theme selection inside Settings.
- **Ask Rabi**. Transparent head with glasses, about 44 dp wide, no circular backing. Left-aligned assistant text with author label, right-aligned user bubbles, bottom composer above the keyboard. Preserve a direct route to help.
- **Referral**. Visually separate clinic, consent and review. Distinguish the ticket from the changing place in line. Keep the last update visible. Show persistent recovery actions for unresolved requests.
- **Feedback**. Confirm a completed save briefly. Use inline errors for correctable inputs. Never hide a safety instruction or a failed submission in a transient message. Respect reduced motion.

## Artwork and review

Use [the asset page](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15952), including the [app icon](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15976), [wordmark](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15967) and [chat avatar](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=299-15988). Preserve transparency and proportions, folded ears, glasses, white coat and stethoscope. Use lower_snake_case resource names and keep required asset licenses. Avoid baked-in text or rasterized screen layouts.

Review each screen with at least 48 × 48 dp touch areas, TalkBack reading order, keyboard navigation, both themes, 200% text and long Filipino labels. Decorative art should be skipped by TalkBack. Provide an accessible name for every icon-only action. See [Android accessibility guidance](https://developer.android.com/guide/topics/ui/accessibility/apps).
