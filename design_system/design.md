---
version: alpha
name: Huecast
description: The visual system for the Huecast Android weather app and its Home Screen widgets.
colors:
  background:    { light: "#F6F5F2", dark: "#0A0C0F" }
  surface:       { light: "#FFFFFF", dark: "#1B1F26" }
  surfaceRaised: { light: "#EFEDE8", dark: "#262B34" }
  segment:       { light: "#FFFFFF", dark: "#3A414D" }
  border:        { light: "#E6E3DD", dark: "#30363F" }
  textPrimary:   { light: "#15171A", dark: "#F1F2F4" }
  textSecondary: { light: "#666B73", dark: "#959BA5" }
  textDisabled:  { light: "#A2A6AD", dark: "#5D636D" }
  focusRing:     { light: "#15171A", dark: "#F1F2F4" }
  sun:           { light: "#F2A93B", dark: "#FFB84D" }
  onSun:         { light: "#15171A", dark: "#15171A" }
  danger:        { light: "#C9382A", dark: "#FF6B5E" }
  onDanger:      { light: "#FFFFFF", dark: "#15171A" }
data:
  rain:     { light: "#2B6FBF", dark: "#5EA2F0" }
  wind:     { light: "#12806F", dark: "#22B8A0" }
  humidity: { light: "#1A7F9C", dark: "#4CC3E0" }
  air:      { light: "#5E7391", dark: "#8DA2C0" }
levels:
  good:     "#5DB075"
  fair:     "#A3B84F"
  moderate: "#E8B931"
  high:     "#F28C28"
  veryHigh: "#E5484D"
  extreme:  "#9B59D0"
  unknown:  "#8B929C"
ramps:
  rain:     ["#8A93A0", "#8FD0FF", "#3D86DA", "#1F4FB8", "#7C3AED"]
  wind:     ["#8A93A0", "#8FE6D2", "#22B8A0", "#0E7F86", "#7C5CD6", "#B03A6E"]
  humidity: ["#E8B931", "#5DB075", "#4CC3E0", "#1A7F9C"]
  air:      ["#4F6077", "#6F84A3", "#94A8C4", "#B9C7DA"]
drawings:
  sunNight:       "#1B2A4A"
  sunTwilight:    "#5468A0"
  sunGolden:      "#F2A93B"
  sunDay:         "#F7D774"
  horizonSky:     "#7FB3F0"
  horizonSkyLow:  "#CFE4FA"
  horizonFar:     "#8CA3BD"
  horizonNear:    "#4F6D8F"
  horizonFog:     "#E6EBF0"
moon:
  moonLit:   { light: "#C3CAD6", dark: "#E9ECF2" }
  moonShade: { light: "#5F6A7E", dark: "#3A4252" }
widget:
  background:   { light: "#F1F4F9", dark: "#1A212C" }
  ink:          { sky: "#FFFFFF", light: "#1B2433", dark: "#FFFFFF" }
  inkSecondary: { light: "#44546A", dark: "#B4C2D4" }
  rainOnSky:    "#A8D4FF"
  padding:      { horizontal: 16, vertical: 12 }
  type:
    temperature: [46, 38, 32, 26]
    headline:    [24, 19, 16, 13]
    value:       14
    metric:      13
    small:       12
    axis:        11
  weatherIcon:  [32, 24, 16]
  daySky:
    clear:        ["#205196", "#4477AB"]
    partlyCloudy: ["#2A568C", "#4E769C"]
    cloudy:       ["#485769", "#657585"]
    fog:          ["#4B545D", "#6B747E"]
    snow:         ["#38557D", "#5B7598"]
    rain:         ["#3A4A63", "#63758C"]
    heavyRain:    ["#2E3B4F", "#546478"]
    thunderstorm: ["#2A2E41", "#515870"]
  glance:
    warning: { light: ["#F7B5B2", "#4A0A0C", "#6F2628"], dark: ["#8E1B22", "#FFFFFF", "#F7D0D0"] }
    gusts:   { light: ["#FBDF9A", "#432E00", "#674C10"], dark: ["#6B4F08", "#FFFFFF", "#F0DFB6"] }
    rain:    { light: ["#C4DEFB", "#0B2D57", "#2F527D"], dark: ["#14427A", "#FFFFFF", "#C3D9F3"] }
    heat:    { light: ["#FFC7A3", "#4F1D00", "#74391A"], dark: ["#9A3F10", "#FFFFFF", "#FAD8C4"] }
    drop:    { light: ["#DDCFFA", "#2A1458", "#503A80"], dark: ["#4A2F7A", "#FFFFFF", "#DCCDF5"] }
    calm:    { light: ["#F1F4F9", "#1B2433", "#55647A"], dark: ["#1A212C", "#FFFFFF", "#B4C2D4"] }
