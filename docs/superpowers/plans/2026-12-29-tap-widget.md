# Tap to switch the widget chart: implementation plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** touching the chart of a medium Nimbus Hourly or Daily swaps hours and days in place.

**Architecture:** each content function keeps its layout and only picks which chart goes in the space on the right. A per-widget preference holds the choice; an `ActionCallback` flips it. One setup activity serves both widgets.

**Tech stack:** Kotlin, Glance, Compose, Robolectric, Roborazzi.

**Spec:** `docs/superpowers/specs/2026-12-29-tap-widget-design.md`

## Global constraints
- `design_system/design.md` changes first, then `gen.py`. No raw colours or sizes.
- No commits without the user's approval.

## Review focus
- Tap at the largest font: the other chart must fit complete, or there is no switch.
- Swapped, then resized to large: the normal layout returns.
- The left column does not move on a tap.
- An empty or short forecast: the area stays tappable, so the user can switch back.
- Setup screen left without the button: the widget is not added.

## Task 1: Switch
Files: `widget/WeatherWidgets.kt`, `WidgetScreenshotTest.kt`, `WidgetResizeTest.kt`, new `WidgetTapTest.kt`.
- [ ] Test: for both widgets over many sizes and fonts, metrics and their positions are equal with `swapped` true and false; at 360x170 hours become days and the reverse; at 360x380 and 110x110 nothing changes; the action flips the stored value.
- [ ] Sweep the swapped widgets through the resize checks, except "growing never removes".
- [ ] Implement `Frame(model, swapped: Boolean = false)`, `SWAPPED_KEY`, `SwapChartAction`, `HoursBeside`, `DaysBeside`.

## Task 2: Time-of-day icons
Files: `widget/WeatherWidgets.kt`.
- [ ] Test: at 360x380 the icons are as far from the line above as from the first strip, within 1 dp.
- [ ] Draw the icons 4 dp lower over the first row's empty top. No height changes.

## Task 3: Setup screen and texts
Files: new `widget/ForecastConfigActivity.kt`, manifest, `widget.xml`, `widget_daily.xml`, `strings.xml`, `README.md`, `CLAUDE.md`.
- [ ] Test: the screen shows both explanations, and "Add widget" calls back once.
- [ ] Implement `ForecastConfig(name: String, onDone: () -> Unit)`; the activity follows `OutlookConfigActivity`.

## Task 4: Verify
- [ ] Unit tests, lint, release build; review screenshots of both swapped widgets, the large widget and the setup screen.
