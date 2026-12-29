# Warnings by Day Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Show warnings by day on the home screen, in the sheet and with clear times in notifications.

**Architecture:** `domain/WarningDays.kt` turns `List<WeatherAlert>` into level periods and days. `domain/WarningText.kt` writes them as text. The home signs, the sheet and the notifications only read those two.

**Tech Stack:** Kotlin, Jetpack Compose, DataStore, kotlinx.serialization, JUnit, Robolectric/Roborazzi.

**Spec:** `docs/superpowers/specs/2026-12-29-warnings-by-day-design.md`

## Global Constraints

- Work only in `/home/franciscocardoso/Documents/Projects/nimbus-weather-warnings`, branch `clearer-warnings`. Never touch the `nimbus-weather` folder: another agent is using it.
- Commit only if Fran has agreed to it. Never push.
- Change `design_system/design.md` before UI code, then run `python3 design_system/generator/gen.py`. Never edit `design.html` or `Tokens.kt` by hand. No new colours or text sizes.
- No comments unless the reason is not obvious. Official text is never shortened or reworded.
- Nimbus Glance (`Outlook.kt`, `OutlookWidget.kt`), `AlertsApi.kt` and the saved forecast format do not change.
- Level words: Extreme, Severe, Moderate, Minor, Advisory (for `Unknown`).
- Paths below are relative to `app/src/main/java/app/nimbus/` (code) and `app/src/test/java/app/nimbus/` (tests).

## Review Focus

