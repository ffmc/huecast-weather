# Tap to switch the widget chart

Status: approved by the user on 2026-12-29. Branch: `tap-widget`.

## Intent
Let the user switch between hours and days very easily, by touching the chart, without a button that takes space from the metrics.

## Behaviour
- Nimbus Hourly and Nimbus Daily stay separate widgets. Each starts on its own chart.
- On the medium size, touching the chart swaps hours and days in place. Touching anywhere else opens the app.
- Medium means: current conditions on the left, a chart on the right, no day strips and no three-column grid. Any widget resized to that shape counts.
- The left side is identical before and after a tap: the widget's own metrics, sizes and width.
- Each placed widget remembers its chart, also after a refresh. At other sizes it shows its normal layout and a tap anywhere opens the app.
- Both charts must fit complete in the space beside the left column; where the other one does not fit, there is no switch.

## Explanation
- A setup screen opens when Hourly or Daily is placed. It says: touch the chart to switch between hours and days on the medium size; hold the widget to resize it for more or less detail. One button, "Add widget".
- The descriptions in the widget picker mention both.

## Time-of-day icons
- About 4 dp closer to the first strip, with the same amount added above them. No day row is lost at any size.

## Approaches
- **Swap only the chart (chosen):** the left side never moves.
- **Swap to the other widget's full layout:** slightly less code, but the metrics on the left could change on a tap.
- **One merged widget:** rejected by the user; it would also remove Daily widgets already placed.

## Limits
- No visible toggle, no change to Nimbus Glance, no new setting in the app.
- `design.md` changes first; colours, sizes and controls come from the existing tokens.
- Verified by unit tests and screenshots. The tap itself needs a phone.
