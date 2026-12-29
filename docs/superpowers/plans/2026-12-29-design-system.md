# Design System Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make the app and widgets draw every colour, size, control and chart from one design system, with a leaner settings screen.

**Architecture:** `design_system/design.md` generates both the style guide and `Tokens.kt`. Shared Compose controls and shared chart geometry sit on those tokens, and the screens and widgets move onto them. A unit test blocks raw values outside approved files.

**Tech Stack:** Kotlin, Jetpack Compose, Glance, Robolectric, Roborazzi, Python 3 with PyYAML (generator only).

**Spec:** `design_system/design.md`. Visual reference: `design_system/design.html`.

## Global Constraints

- `design.md` changes first, then `python3 design_system/generator/gen.py`, then code. Never edit `design.html` or `Tokens.kt` by hand.
- No new Gradle dependencies. Min SDK 26, target 35.
- Only the variants and states listed in `design.md` exist. Anything missing: stop and ask the user.
- Widget layout follows "Widget layout rules" in `CLAUDE.md`, except as amended in Task 11.
- Sample data and examples always show Porto.
- Comments only where the reason is not obvious.
- Run only the named tests inside a task; the full suite runs in Task 12. View at most 3 screenshots per iteration.
- Widgets follow "Resizing" in `design.md` at every size.
- Widget screenshots are in `WidgetScreenshotTest.kt`, app screenshots in `ScreenshotTest.kt`.
- Work on branch `design-system`, never `main`. Do not push.

## Review Focus

1. **Largest font size (2.0) in settings:** a long value ends in "…" and never covers the row's name or chevron. Test in Task 5.
2. **Many saved cities in the widget City sheet:** the sheet scrolls and the last city can be chosen. Test in Task 5.
3. **Upgrading with Grey selected:** the app opens in the normal dark mode, with all other settings kept. Test in Task 2.
4. **Rain above 8 mm in an hour:** the bar stops at full height and its number is still fully visible. Test in Task 4.
5. **Reordering home cards with TalkBack:** "Move up" and "Move down" work without dragging. Test in Task 5.

## Who does what

| Phase | Tasks | Agents | Why |
|---|---|---|---|
| Foundation | 1 to 4 | One, in order | Everything else depends on these names |
| Screens | A: 5, 6. B: 7, 8. C: 9, 10, 10b | Three in parallel, each in its own git worktree | They own different files |
| Finish | 11, 12 | One | Needs the merged result |

A and B can run on a mid-tier model. C needs a strong one, because of the widget layout rules. Each agent removes only its own files from the guard's list.

## File Structure

| File | Responsibility |
|---|---|
| `design_system/generator/gen.py` | Reads `design.md`; writes `design.html` and `Tokens.kt` |
| `ui/theme/Tokens.kt` (new, generated) | All values |
| `ui/theme/Theme.kt`, `Type.kt` | Expose tokens to Compose |
| `ui/components/Controls.kt` (new) | Switch, segmented, tick, select row, settings row, button |
| `ui/components/Sheets.kt` (new) | Choice and detail sheet frames |
| `ui/components/ReorderList.kt` (new) | Drag to reorder, used by home cards and cities |
| `ui/components/Charts.kt` (new) | Line chart, rain bars, meters |
| `domain/ChartScale.kt` | Geometry shared by app and widgets |
| `ui/settings/SettingsScreen.kt` | The settings list |
| `ui/settings/SettingsPages.kt` (new) | Home cards page, Glance page, About |
| `test/.../TokensGuardTest.kt` (new) | Blocks raw values |

Paths below are relative to `app/src/main/java/app/nimbus/` and `app/src/test/java/app/nimbus/`.

---

### Task 1: Generated tokens and theme

**Files:** Modify `design_system/generator/gen.py`, `ui/theme/Theme.kt`, `ui/theme/Type.kt`, `ui/theme/WeatherPalette.kt`. Create `ui/theme/Tokens.kt`. Test: `TokensTest.kt`.