typography:
  fontFamily: { app: "Inter", widgets: "system" }
  ratio: "1.25 (major third) from 16 up, rounded to even sizes; 2 sp steps below 16"
  scale:
    hero:    { size: 104, lineHeight: 108, weight: 400, letterSpacing: -0.04 }
    display: { size: 44,  lineHeight: 48,  weight: 500, letterSpacing: -0.02 }
    value:   { size: 30,  lineHeight: 38,  weight: 500, letterSpacing: -0.02 }
    titleLg: { size: 24,  lineHeight: 30,  weight: 500, letterSpacing: -0.01 }
    title:   { size: 20,  lineHeight: 26,  weight: 500, letterSpacing: -0.01 }
    heading: { size: 16,  lineHeight: 22,  weight: 500, letterSpacing: 0 }
    bodyLg:  { size: 16,  lineHeight: 23,  weight: 400, letterSpacing: 0 }
    body:    { size: 14,  lineHeight: 20,  weight: 400, letterSpacing: 0 }
    label:   { size: 14,  lineHeight: 18,  weight: 500, letterSpacing: 0 }
    small:   { size: 12,  lineHeight: 16,  weight: 400, letterSpacing: 0 }
    smallStrong: { size: 12, lineHeight: 16, weight: 500, letterSpacing: 0 }
    section: { size: 11,  lineHeight: 14,  weight: 500, letterSpacing: 0.06 }
    axis:    { size: 11,  lineHeight: 14,  weight: 400, letterSpacing: 0 }
spacing: { xxs: 2, xs: 4, sm: 8, md: 12, lg: 16, xl: 20, xxl: 24, xxxl: 32 }
radius:  { sm: 8, card: 20, full: 999 }
elevation:
  flat:   "1dp border, no shadow"
  lifted: "12dp shadow, only while a row is being dragged"
size:
  hit: 48
  icon: { sm: 16, md: 20, lg: 24 }
  weatherIcon: { sm: 24, lg: 32 }
  switch: { width: 44, height: 26, knob: 20 }
  logo: { width: 46, height: 28 }
  mark: 20
motion:
  quick:  { ms: 180, easing: ease-out }
  screen: { ms: 250, easing: ease-out }
  sky:    { ms: 700, easing: ease-out }
chart:
  line: 2.5
  dot: 3.5
  dotGap: 6
  rule: 1
  dash: [3, 5]
  barMaxWidth: 22
  barRadius: 4
  barMinHeight: 2
  meter: 6
  meterMarker: 5
  meterMarkerGap: 8
  strip: 8
  stripGap: 1.5
  stripInnerRadius: 1
  stripPastOpacity: 0.35
  labelGap: 4
  lineRoom: 0.33
  rainHourMax: 8
  rainDayMax: 20
