# Whiter clouds and truer days

Size: small change. Board: v55 (version 1) and v56 (clouds B, snow 2).

## Why
- Grey reads as rain or storm, so dry clouds should look white or light.
- Days say overcast too often: each takes the worst hour from 06:00 to 06:00, nights included.

## Colours
| | Dark | Light |
|---|---|---|
| Partly cloudy | sun or moon outline, lower half `board.cloud` | the same |
| Cloudy (`board.cloud`) | #FFFFFF | #D0D9E5 |
| Overcast, fog (`board.overcast`) | #CBD3DE | #AEB9C8 |
| Storm | unchanged | unchanged |

- Snow in weather blocks, hourly and daily, in the app and both widgets: `board.overcast` with the snowflake and the chance.
- Snow stays white where only an amount is shown: precipitation charts and tracks, and the lines above the day strips.
- Rain is unchanged.

**Changed in 1.13.1** (board v57, version 2): cloudy and overcast differed by only 1.5:1 in dark mode and 1.4:1 in light mode. Now the level tells them apart: partly cloudy fills a third, cloudy two thirds with the sun or moon outline, overcast all of it.

## A day's sky
- A day with a thunderstorm, with snow, or with likely rain keeps its most severe hour, as now.
- Any other day shows its typical sky: its daylight hours ordered clear, partly cloudy, cloudy, overcast, and the middle one taken. Fog, and a wet hour too light to count as rain, rank as overcast.
- Tonight uses its night hours. Today in Huecast Glance uses the daylight hours that are left, or the night ones after sunset.
- A day without enough hours keeps Open-Meteo's own code.

## Cloudy or overcast
- Code 3 is "Cloudy" under 85% cloud cover and "Overcast" from 85%, in blocks and in words, everywhere: current weather, hours, days, city list, both widgets.
- A day uses the average cover of the same hours. Without a known cover it is overcast.

## Also changes
- `design.md` first, then the generated tokens and style guide.
- "How to read Huecast": add Cloudy and a partly cloudy night; snow in its new colour.
- What's new, as 1.13.0. README gallery before pushing.

## Not included
- Treating thin high cloud as partly cloudy. Open-Meteo's code stays the source for hours.

## Approaches
- Clouds: 1 white fills up (picked), 2 white with a sun edge (the same as cloudy on a dark night), 3 all white (no dull days).
- Light mode: A grey half only (half darker than the whole), B one cloud colour (recommended, taken as picked).
- Snow: 1 white (looks like a cloud), 2 the overcast sky (picked), 3 icy blue (close to light rain).

## Checks
- Unit tests first: a clear day with one overcast night hour is clear; a day with one thunderstorm hour stays a storm; a rainy day stays rain; 84% is cloudy and 85% overcast.
- `BoardWidgetTest` for 4.5:1 text, `TokensGuardTest`, and the affected screenshots in dark and light.