**Interfaces, produces:**
- `object Tokens` with nested objects `Light`, `Dark` (every `colors` and `data` role as `Color`), `Level`, `Ramp` (`List<Color>` each), `Widget` (`Int` ARGB values; `daySky: Map<String, Pair<Int, Int>>`; `glance: Map<String, Pair<GlanceTone, GlanceTone>>`, light then dark), `Space`, `Radius`, `Size` (`Dp`), `Motion` (`Int` ms), `Chart` (`Float`, in dp).
- `class GlanceTone(val back: Int, val text: Int, val soft: Int)`
- `NimbusColors` fields: `background, surface, surfaceRaised, segment, border, text, textSecondary, textDisabled, focusRing, sun, onSun, danger, onDanger, rain, wind, humidity, air, isDark`.
- `object NimbusType` with a `TextStyle` per name in the `design.md` scale.
- `WeatherPalette.severity`, `uv` and `aqi` keep their signatures and return `Tokens.Level` colours.

- [ ] **Step 1: Write the failing test**

```kotlin
class TokensTest {
    @Test fun valuesComeFromTheSpec() {
        assertEquals(Color(0xFFFFB84D), DarkNimbus.sun)
        assertEquals(Color(0xFF2B6FBF), LightNimbus.rain)
        assertEquals(20.dp, Tokens.Radius.card)
        assertEquals(0xFF205196.toInt() to 0xFF4477AB.toInt(), Tokens.Widget.daySky["clear"])
        assertEquals(13, Tokens.typeCount)
    }
    @Test fun uvAndAirQualityShareOneScale() {
        assertEquals(WeatherPalette.uv(1.0), WeatherPalette.aqi(10))
        assertEquals(WeatherPalette.uv(12.0), WeatherPalette.aqi(120))
    }
}
```

- [ ] **Step 2: Run it.** `./gradlew testDebugUnitTest --offline --tests '*TokensTest'`. Expected: does not compile.
- [ ] **Step 3: Make `gen.py` write `Tokens.kt`**, with a first line saying it is generated, and `const val typeCount`. Keep its contrast and reference checks, and its non-zero exit when one fails.
- [ ] **Step 4: Rebuild `Theme.kt` and `Type.kt` on the tokens.** Rename call sites: `precip` to `rain`, `divider` to `border`, `accent` and `control` to `sun`, `textTertiary` to `textSecondary` (or `textDisabled` on disabled controls only). Replace `precipSoft` with `rain` at 25% opacity. Point `NimbusTypography`'s Material roles at `NimbusType`.
- [ ] **Step 5: Run it again.** Expected: PASS. Then `./gradlew compileDebugKotlin --offline`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `Design system: generated tokens`.

### Task 2: Remove Grey

**Files:** Modify `data/SettingsStore.kt`, `MainActivity.kt`, `ui/theme/Theme.kt`, `ui/settings/SettingsScreen.kt`, `widget/OutlookConfigActivity.kt`, `widget/SkyBackground.kt`, `widget/WeatherWidgets.kt`. Test: `HideAndSettingsTest.kt`, `ScreenshotTest.kt`.

**Interfaces, produces:** `NimbusTheme(dark: Boolean, content)`. `SkyBackground.plain(w, h, corner, light)`. `DarkStyle`, `GreyNimbus`, `setDarkStyle` and `onDarkStyle` no longer exist.

- [ ] **Step 1: Write the failing test** `oldGreyChoiceIsIgnored`: write `"Grey"` to the `dark_style` preference and `Imperial` as the units, then assert `current()` returns `UnitSystem.Imperial` and `Settings::class.java.declaredFields.none { it.name == "darkStyle" }`. Make the DataStore `internal` if the test needs it.
- [ ] **Step 2: Run it.** `--tests '*HideAndSettingsTest'`. Expected: FAIL on `darkStyle`.
- [ ] **Step 3: Delete Grey** from the files above and delete the `settingsAppearancePlainGrey` screenshot test.
- [ ] **Step 4: Run it again.** Expected: PASS. `grep -rnE 'DarkStyle|GreyNimbus' app/src` prints nothing.
- [ ] **Step 5: Commit** `Only light and dark`.