components:
  card:
    variants: [default]
    states: [default]
    tokens: { background: "{colors.surface}", border: "{colors.border}", radius: "{radius.card}", padding: "{spacing.lg}" }
  sectionLabel:
    variants: [default]
    states: [default]
    tokens: { type: "{typography.section}", text: "{colors.textSecondary}" }
  switch:
    variants: [default]
    states: [off, on, disabled]
    tokens: { trackOn: "{colors.sun}", knobOn: "{colors.onSun}", trackOff: "{colors.surfaceRaised}", knobOff: "{colors.textSecondary}", hit: "{size.hit}" }
  segmented:
    variants: [inline, full, icon]
    states: [unselected, selected]
    tokens: { track: "{colors.surfaceRaised}", selected: "{colors.segment}", text: "{colors.textSecondary}", textSelected: "{colors.textPrimary}", radius: "{radius.full}", type: "{typography.label}", hit: "{size.hit}" }
  selectRow:
    variants: [text, preview]
    states: [unselected, selected]
    tokens: { text: "{colors.textPrimary}", detail: "{colors.textSecondary}", mark: "{colors.sun}", tick: "{colors.onSun}", hit: "{size.hit}" }
  settingsRow:
    variants: [value, switch, segmented]
    states: [default, pressed]
    tokens: { type: "{typography.body}", text: "{colors.textPrimary}", value: "{colors.textSecondary}", divider: "{colors.border}", hit: "{size.hit}" }
  reorderRow:
    variants: [switch, city]
    states: [default, dragging]
    tokens: { background: "{colors.surface}", handle: "{colors.textSecondary}", dragging: "{elevation.lifted}", remove: "{colors.danger}", hit: "{size.hit}" }
  sheet:
    variants: [choice, detail]
    states: [open]
    tokens: { background: "{colors.surface}", radius: "{radius.card}", padding: "{spacing.xl}", handle: "{colors.border}" }
  button:
    variants: [primary, icon]
    states: [default, pressed, disabled]
    tokens: { background: "{colors.textPrimary}", text: "{colors.surface}", icon: "{colors.textPrimary}", radius: "{radius.full}", type: "{typography.label}", hit: "{size.hit}" }
  sign:
    variants: [warning, more, restore]
    states: [default, pressed]
    tokens: { background: "{colors.surface}", border: "{colors.border}", text: "{colors.textPrimary}", mark: "{colors.onSun}", restoreMark: "{colors.surface}", radius: "{radius.sm}", type: "{typography.label}", icon: "{size.icon.sm}", hit: "{size.hit}" }
  warningsSheet:
    variants: [default]
    states: [closed, open]
    tokens: { extends: "{components.sheet}", day: "{typography.titleLg}", date: "{typography.body}", hazard: "{typography.heading}", level: "{typography.body}", worstLevel: "{typography.label}", detail: "{typography.body}", source: "{typography.small}", divider: "{colors.border}", hit: "{size.hit}" }
  searchField:
    variants: [default]
    states: [empty, typing, searching]
    tokens: { background: "{colors.surface}", border: "{colors.border}", placeholder: "{colors.textSecondary}", radius: "{radius.card}", type: "{typography.bodyLg}", hit: "{size.hit}" }
  tile:
    variants: [default]
    states: [default, pressed]
    tokens: { extends: "{components.card}", value: "{typography.value}", note: "{typography.small}" }
  factRow:
    variants: [default]
    states: [default]
    tokens: { type: "{typography.body}", label: "{colors.textSecondary}", value: "{colors.textPrimary}", divider: "{colors.border}" }
  lineChart:
    variants: [extremes, everyPoint]
    states: [default]
    tokens: { line: "{chart.line}", dot: "{chart.dot}", rule: "{colors.border}", axis: "{typography.axis}", axisText: "{colors.textSecondary}" }
  rainBars:
    variants: [app, widget, glance]
    states: [default]
    tokens: { bar: "{data.rain}", radius: "{chart.barRadius}", scale: "{chart.rainHourMax}", rule: "{colors.border}" }
  nextHourChart:
    variants: [default]
    states: [default]
    tokens: { line: "{data.rain}", rule: "{colors.border}", axis: "{typography.axis}" }
  meter:
    variants: [levels, fill]
    states: [default]
    tokens: { height: "{chart.meter}", marker: "{colors.textPrimary}", track: "{colors.border}" }
  temperatureStrip:
    variants: [app, widget]
    states: [default]
    tokens: { height: "{chart.strip}", radius: "{chart.barRadius}", gap: "{chart.stripGap}", innerRadius: "{chart.stripInnerRadius}", rain: "{data.rain}", marker: "{colors.textPrimary}", track: "{colors.border}", past: "{chart.stripPastOpacity}", partIcon: "{size.icon.sm}", partIconColor: "{colors.textSecondary}" }