- **End time before the start time** (US feeds do this when only the message's expiry is given): the warning is still shown, with no end time. Task 1.
- **An early period expires and leaves the feed:** no new notification, because nothing changed. Task 4.
- **The download of warnings fails, then works again:** no repeated notification. Task 4.
- **12-hour clock and a city in another time zone:** days split at the city's midnight and times read "9:00 AM – midnight". Tasks 1 and 2.
- **Large font with several hazards on one day:** signs wrap and level rows do not cut off their times. Task 3.

---

### Task 1: Warnings as days

**Files:**
- Create: `domain/WarningDays.kt`
- Modify: `domain/TimeFormat.kt`
- Test: `WarningDaysTest.kt`, `app/src/test/resources/meteoalarm_porto.json`

**Interfaces:**
- Consumes: `WeatherAlert`, `Severity.ordinalRank()`, `hazardOf`, `List<WeatherAlert>.current(now)`.
- Produces:
  - `@Serializable data class LevelPeriod(val severity: Severity, val start: Long?, val end: Long?)`: null start means already in effect, null end means none given.
  - `data class HazardDay(val hazard: Hazard, val periods: List<LevelPeriod>, val alerts: List<WeatherAlert>)` with `val severity: Severity` (its most serious).
  - `data class WarningDay(val start: Long, val hazards: List<HazardDay>)`: `start` is midnight.
  - `fun hazardPeriods(alerts: List<WeatherAlert>, now: Long): Map<Hazard, List<LevelPeriod>>`: not split at midnight.
  - `fun warningDays(alerts: List<WeatherAlert>, now: Long, time: TimeFormat): List<WarningDay>`
  - `TimeFormat.startOfDay(epoch: Long): Long`

- [ ] **Step 1: Create the test resource.** From `/tmp/claude-1000/s/407275688592/scratchpad/pt.json`, keep only the three warnings whose area is Porto, in feed order (severe, moderate, moderate).

- [ ] **Step 2: Write the failing tests.** `at("2026-12-31T09:00Z")` is a helper returning epoch seconds; `time = TimeFormat(0, true)`; `now` is 29 Dec 20:00Z.

```kotlin
@Test fun portoIsTwoDays() {
    val days = warningDays(porto, now, time)
    assertEquals(listOf(at("2026-12-31T00:00Z"), at("2027-01-01T00:00Z")), days.map { it.start })
    assertEquals(listOf(
        LevelPeriod(Moderate, at("2026-12-31T03:00Z"), at("2026-12-31T09:00Z")),
        LevelPeriod(Severe, at("2026-12-31T09:00Z"), at("2027-01-01T00:00Z")),
    ), days[0].hazards.single().periods)
    assertEquals(listOf(
        LevelPeriod(Severe, at("2027-01-01T00:00Z"), at("2027-01-01T06:00Z")),
        LevelPeriod(Moderate, at("2027-01-01T06:00Z"), at("2027-01-01T18:00Z")),
    ), days[1].hazards.single().periods)
}
```

Further tests, one assertion each on `warningDays` or `hazardPeriods`:

| Test | Input | Expected |
|---|---|---|
| `mostSeriousLevelWinsOverlaps` | Moderate 00-12, Severe 06-09 | Moderate 00-06, Severe 06-09, Moderate 09-12; the day's `alerts` holds both |
| `sameLevelJoins` | Moderate 00-06 and 06-12; also 00-08 and 06-12 | one Moderate 00-12 |
| `gapsStay` | Moderate 00-03 and 06-09 | two periods |
| `endingAtMidnightAddsNoDay` | Thu 09:00 to Fri 00:00 | Thursday only |
| `noStartIsToday` | onset null, ends tomorrow 06:00 | today with `start = null`; tomorrow from midnight to 06:00 |
| `noEndIsListedOnce` | starts Thu 09:00, expires null; also started yesterday | Thursday only with `end = null`; today only |
| `endBeforeStartCountsAsNoEnd` | starts Thu 09:00, expires Wed 09:00 | Thursday with `end = null` |
| `pastDaysAreLeftOut` | started two days ago, ends tomorrow 06:00 | today and tomorrow only |
| `expiredLeaves` | expired an hour ago | empty list |
| `hazardsMostSeriousThenEarliest` | Rain Moderate 00:00, Coast Severe 03:00, Wind Moderate 01:00 | Coast, Rain, Wind |
| `daysFollowTheCity` | `TimeFormat(-9 * 3600, true)`, 21:11-09:00 to 01:00-09:00 | two days split at 09:00Z |
| `officialTypeWins` | event "Storm" with `hazard = Rain` | `Hazard.Rain` |

- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests '*WarningDaysTest'`. Expected: does not compile, `warningDays` unresolved.
- [ ] **Step 4: Implement.** Per hazard, collect all starts and ends of the warnings that have an end, and give each gap between neighbours the most serious level covering it; join equal neighbours. Warnings with no end skip that step and become their own period. `warningDays` then cuts periods at each midnight; a day's `alerts` are the ones covering part of that day.
- [ ] **Step 5: Run the same command.** Expected: PASS.
- [ ] **Step 6: Commit** (if agreed): `Warnings: group by day and level`.

---

### Task 2: Text for days, times and notifications

**Files:**
- Create: `domain/WarningText.kt`
- Modify: `domain/TimeFormat.kt`
- Test: `WarningTextTest.kt`

**Interfaces:**
- Consumes: Task 1.
- Produces:
  - `val Severity.label: String`
  - `fun signDay(day: Long, now: Long, time: TimeFormat): String`
  - `fun signSpoken(day: WarningDay, now: Long, time: TimeFormat): String`
  - `fun periodText(p: LevelPeriod, day: Long, now: Long, time: TimeFormat): String`
  - `fun remaining(periods: List<LevelPeriod>, now: Long): List<LevelPeriod>`: drops ended periods and sets `start = null` on started ones.
  - `fun warningSummary(periods: List<LevelPeriod>, now: Long, time: TimeFormat): String`
  - `TimeFormat.date(epoch: Long): String`: "31 Dec"

- [ ] **Step 1: Write the failing tests** with `Locale.UK`.

| Function | Input | Expected |
|---|---|---|
| `signDay` | today; tomorrow; in 2 days; in 6 days; in 7 days | `Today`; `Tomorrow`; `Thu`; `Mon`; `5 Jan` |
| `signSpoken` | Thursday, Coast Severe and Rain Moderate | `Thursday: coast, severe; rain, moderate` |
| `periodText` | 03:00-09:00; 09:00-24:00; 00:00-06:00; 00:00-24:00 | `03:00 – 09:00`; `09:00 – midnight`; `midnight – 06:00`; `All day` |
| `periodText` | null start, ends 18:00; null start, ends 24:00 | `Until 18:00`; `Until midnight` |
| `periodText` | no end, starts later 09:00; no end, started | `From 09:00`; `In effect, no end time given` |
| `periodText` | 12-hour clock, 09:00-24:00 | `9:00 AM – midnight` |
| `warningSummary` | Porto, 29 Dec | `Thu 03:00 – Fri 18:00, severe from Thu 09:00` |
| `warningSummary` | Porto, Thu 04:00; Thu 12:00 | `Until Fri 18:00, severe from Thu 09:00`; `Until Fri 18:00, severe until Fri 06:00` |
| `warningSummary` | one level, Thu 03:00-09:00 | `Thu 03:00 – 09:00, moderate` |
| `warningSummary` | Severe 03-09 then Moderate 09-12 on Thu, seen on Wed | `Thu 03:00 – 12:00, severe until Thu 09:00` |
| `warningSummary` | two periods with a gap | the first period only |
| `warningSummary` | no end, later; no end, started | `From Thu 09:00, severe`; `In effect, severe` |

12-hour comparisons normalise the space before AM/PM, which differs between Java versions.

- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*WarningTextTest'`. Expected: does not compile.
- [ ] **Step 3: Implement** the functions above. `warningSummary` starts from `remaining(periods, now)`.
- [ ] **Step 4: Run the same command.** Expected: PASS.
- [ ] **Step 5: Commit** (if agreed): `Warnings: day and time wording`.

---

### Task 3: Home signs and the by-day sheet

**Files:**
- Modify: `design_system/design.md`, `design_system/generator/body.html` (then regenerate)
- Modify: `ui/components/Alerts.kt`, `ui/components/Sheets.kt`, `ui/home/WeatherPage.kt:106,187-191,250`, `domain/Hazard.kt`
- Create: `app/src/main/res/drawable/ic_hazard_flood.xml`, `ic_hazard_ice.xml`, `ic_hazard_air.xml`
- Test: `WarningsUiTest.kt`; modify `HazardTest.kt`, `HideAndSettingsTest.kt:92-97`, `CitiesTest.kt` (severity test), `ScreenshotTest.kt:179-205`

**Interfaces:**
- Consumes: Tasks 1 and 2.
- Produces:
  - `@Composable fun DaySign(day: WarningDay, now: Long, time: TimeFormat, onClick: () -> Unit)`
  - `@Composable fun MoreDaysSign(count: Int, onClick: () -> Unit)`
  - `@Composable fun AlertsSheet(days: List<WarningDay>, openAt: Long, time: TimeFormat, now: Long, onDismiss: () -> Unit)`
  - `DetailSheetFrame` gains `scroll: ScrollState = rememberScrollState()` as its second parameter.

- [ ] **Step 1: Run the generator on the unchanged file.** `python3 design_system/generator/gen.py && git diff --stat`. Expected: no changes, so later differences are ours.
- [ ] **Step 2: Update `design.md`.** Rewrite the `warning` part of **Sign** with the "Home screen" rules from the spec, and add a **Warnings sheet** entry with the "Sheet" rules. Update the sample sign in `body.html` to "Thu" with two icons. Run the generator. Expected: contrast check passes; `Tokens.kt` unchanged.
- [ ] **Step 3: Write the failing UI tests.**

```kotlin
@Test fun oneSignPerDayThenTheRest()    // 5 days: nodes "Thu", "Fri", "Sat", "+2 days"; "Sun" does not exist
@Test fun oneDayLeftIsSingular()        // 4 days: "+1 day"
@Test fun signIsSpokenInFull()          // content description "Thursday: coast, severe; rain, moderate"
@Test fun tappingADayOpensTheSheetThere() // tap the last sign of a long list: that day's heading is displayed
@Test fun textIsHiddenUntilTheHazardIsTapped() // description absent, tap "Coast", present, tap again, absent
@Test fun identicalTextAppearsOnce()    // the same description at the same level on one day: one node
@Test fun bothTextsOfAnOverlapAreShown()
@Test fun headlineOnlyWhenItAddsSomething() // "Yellow Rain Warning for Porto" hidden; "Heavy rain after 15:00" shown
@Test fun largeFontKeepsTimes()         // font scale 2: "09:00 – midnight" has no visual overflow
```

A headline adds nothing when it equals the event, or is the event followed by " for " and anything.

- [ ] **Step 4: Update the existing tests.** Move `HazardTest`'s pill tests that Task 1 does not already cover to `WarningDaysTest`, and remove the rest. `HideAndSettingsTest` clicks `Today: rain, moderate`, then taps "Rain" in the sheet. `CitiesTest` checks the text colour of "Moderate". The `signs` screenshots use Porto plus a moderate rain warning.
- [ ] **Step 5: Run** `./gradlew testDebugUnitTest --tests '*WarningsUiTest'`. Expected: does not compile.
- [ ] **Step 6: Implement.**
  - Draw the icons like the existing hazard icons: 16 dp, 1.6 stroke, round caps. Flood is a house above a wave, ice an icicle, air three dots over a line.
  - Move the sign's frame out of `Sign` so `DaySign`, `MoreDaysSign` and `restore` share it.
  - `WeatherPage` keeps the tapped day's `start` as a saveable `Long?` in place of `showAlerts`.
  - Delete `WarningPill`, `warningPills`, `WarningSign`, `alertWindow` and the private `severityLabel`.
  - Hazard rows have a spoken state of "Expanded" or "Collapsed" and are at least `Tokens.Size.hit` tall.
- [ ] **Step 7: Run** `./gradlew testDebugUnitTest --tests '*WarningsUiTest' --tests '*HazardTest' --tests '*WarningDaysTest' --tests '*HideAndSettingsTest' --tests '*CitiesTest' --tests '*TokensGuardTest'`. Expected: PASS.
- [ ] **Step 8: Look at the screens.** Add `warnings_sheet` (closed and open, light and dark) and `signs_large_font` to `ScreenshotTest`, run `./gradlew recordRoborazziDebug --tests '*ScreenshotTest'`, and view them as one contact sheet. Check that the 13 hazard icons can be told apart.
- [ ] **Step 9: Commit** (if agreed): `Warnings: signs per day and a sheet by day`.

---

### Task 4: One notification per hazard

**Files:**
- Modify: `Notifications.kt:33-53`, `widget/WidgetScheduler.kt:94-98`, `data/SettingsStore.kt:160-169`
- Test: `WarningNotificationTest.kt`

**Interfaces:**
- Consumes: `hazardPeriods`, `remaining`, `warningSummary`.
- Produces:
  - `suspend fun SettingsStore.markNotified(periods: Map<Hazard, List<LevelPeriod>>, now: Long): Set<Hazard>`: saves the periods and returns the hazards to send.
  - `fun Notifications.showWarning(context: Context, place: Place, hazard: Hazard, periods: List<LevelPeriod>, alerts: List<WeatherAlert>, now: Long, time: TimeFormat)`

- [ ] **Step 1: Write the failing tests.**

```kotlin
@Test fun newHazardIsSent()
@Test fun sameTimesWithNewIdsAreNotSentAgain()
@Test fun anExpiredFirstPeriodIsNotAChange()   // Porto on 29 Dec, then on Thu 10:00 without the first warning: empty set
@Test fun aMissingUpdateDoesNotRepeat()        // sent, then an empty map, then the same periods: empty set
@Test fun aLongerOrMoreSeriousPeriodIsSent()
@Test fun portoSendsOneNotification()          // title "Coast warning · Porto", text "Thu 03:00 – Fri 18:00, severe from Thu 09:00"
@Test fun aChangeReplacesTheNotification()     // still one active, with the new text
@Test fun expandedTextAddsTheMostSeriousDescription()
@Test fun minorOnlySendsNothing()
@Test fun otherHazardTitle()                   // "Weather warning · Porto", not "Warning warning"
```

- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests '*WarningNotificationTest'`. Expected: does not compile.
- [ ] **Step 3: Implement.** Save a JSON map by hazard under a new DataStore key and remove `notifiedAlerts`. A hazard is sent when `remaining(saved, now) != remaining(current, now)`. Saved hazards missing from an update stay until their last period ends. Minor-only hazards are neither sent nor saved. The notification id is the hazard's name hash, so a change replaces the earlier one. `Notifications` uses the phone's 12/24-hour setting and the bundle's UTC offset. The worker keeps its `canNotify` check before marking.
- [ ] **Step 4: Run the same command.** Expected: PASS.
- [ ] **Step 5: Commit** (if agreed): `Notifications: one per hazard, with its times`.

---

### Task 5: Full check and gallery

**Files:**
- Modify: `docs/screenshots/*.png` (only those that changed), `CLAUDE.md` (architecture line for the two new domain files)

- [ ] **Step 1: Run** `./gradlew testDebugUnitTest lintDebug assembleRelease`. Expected: all tests pass, no lint errors, APK built.
- [ ] **Step 2: Refresh the gallery** with `docs/screenshots/refresh.sh`. Expected: only home screens with a warning sign change. Restore any other file that differs.
- [ ] **Step 3: Check the scope.** `git diff --stat main` lists only files named in this plan, and `nimbus-weather` is still on `tap-widget`.
- [ ] **Step 4: Commit** (if agreed): `Docs: warnings by day`. Leave `Nimbus.apk` until Fran asks for it.