### Task 3: Shared controls and the guard

**Files:** Create `ui/components/Controls.kt`, `ui/components/Sheets.kt`, `ui/components/ReorderList.kt`. Test: `ControlsTest.kt`, `TokensGuardTest.kt`, and one `controls_dark` / `controls_light` screenshot in `ScreenshotTest.kt`.

**Interfaces, produces:**

```kotlin
@Composable fun NimbusSwitch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) // drawing only
@Composable fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, detail: String? = null, enabled: Boolean = true)
@Composable fun <T> Segmented(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, full: Boolean = false)
@Composable fun IconSegmented(icons: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) // drawable, spoken name
@Composable fun SelectRow(title: String, selected: Boolean, onClick: () -> Unit, detail: String? = null, preview: (@Composable () -> Unit)? = null)
@Composable fun SettingsRow(title: String, value: String, onClick: () -> Unit, preview: (@Composable () -> Unit)? = null)
@Composable fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true)
@Composable fun ChoiceSheet(title: String, onDismiss: () -> Unit, help: String? = null, content: @Composable ColumnScope.() -> Unit)
@Composable fun DetailSheetFrame(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit)
@Composable fun <T> ReorderList(items: List<T>, key: (T) -> String, name: (T) -> String, onReorder: (List<T>) -> Unit, row: @Composable (item: T, handle: Modifier) -> Unit)
```

- [ ] **Step 1: Write the failing control tests:** tapping a `SwitchRow`'s title toggles it; a disabled one does nothing; the selected `SelectRow` has `Selected = true` semantics and the others `false`; `IconSegmented` nodes are found by spoken name; every control is at least 48 dp high (`assertHeightIsAtLeast(48.dp)`); the "Move down" custom action on the first of three `ReorderList` items gives the order 2, 1, 3, and the first item has no "Move up".
- [ ] **Step 2: Write the guard test.** It scans `src/main/java` for the patterns below and fails, listing file and line, for any file outside `APPROVED` and `PENDING`. A second test fails if a `PENDING` file has no match, so the list can only shrink.

```kotlin
private val RAW = Regex("""0x[0-9A-Fa-f]{8}\b|\b\d+(\.\d+)?\.sp\b|RoundedCornerShape\(\d|\bColor\.(White|Black)\b""")
private val APPROVED = setOf("Tokens.kt", "WeatherIconPainter.kt", "WeatherPalette.kt", "TempPalette.kt")
```

`PENDING` starts as every other file that matches today. dp values inside layouts are reviewed by eye, not by this test, because widget layout maths needs plain numbers.

- [ ] **Step 3: Run both.** `--tests '*ControlsTest' --tests '*TokensGuardTest'`. Expected: does not compile.
- [ ] **Step 4: Implement.** Move the drag logic from `LocationsScreen.ReorderableSaved` into `ReorderList`, measuring row height instead of using `ROW_HEIGHT`.
- [ ] **Step 5: Run again.** Expected: PASS. Record the two `controls_*` screenshots with `./gradlew recordRoborazziDebug --offline --tests '*ScreenshotTest.controls*'` and compare them with the Components section of `design.html`.
- [ ] **Step 6: Commit** `Shared controls and the token guard`.

### Task 4: Shared charts

**Files:** Modify `domain/ChartScale.kt`. Create `ui/components/Charts.kt`. Test: `ChartScaleTest.kt`.

**Interfaces, produces:**