---

# Huecast Design System

## How to build with this

> Read this file before building any UI. `design_system/design.md` is the single source of truth; `design.html`
> and the token file are generated from it. Edit this file, then regenerate them, never the reverse.
> Bind every visual value to a token; never hardcode a colour, dp or sp that has a token. Use only the variants
> and states listed per component: the lists are CLOSED. If a feature needs a token, variant or component that
> isn't defined here, STOP and flag the user, then add it to this file deliberately. Do not improvise it.
> Honor the Do's and Don'ts; avoid the named clichés.

Sizes are dp, text is sp, letter spacing is em. Text always follows the phone's font size.

**This system is alive.** When two parts of the app do the same job differently:
1. Show the user both versions and recommend one.
2. Change this file.
3. Regenerate the mirrors.
4. Change the code.

**Approved homes for other colours.** Weather artwork is illustration, so it keeps its own colours in these files only: `WeatherIconPainter` (icons), `WeatherPalette.skyGradient` (the sky at the top of the app, and widget night skies) and `TempPalette` (the temperature colours chosen in settings).

## Overview

Huecast answers "what is the weather about to do?" on a phone, usually in a few seconds. The interface is quiet so the forecast is the most noticeable thing on the screen. Colour belongs to the weather: a colour in a chart, icon or warning always tells you something. Interface controls stay neutral, with one exception, the sun.

The sun colour marks what is on or selected. It is also the colour of the sun in the app, which ties the controls to the subject instead of adding a brand colour from outside it.

Huecast should never look like a settings-heavy utility, a dashboard of competing colours, or a generic dark app with a neon accent.

## Colors

**Two modes, light and dark.** Light uses warm off-white. Dark uses a blue-tinted near-black. Each is designed separately; dark is not an inversion of light. There are no other shades. The Theme setting follows the phone by default, or stays on one mode.

**Two levels of text.** `textPrimary` for what you came to read, `textSecondary` for everything supporting it. Both reach 4.5:1 on cards and raised surfaces in both modes. `textDisabled` is only for controls that can't be used, never for text someone needs to read. Low values, such as a 5% chance of rain, use `textSecondary`. Widgets on a sky are the exception; see Widgets.

**Sun.** Used only for switches that are on, selection ticks, and the sun itself. Marks on it are always `onSun`. In light mode the sun is pale against white, so the dark knob or tick carries the meaning and must never be removed. Sun is never used for text or for buttons.

**Data colours.** One per measure, the same everywhere:
- `rain`: rain amount and chance. No other measure uses it.
- `wind`: wind and gusts.
- `humidity`: humidity.
- `air`: pressure and visibility.
- Temperature: the palette the user chose.
- UV, air quality and pollen: the level they are at.

**Levels.** One scale from good to extreme for UV, air quality and pollen. UV skips `fair`, because it has five steps. Official warnings keep their public meaning: minor is `good`, moderate is `moderate`, severe is `high`, extreme is `veryHigh`, unrated is `unknown`. Levels are never used as text colour and always have a written label beside them.

**Ramps.** Rain, wind, humidity and air strength on meters, weakest to strongest. Used only for meters and the matching metric icons.

**Drawings.** Reserved for three small pictures and nothing else: `sun…` for the day strip in the sun sheet, `horizon…` for the view on the visibility tile, `moonLit` and `moonShade` for the moon. They are the same in both modes, except the moon. The moon's two sides stay at least 3:1 apart.

## Typography

Inter is the only face in the app. It is a deliberate choice to keep: its figures are clear at every size, and the app is mostly numbers. Character comes from scale, with a very large, tight temperature against small, plain text. Widgets use the phone's own font, because Android's widget toolkit can't use Inter for its text, and one widget must not mix two fonts.

