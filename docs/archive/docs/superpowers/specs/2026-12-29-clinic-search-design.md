> **Archive** · Historical reference only. Use the [current guides](../../../../README.md) for decisions, safety rules and implementation status.

# B1.04 Clinic Search

## Intent

Let someone find a Pangasinan clinic or town from the Centers List. The owner approved the B1.04 search sheet, Clear, Clear filters, no matches and Show results in English and Filipino, with both themes. Keep Kotlin and XML as readable as the existing screens.

## Approaches

Use a child dialog with the shared Centers state. Keeping inline editing alone misses the approved sheet. A separate directory or draft would duplicate the filters and need another apply policy. The Figma inputs change search immediately and Show results closes the overlay.

## Behavior

Follow [EN light](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=99-7181), FIL light 99:7325, EN dark 99:7469 and FIL dark 99:7613. Use the native keyboard, reusable app controls and a scrollable area above Show results. Keep the existing external Map action. Clear removes the query. Clear filters resets all Centers filters, preserving Home. Show results, keyboard Search, close, outside tap and dismissal return to the filtered list. Distinguish zero matches from empty, loading and failed directories. Use synthetic tests. No new API or clinic data.