```kotlin
/** Control points for a curve that never passes the values it joins. One entry per segment. */
class Segment(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val x: Float, val y: Float)
fun smoothSegments(xs: List<Float>, ys: List<Float>): List<Segment>
/** Bar height that leaves [label] free above a full bar. */
fun RainScale.barHeight(mm: Double, max: Double, area: Float, unit: Float, label: Float): Float

fun DrawScope.smoothLine(points: List<Offset>, brush: Brush)
fun DrawScope.chartDot(center: Offset, color: Color, surface: Color)
fun DrawScope.guide(y: Float, color: Color, endX: Float = size.width)
fun DrawScope.baseline(y: Float, color: Color, endX: Float = size.width)
fun DrawScope.rainBar(centerX: Float, baseline: Float, height: Float, width: Float, color: Color)
class Band(val label: String, val from: Double, val color: Color)
@Composable fun LevelMeter(bands: List<Band>, value: Double, edges: Boolean = false)
@Composable fun RangeMeter(min: Double, max: Double, lo: Double, hi: Double, current: Double?, modifier: Modifier = Modifier)
@Composable fun FillMeter(fraction: Float, color: Color, mark: Float? = null)
```

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun curveNeverPassesItsValues() {
    val ys = listOf(18f, 22f, 18f, 18f, 30f)
    smoothSegments(listOf(0f, 1f, 2f, 3f, 4f), ys).forEachIndexed { i, s ->
        val range = minOf(ys[i], ys[i + 1])..maxOf(ys[i], ys[i + 1])
        assertTrue(s.y1 in range && s.y2 in range)
    }
}
@Test fun onePointHasNoCurve() = assertEquals(0, smoothSegments(listOf(0f), listOf(5f)).size)
@Test fun heavyRainLeavesRoomForItsNumber() =
    assertEquals(60f, RainScale.barHeight(40.0, RainScale.HOUR_MAX, 76f, 1f, 16f), 0.01f)