- `hero`: the current temperature. It may shrink to fit.
- `display`: the main value in a detail sheet.
- `value`: the value on a tile.
- `titleLg`: temperatures in the city list and the days in the warnings sheet.
- `title`: screen titles.
- `heading`: city names, the summary sentence and hazards in the warnings sheet.
- `bodyLg`: text fields.
- `body`: rows and running text, at most 60 to 75 characters per line.
- `label`: controls, and values written on temperature charts.
- `small` and `smallStrong`: supporting text, other chart values, current hour and day names.
- `section`: section labels, in capitals.
- `axis`: chart axes and guide names.

Weights are 400 and 500 only.

## Layout

One column. The screen margin is `lg`, cards are `md` apart, and groups with a section label are `xxl` apart. Inside a card, related lines are `xs` apart and separate parts are `lg` apart, so the space between groups is always visibly larger than the space inside them.

Anything that can be tapped has a hit area of at least `size.hit`, even when it is drawn smaller.

**Settings** is one list with four groups: App, Forecast, Widgets and Help. Every row shows its current value, except the one in Help, which has none.
- On/off, or two short options: change it in the row.
- One choice from a longer list: open a `choice` sheet.
- Several things to arrange or switch: open a page. Only Home cards and Huecast Glance do this.
- Reference: Icons and colours opens a page of guide rows. It draws the app's own icons and colours, never pictures of them.
- Explanations go in the sheet or page, not in the main list.
- About is at the bottom: the logo and name, with one line of text below. Touching either opens the About sheet.

| Group | Row | Control |
|---|---|---|
| App | Theme | Sheet: System, Light, Dark |
| App | Background | Sheet: Weather, Plain |
| App | Temperature colours | Sheet with previews |
| App | Weather icons | Sheet with previews |
| App | Home cards | Page: drag to reorder, switch to show |
| Forecast | Units | Inline: Metric, Imperial |
| Forecast | Weather model | Sheet |
| Forecast | Severe weather alerts | Switch |
| Widgets | City | Sheet |
| Widgets | Background | Sheet: Weather, Plain |
| Widgets | Refresh | Sheet: 30 min, 1 hour, 2 hours |
| Widgets | Huecast Glance | Page: alerts and chart |
| Help | Icons and colours | Page: what each icon and colour means |

**Widget layout** follows the rules in `CLAUDE.md`, "Widget layout rules". This file covers how widgets look, not what they show.

## Elevation & Depth

Huecast is flat. Cards are separated from the sky or background by a 1dp border, because shadows barely show on dark surfaces. The one shadow, `lifted`, appears while a row is being dragged. Sheets sit above a dimmed screen. No glows and no blur.

## Shapes

The radius tells you what kind of thing it is. `full` means a control you can tap. `card` means a container. `sm` is for small labels inside a container. Chart bars have their own small radius, so data never looks like a button.

## Components

**Card.** The container for all content on a page. Cards are never nested. On a page the background is slightly see-through, so the sky behind it shows: 95% in dark, 90% in light, with the light border also at 90%. Sheets are solid.

**Section label.** Names a group, in capitals, above or at the top of a card.

**Switch.** For something that is on or off and takes effect at once. On is a sun track with a dark knob on the right; off is a raised track with a grey knob on the left. The whole row toggles it.

**Segmented.** For two or three short options that fit on one line. `inline` sits at the end of a settings row, `full` spans a sheet, and `icon` switches a card between two views. The selected segment is always lighter than its track. It doesn't use sun, because its position already shows the choice. In `icon`, each option has a spoken name.

**Select row.** For one choice from four or more, or for options that need an explanation or preview. The selected row has a tick inside a small sun. Other rows have no mark. Names stay in `textPrimary` whether selected or not. `preview` puts a palette bar or icons before the name.

**Settings row.** Name on the left, current value or control on the right. `value` rows end in a chevron.

**Guide row.** Explains one icon or colour on the Icons and colours page: the icon or a round swatch on the left, its name in `body`, and an optional line in `small`. It cannot be tapped. Icons that stand for two things share one row that names both.

**Reorder row.** Used for home cards (`switch`) and the city list (`city`). The drag handle is always on the left. City rows can be swiped to remove, on `danger`. Screen readers get "Move up" and "Move down" actions.

**Sheet.** Slides up over the page. `choice` has a title in `title`, select rows and optional help text, and closes once a choice is made. `detail` has a section label, one `display` value, a chart, facts, then a meter.

