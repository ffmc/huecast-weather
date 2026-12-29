# Temperature strips

Status: built in the app and the widgets. `design_system/design.md` has the final rules; where this document differs, it wins.

## Why
The horizontal low/high bars in the day list look too much like Apple's weather app. Fran wants something more original that is still quick to read.

## Goal
Replace the bar with a strip showing the temperature through each day and when it rains, in the app's day list and in the widgets' day rows.

Not included: shade on the line charts (tried in a mockup and dropped), and changes to the hourly chart, the daily lines or the list/lines switch.

## Approaches
- **Ribbon:** one band down the week between lows and highs. The numbers do not line up, and Fran did not pick it.
- **Day curves:** a small temperature line for each day. Nearly flat, so hard to read, on widgets.
- **Heat strips (picked):** also show when it rains. In a mild week the days look alike; accepted.

## The strip
- One day, midnight to midnight in the place's time zone, in four blocks with a 3 dp gap: Night 00-06, Morning 06-12, Afternoon 12-18, Evening 18-24.
- Coloured hour by hour with the temperature palette chosen in Settings.
- A rain-coloured line below it covers every hour with at least 0.1 mm.
- Hours without data show the plain track colour.

## App
- Outline icons (moon, sunrise, sun, sunset) in `textSecondary` are shown once, above the first day, centred on their blocks. No names, no hours, and no "Low" or "High" text.
- Each day is one row: the day with its date below, the weather icon with the rain chance below, the low, the strip, the high and the arrow. The rain chance is under the icon at every font size, to give the strip more width. The low is `textSecondary`, the high `textPrimary`.
- Today has a dot at the current time, and its past hours are dimmed.
- Tapping a day still opens its details. Screen readers get the low and high in words.
- The strip leaves below 32 dp, as the bar does now.

## Widgets
- Nimbus Hourly's day rows and Nimbus Daily's day list use the strip. Rows stay on one line, with the low on the left and the high on the right.
- The same four icons are above the strips where there are at least 48 dp for them, up to 130% font size.
- Wind and humidity stay, with at least 72 dp of strip beside them.
- Choosing how many days fit always counts the icon row, so widening a widget never removes a day.

## Data
- Ask Open-Meteo for 10 days of hourly values in the same request, instead of 49 hours.
- Keep the first 49 hours in `hourly` as now. `Summary` and `Outlook` search all of `hourly`, so a longer list would change their results.
- Store time, temperature and rain for the 10 days in a new `WeatherBundle` field, empty by default so saved forecasts still load. Today's earlier hours come from `past`.
- Until the first refresh after the update, rows show the low and high without a strip.

## Design system
Update `design.md` first (Meter, Resizing, the leave order and a new temperature strip component; "day strip" already names the drawing in the sun sheet), then run `gen.py`. Remove `RangeMeter`. Update the widget rules in `CLAUDE.md` and remove `rangeBar`.

## Checks
- Unit tests: splitting hours into days (including clock changes and missing hours), joining rain hours, `hourly` still 49 long, old saved forecasts loading.
- `WidgetResizeTest` and `TokensGuardTest` pass.
- Screenshots of the day list and widgets in dark, light and large font.

## Left to the builder
Exact spacing, how the widget strip bitmap is drawn, and names in code.