```

- [ ] **Step 2: Run them.** `--tests '*ChartScaleTest'`. Expected: does not compile.
- [ ] **Step 3: Implement.** `smoothSegments` uses the slope rule already in `OutlookWidget.ChartPainter.line`: zero at every peak and dip, otherwise the harmonic mean of the two neighbouring slopes. Everything drawn uses `Tokens.Chart`. `HOUR_MAX` and `DAY_MAX` take their values from the tokens.
- [ ] **Step 4: Run again.** Expected: PASS.
- [ ] **Step 5: Commit** `Shared chart drawing`.

### Task 5 (agent A): Settings

**Files:** Rewrite `ui/settings/SettingsScreen.kt`. Create `ui/settings/SettingsPages.kt`. Modify `MainActivity.kt`, `widget/OutlookConfigActivity.kt`. Test: `HideAndSettingsTest.kt`, `ScreenshotTest.kt`.

**Interfaces:** `SettingsScreen` keeps its remaining callbacks. `GlanceOptions` keeps its signature and moves to `SettingsPages.kt`.

Rows, groups, order and controls follow the table in `design.md`, "Layout". Exact copy for help text:
- App background: "Weather matches the sky. Plain follows the theme."
- Widget background: "Weather matches the sky. Plain follows your phone's dark mode."
- Weather model: keep today's paragraph. City: "Applies to all Nimbus widgets. Add cities in the app's city list."
- Glance value: "5 alerts, auto chart", with "No alerts", "1 alert", "rain chart" and "temperature chart" as the other forms.
- Footer: "Nimbus 1.0 · About and data sources", opening a sheet with today's About text.

- [ ] **Step 1: Replace the old page tests with failing ones:** `mainListShowsCurrentValues` (Porto, 30 min, Best match and "14 of 14" are visible without tapping); `unitsChangeInTheRow`; `choosingAModelClosesTheSheet`; `widgetCityCanBeChosen` through the City sheet; `lastOfThirtyCitiesCanBeChosen` using `performScrollTo`; `homeCardMovesDownWithoutDragging` through the custom action; `longValueStaysClearOfTheName` at font scale 2.0 with the city "Vila Nova de Famalicão", asserting the value's left bound is at or after the name's right bound; `backFromAPageReturnsToTheList`.
- [ ] **Step 2: Run.** `--tests '*HideAndSettingsTest'`. Expected: FAIL.
- [ ] **Step 3: Implement** with the Task 3 controls. The Glance setup screen uses `PrimaryButton("Done")`. Remove `SettingsScreen.kt` and `OutlookConfigActivity.kt` from `PENDING`.
- [ ] **Step 4: Run again, plus `*TokensGuardTest`.** Expected: PASS. Replace the old settings screenshots with `settings_{dark,light}`, `settings_theme_sheet_dark`, `settings_home_cards_dark` and `settings_glance_dark`, and compare them with the Settings section of `design.html`.
- [ ] **Step 5: Commit** `Settings: one list with every current value`.

### Task 6 (agent A): City list, warnings and sheets

**Files:** Modify `ui/locations/LocationsScreen.kt`, `ui/components/Alerts.kt`, `ui/components/Common.kt`. Test: `CitiesTest.kt`, `ScreenshotTest.kt`.

- [ ] **Step 1: Write failing tests:** the "Move down" action on the first saved city calls `onReorder` with the new order; in `AlertsSheet`, the text "MODERATE" is drawn in the text colour. Make `ReorderableSaved` `internal` for the test.
- [ ] **Step 2: Run.** `--tests '*CitiesTest'`. Expected: FAIL.
- [ ] **Step 3: Implement.** Use `ReorderList` with the handle on the left, `danger` behind a swiped row, `radius.card` on the search field, `DetailSheetFrame` for warnings, and `radius.full` on pills. `CardShape` and `NimbusCard` padding come from tokens. The hint reads "Drag to reorder · swipe to remove".
- [ ] **Step 4: Run again, plus `*TokensGuardTest`** with these files removed from `PENDING`. Expected: PASS. Add and view a `cities_dark` screenshot.
- [ ] **Step 5: Commit** `City list and warnings on the design system`.

### Task 7 (agent B): App charts

**Files:** Modify `ui/components/HourlyTimeline.kt`, `DailyForecast.kt`, `PrecipGraph.kt`, `DetailSheet.kt`; delete `ViewPill.kt`. Test: `ReorderTest.kt`, `ScreenshotTest.kt`.

- [ ] **Step 1: Write a failing test** in `ReorderTest.kt`: `dailyViewIsNamed`, which finds "Show as lines" by content description, taps it, and asserts it is selected.
- [ ] **Step 2: Run.** `--tests '*ReorderTest'`. Expected: FAIL.
- [ ] **Step 3: Move all four charts to `Charts.kt`.** Hourly and daily use the `everyPoint` rules; the detail sheets use `extremes`, with "Now" as the first label. Rain bars in the sheet carry an amount above every wet hour. The next-hour chart keeps its log scale and moves its guide names to the left. Replace `ViewPill` with `IconSegmented` ("Show as list", "Show as lines"). Delete `RangeBar`, `ScaleBar` and the private `Band` in favour of the shared ones. Band colours come from `Tokens.Ramp` and `Tokens.Level`; humidity's line uses `humidity`, pressure's and visibility's use `air`.
- [ ] **Step 4: Run again, plus `*TokensGuardTest` and `*DeadEndTest`**, with these files removed from `PENDING`. Expected: PASS. View `home_rainy_dark`, `sheet_precipitation_heavy_dark` and `sheet_wind_dark`.
- [ ] **Step 5: Commit** `App charts share one standard`.

### Task 8 (agent B): Tiles, sun and moon, home page

**Files:** Modify `ui/components/DetailTiles.kt`, `AstroSheets.kt`, `ui/home/WeatherPage.kt`. Test: `ScreenshotTest.kt`, `TokensGuardTest.kt`.

- [ ] **Step 1: Remove the three files from `PENDING` and run `*TokensGuardTest`.** Expected: FAIL, listing their raw values. This is the failing test for this task.
- [ ] **Step 2: Implement.** `LinearMeter` and `WindBar` become `LevelMeter` or `FillMeter`. Tile padding is `space.lg`. Sheet values use `NimbusType.display`, including the moon phase name, which may shrink to fit. If the moon or twilight drawing needs a colour the system lacks, stop and ask the user to approve it in `design.md`.
- [ ] **Step 3: Run `*TokensGuardTest` and `*ReorderTest`.** Expected: PASS. View `full_page_light`, `full_page_dark` and `sheet_sun_dark`.
- [ ] **Step 4: Commit** `Tiles and sheets on the design system`.

### Task 9 (agent C): Nimbus Hourly and Daily

**Files:** Modify `ui/theme/WeatherPalette.kt`, `widget/SkyBackground.kt`, `widget/WeatherWidgets.kt`. Test: `WidgetSkyTest.kt`, `WidgetScreenshotTest.kt`.

**Interfaces, produces:** `WeatherPalette.widgetSky(c: Condition, day: Boolean): Pair<Color, Color>`. `skyGradient` stays as it is for the app and for widget nights.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun whiteTextIsReadableOnEverySky() {
    for (c in Condition.entries) for (day in listOf(true, false)) {
        val (from, to) = WeatherPalette.widgetSky(c, day)
        listOf(from, to).forEach { assertTrue("$c day=$day", contrast(Color.White, it) >= 4.5) }
    }
}
@Test fun appSkyIsUnchanged() =
    assertEquals(Color(0xFF2A6CC8) to Color(0xFF5B9FE4), WeatherPalette.skyGradient(Condition.Clear, true))
```