**Button.** `primary` is filled with the text colour; one per screen at most. `icon` has no background and always has a spoken name.

**Sign.** A card-coloured label with small coloured squares inside it that hold an icon. `warning` names a day or a range of days, then has one square for each hazard in it, in the colour of its most serious level, with the icon always dark. `more` stands for the days that are not shown, such as "+4 days", and has no square. `restore` brings back a closed card, with its square first, in `rain`.
- Signs share one row under the current conditions and start a second row only when the first is full.
- One `warning` sign per day, in date order. Consecutive days with the same hazards at the same most serious levels share one sign, such as "Thu – Fri". Three signs at most, then `more`, which counts days and not signs. `restore` is always last. Days are "Today", "Tomorrow", then the short weekday; from a week ahead, the date.
- Expired warnings and green "nothing expected" entries are not shown. The most serious hazard comes first, then the one that starts first.
- Signs show no hazard names, so every hazard has its own icon. Screen readers hear the hazards and their levels.
- Tapping a sign opens the warnings sheet at its most serious hazard.
- A sign can be tapped but uses the `sm` radius, because it looks like a sign and not a button. This is the one exception to "Shapes".

**Warnings sheet.** Titled "Warnings", with one row per hazard for all days, separated by dividers. The most serious comes first, then the one that starts first. A row has the hazard's square, its name and its worst period, such as "Severe Thu 09:00 – Fri 06:00". Tapping it opens or closes its timeline, and several can be open.
- Tapping a sign opens the sheet at that sign's most serious hazard, with its timeline open. The other rows start closed.
- Periods that are over are not shown. Where levels overlap, the most serious one is shown.
- Official text is never shortened or reworded. A step shows the description, and "Full text" opens the official name, the headline when it adds something, and the advice. Text that repeats an earlier step says "Same as Thu 03:00".

**Timeline.** What happens in one warning, from top to bottom. Each step has its time on the left, a dot, and what changes: "Moderate", "Rises to severe", "Back to moderate", "Ends".
- The dot is `md` and the line to the next step is `xs` wide, both in the level's colour. The end is an empty dot in `textSecondary`, with no line after it.
- It is never cut at midnight. Times use the weekday, or the date from a week ahead. A warning in effect starts with "Now"; one without an end finishes with "No end time given".
- Above 150% font size the time goes above its step.

**Search field.** One per screen, at the top of the city list.

**Tile.** A small card with one measure: section label, value, visual and a short note. Its height grows with the phone's font size, so the note is never cut off. Tiles sit two to a row, or one to a row above 150% font size. Tapping it opens the `detail` sheet.

**Fact row.** A label and value inside a detail sheet, separated by dividers.

### Charts

These rules apply to every chart, in the app and on widgets.

- **Lines** are `chart.line` thick and use one smooth curve that never goes past the values it joins.
- **`extremes`** puts dots and numbers on the highest and lowest points, and a dot on now. **`everyPoint`** puts a dot and a number on every point, for the hourly and daily temperature charts.
- **Room below a line.** Where the axis is not zero, as for temperature and pressure, the lowest point stays at least `chart.lineRoom` of the height from the highest point to the axis above that axis, so a low value does not look like none. Charts that start at zero keep zero on their own scale.
- **Dots** have a gap around them in the surface colour.
- **Guides** are dashed; the baseline is solid. Both use `border`. A thin solid line also separates the temperature chart from the rain below it.
- **Guide names** sit on the left, outside the scrolling area.
- **The time axis** starts at "Now" in `textPrimary`. Midnight shows the day name. Other times use `textSecondary`.
- **Numbers** never touch a line, the baseline or each other. A number is always outside its bar.

**Rain bars.** Bars use a fixed scale: `rainHourMax` mm for an hour, `rainDayMax` mm for a day. Equal heights always mean equal amounts. The amount, with its decimals, is above every wet bar.
- `app`: guide lines at Moderate and Heavy, with names.
- `widget`: no guide lines or names. On any sky the bars use the dark-mode `rain`, whatever the phone's mode; on a clear blue sky they use `rainOnSky`.
- `glance`: the next-hour chart's logarithmic scale, in the widget's own text colour, with a number on the highest bar only.

**Next-hour chart.** This chart and Huecast Glance are the approved exceptions to the fixed scale. They use one logarithmic scale, because they answer "when does it start?" and light rain has to be visible. The next-hour chart has guides at Light, Moderate and Heavy.

**Meter.** `levels` is a row of coloured bands with a marker and a label for each band; the current label is in `textPrimary`. When the labels do not all fit complete, only the current one is shown. `fill` is a single value filling a track.

**Temperature strip.** One day in the app's daily list or in a widget's day rows, midnight to midnight, in four blocks of six hours: night, morning, afternoon and evening.
- The four blocks read as one strip: only its two ends are round, and the gaps are thin.
- Hours take the chosen temperature colours, each blended with the two hours on either side. Hours without a forecast show the track.
- A line in `rain` below the strip covers the hours with at least 0.1 mm.
- Today has the meter's marker at the current time, and the hours before it are dimmed, fading in over the last three hours.
- The blocks are named once, above the first day, by small outline icons centred on them: moon, sunrise, sun and sunset. They are always `textSecondary`, so they do not look like the coloured weather icons, and each has a spoken name. They leave when there are no strips or the four do not fit side by side.
- The low is on the left of the strip in `textSecondary`, the high on the right in `textPrimary`. The rain chance sits under the weather icon.
- `app`: the strip leaves when less than 32 dp is free.
- `widget`: `chart.meter` high, without the marker or dimmed hours. The rain line follows the rain bars' colours on a sky. The icons above it are 12 dp, midway between the line above and the first strip, and show from 48 dp of strip; choosing how many days fit always counts their row, so widening a widget never removes a day. Above 130% font size they leave, to keep the day rows. The rain chance stays beside the weather icon.

### Widgets

**Touch.** A touch on a widget opens the app. On Huecast Hourly and Daily, where a chart stands beside the current conditions with no day rows or three-column block, a touch on the chart swaps hours and days instead. Only the chart changes; the metrics on the left stay as they are. Both charts have the same left edge and width, and as many days as hours, but never fewer than four days where they fit. Each widget remembers its chart and returns to its own at other sizes. Nothing on the widget marks this, so a setup screen explains it, and resizing, when the widget is added.

**Resizing.** A widget is the same widget at every size. Making it larger only adds; making it smaller only takes away.
- **Always there:** Huecast Hourly and Daily show the place and current temperature at every size. Huecast Glance shows the temperature and headline at every size, and the place from the first size with room for it.
- **Nothing disappears when a widget grows.** Every metric, hour and day shown at one size is also shown at any size at least as wide and as tall.
- **Nothing moves around.** The temperature comes first and its weather icon sits directly to its right, at every size. Metrics keep their order.
- **Leave order.** Today's metrics leave in this order: sunrise and sunset, air quality, humidity, wind, feels like, rain, high and low. Day rows show the day, its icon, the rain chance, wind, humidity, the low, the temperature strip and the high, in fixed columns. The strip fills the width that is left, with no gap beside it, and is never narrower than 72 dp while wind or humidity is shown. Rain amount is not shown in day rows. If width runs out, humidity leaves first, then wind, then the rain chance. Humidity is the day's mean. When space runs out, the date leaves after humidity and before wind. Huecast Daily's rows show only the rain chance, because the chart that replaces them on wider sizes has no wind.
- **Items keep their form.** A metric has the same icon, text size and unit at every size. If it does not fit complete, it leaves.
- **Sizes come in steps.** Temperature, headline and weather icons use the steps in `widget.type` and `widget.weatherIcon`, never a size in between. Other text has one size. Padding never changes, except that Huecast Glance uses 8 dp above and below when it is less than 72 dp high, and less where the temperature and headline need it at large font sizes. Its smallest height is 60 dp.
- **Even spacing.** Rows of metrics are at most 30 dp apart, times the font size. Huecast Daily moves to its three-column layout as soon as it fits and the rows beside the chart would be further apart than that. Until it fits, spare height collects below the temperature.
- **Short headlines.** Where a headline does not fit complete, Huecast Glance shows its one-word form, such as "Warning" or "Gusts". Where "Warning" does not fit either, it shows "Alert".
- **No leftovers.** A day list has at least two days, each with its icon, low and high, or it is not shown.
- The phone's font size counts as a smaller widget: the same rules decide what leaves. No text is cut off, except a long place name, which ends in "…".
- **Large fonts.** Huecast Hourly shows at least two hours from 330 dp wide at every font size. Above 130%, where "11:00" does not fit twice, the hours are short ("11"). If they still do not fit, the rain amount leaves today's metrics, and narrower widgets leave it out too. The first two day rows come before today's wind.
- **Tight text.** Where the temperature and headline of Huecast Glance do not fit above each other, both are drawn without Android's extra space above and below text.
- **Chart icons.** Where the numbers of the hourly chart would touch its weather icons, or the line would be squeezed, the icons use the smallest step. The number above the highest point is always clear of the icons. The weather icon beside the temperature leaves only where the temperature fills the width.