`contrast` is a private helper in the test using `Color.luminance()`.

- [ ] **Step 2: Run.** `--tests '*WidgetSkyTest'`. Expected: does not compile.
- [ ] **Step 3: Implement.** Map conditions as `design.md` says under "Widgets". `Ink` reads `Tokens.Widget`; on a sky every text is white and `Ink.tertiary` goes away; on a plain background low values use `inkSecondary`. Rain icons on a sky use `rainOnSky`; bars use the dark-mode `rain`, or `rainOnSky` on a clear day. Lines use `smoothSegments`. Layout sizes do not change.
- [ ] **Step 4: Run again, plus `*TokensGuardTest`** with these files removed from `PENDING`. Expected: PASS. View `widget_medium_dark`, `widget_large_dark` and `widget_daily_290_clear_wet_dark` against the Widgets section of `design.html`.
- [ ] **Step 5: Commit** `Widgets: deeper skies and white text`.

### Task 10 (agent C): Nimbus Glance

**Files:** Modify `widget/OutlookWidget.kt`. Test: `OutlookTest.kt`, `WidgetScreenshotTest.kt`.

**Interfaces, produces:** `internal fun glanceBarHeight(mm: Double, area: Float): Float`.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun moderateRainDoesNotFillTheGlanceChart() {
    assertEquals(25f, glanceBarHeight(2.0, 100f), 0.01f)
    assertEquals(100f, glanceBarHeight(8.0, 100f), 0.01f)
}
```

- [ ] **Step 2: Run.** `--tests '*OutlookTest'`. Expected: does not compile.
- [ ] **Step 3: Implement** on `RainScale`, where `area` already excludes the label. Tones come from `Tokens.Widget.glance`. The line uses `smoothSegments` and keeps its thicker strong-gust stretches.
- [ ] **Step 4: Run again, plus `*TokensGuardTest`** with this file removed from `PENDING`. Expected: PASS. View `outlook_large_rain_dark` and `outlook_large_rain_light`.
- [ ] **Step 5: Commit** `Nimbus Glance: same rain scale as everywhere`.

### Task 10b (agent C): The same widget at every size

**Files:** Modify `widget/WeatherWidgets.kt`, `widget/OutlookWidget.kt`. Test: `WidgetResizeTest.kt`, `WidgetScreenshotTest.kt`.

**Interfaces, produces (test only):** `fun widgetViews(widget: GlanceAppWidget, w: Int, h: Int, fontScale: Float = 1f, daily: Boolean = false): Shown`, sharing the rendering code in `WidgetScreenshotTest.widget`. `class Shown(val texts: List<TextView>, val icons: List<String>)`, with positions relative to the widget.

The sweep covers widths 110, 140, 170, 210, 250, 290, 330, 360, 400, 450 and heights 64, 80, 110, 140, 170, 220, 270, 310, 360, 420, 480, for all three widgets, at font scales 1.0 and 1.3. Give the metric icons a spoken name each, so the test can identify them. Nimbus Hourly and Daily start at height 110.

- [ ] **Step 1: Write the failing tests**, each reporting widget, size and what broke: `placeAndTemperatureAreAlwaysShown`; `growingNeverRemovesAnything` (compare each size with the next width and with the next height: metrics, hour columns, day rows); `iconIsRightOfTheTemperature`; `metricsKeepTheirOrderAndUnit`; `textSizesAreTokenSteps`; `noTextIsCutOff` (no ellipsis except the place name, and every view inside the widget's bounds); `dayListsHaveTwoCompleteRows`.
- [ ] **Step 2: Run.** `--tests '*WidgetResizeTest'`. Expected: FAIL. Known today: Daily at 170x170 has no temperature; Hourly at 120x250 has one incomplete day; Glance puts the icon left of the temperature when wide and at the far edge when small, drops the "km/h", and uses text sizes between 11 and 24.
- [ ] **Step 3: Fix each cause.** Small Daily gets a header line (place, temperature, icon) above its days. Glance uses one order, temperature then icon, and `headline` steps. Do not loosen a test to pass; if two rules conflict at a size, stop and report both options with pictures.
- [ ] **Step 4: Run again, plus `*WidgetSkyTest` and `*OutlookTest`.** Expected: PASS. If the sweep takes over a minute, split it into one test class per widget.
- [ ] **Step 5: Make one contact sheet per widget**, smallest to largest, for the user.
- [ ] **Step 6: Commit** `Widgets: consistent at every size`.

### Task 11: Merge and documentation

**Files:** Modify `CLAUDE.md`, `README.md` (only where it describes settings or Grey). The gallery is Task 12, Step 4.

- [ ] **Step 1: Merge the three worktree branches** into `design-system`. The only expected conflict is `PENDING`; keep every removal.
- [ ] **Step 2: Assert the list is finished.** Delete `PENDING` and its second test. Run `*TokensGuardTest`. Expected: PASS.
- [ ] **Step 3: Update `CLAUDE.md`:** add a "Design system" section pointing to `design.md`, the generator command and the guard. In the widget rules, limit "low values are greyed" to plain backgrounds, replace the rain tint rule with the one in `design.md`, and change the day row rules to those in `design.md`: rain chance, wind, and humidity only where it fits (user, 2026-12-29).
- [ ] **Step 4: Commit** `Document the design system`.

### Task 12: Final check

- [ ] **Step 1: Run, one after the other because they share the build folder:** `./gradlew testDebugUnitTest --offline`, `./gradlew lintDebug --offline`, `./gradlew assembleRelease --offline`. Expected: all succeed, with no lint errors.
- [ ] **Step 2: Run `python3 design_system/generator/gen.py && git diff --exit-code design_system app/src/main/java/app/nimbus/ui/theme/Tokens.kt`.** Expected: no differences.
- [ ] **Step 3: Record all screenshots** and review them as contact sheets against `design.html`: light, dark and large font. List every difference for the user, fixed or not.
- [ ] **Step 4: Refresh the README gallery** (`docs/screenshots/`, approved by the user on 2026-12-29). It is what visitors to the repository see first, so every picture is a new render from the merged branch.
  - Re-render every picture the README uses. Replace the three old settings pictures with the new list, a choice sheet and the Home cards page.
  - Add one resizing picture per widget: the same widget from small to large, lined up on one wallpaper.
  - Pair light and dark for the home screen and for the main widget sizes.
  - Export at least twice the displayed width. Use the same width, corner radius and margins within a row. Nothing is cut off mid-row, and the city is always Porto.
  - Update alt texts and the README's settings wording. Remove pictures nothing links to, after checking they are generated ones.
  - Check that every link in the README resolves, then view the rendered README in light and dark.
- [ ] **Step 5: Ask the user** before updating `Nimbus.apk`, merging to `main` or pushing. On-device checks remain theirs: drag to reorder, sheets, widget refresh.