**On a weather background**, the gradient runs from the top left to the bottom right.
- Daytime uses `widget.daySky`, which is deeper than the sky at the top of the app because small text sits directly on it. Drizzle, sleet and freezing rain use `rain`; mostly clear uses `clear`; heavy snow uses `snow`. Night uses the app's night skies.
- All text is `ink.sky`, white, including hours, low values and rain numbers. It reaches 4.5:1 everywhere on every sky.
- Colour is only in icons, bars and temperature lines. Rain icons use `rainOnSky`.

**On a plain background**, widgets use `widget.background` with the light or dark inks, following the phone's mode. Rain uses the app's `rain`.

 Huecast Glance takes one background and two text colours from its current signal, listed as background, text, supporting text.

## Logo

The Huecast logo is a temperature line with the sun at its peak: a day that warms up and cools down.

- **Line:** one smooth curve, from 5° at the left to 33° at the peak and milder again at the right. Its colours are those temperatures on the default palette. They do not change with the palette the user chose. The left end is always lower than the right, so the shape is not symmetrical.
- **Sun:** `sun`, in its light or dark value. It is the only other thing in the logo.
- **Gap:** the background shows between the sun and the line, as it does around chart dots.
- **Thickness:** much thicker than `chart.line`, so it holds up as a small icon.
- **App icon:** on dark `surface`. Use light `surface` only where the logo sits on a light page.
- **One colour:** line and sun in a single colour, with the gap kept, for Android themed icons.
- **Name:** "Huecast" in `textPrimary`, to the right of the logo. It uses `display`, or `titleLg` with the logo at `size.logo` in Settings.
- **In the app:** drawn straight on the background, without the icon's square. The sun follows the app's light or dark theme.
- Never add a baseline, a shadow, a glow, an outline or other colours.

The files are `docs/logo/huecast.svg` and `huecast-light.svg`, the launcher icon in `res/drawable/ic_launcher_*.xml`, and the line for the app in `res/drawable/logo_line.xml`. They hold the colours as plain values, so update them if the default palette, `sun` or `surface` changes.

## Do's and Don'ts

**Do**
- Use blue for rain and nothing else.
- Show the current value on every settings row.
- Pair every level colour with a word.
- Keep all text on a widget sky white.
- Check a changed widget with the size sweep test, not only at its default size.
- Keep supporting text readable; use `textSecondary`, not something fainter.
- Check light and dark, plus the largest font size, before calling a screen finished.
- Reuse the shared chart code for any new chart.

**Don't**
- Use sun for text, buttons, warnings or decoration.
- Add a second way to show that something is selected.
- Use a light sky behind widget text; a new sky must keep white at 4.5:1 or better.
- Stretch a rain chart to fit its highest bar.
- Put a card inside a card, or add a shadow to one.
- Use emoji as icons, except country flags in city search, where they tell apart cities with the same name.
- Use coloured side bars on cards, blur, glows or bouncing motion.
- Add a colour, size or component without adding it here first.
