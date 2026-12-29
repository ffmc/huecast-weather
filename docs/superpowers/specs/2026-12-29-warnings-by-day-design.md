# Warnings by day

Status: approved by Fran on 2026-12-29.

## Why
Opening a warning shows a lot of text, and it is hard to tell when the warning is for. On 29 December one rough-sea event in Porto appeared as three entries in severity order, each with only a start time and with the same text repeated.

## Goal
See at a glance which days have warnings and what they are, then read more only if wanted.

Not included: changes to Nimbus Glance, to where warnings come from or how they are matched to a place, translating or shortening official text, and new notification settings.

It fails if a warning, a time or any official safety text can no longer be found in the app.

## Approaches
- **One shared step (picked):** a function in `domain/` turns the warnings into days. The signs, the sheet and the notifications use the same rules, and it can be tested with real responses.
- **Group when downloading:** changes the saved data that Nimbus Glance also reads.
- **Group separately in each screen:** the same rules would exist twice and could drift apart.

Layouts considered and not picked: one block per hazard, a coloured time bar, home signs per hazard with days, and a home card listing the days.

## Rules
- Expired warnings and green entries are left out, as now. Past days are never listed.
- Days run midnight to midnight in the place's time zone. A period that crosses midnight is split, so each day is complete by itself.
- Within a day, warnings are grouped by hazard. The most serious hazard comes first, then the one that starts first.
- Within a hazard, periods are in time order. Touching or overlapping periods of the same level are joined.
- Where levels overlap, the more serious one is shown for the shared hours. The official text of both stays in the details.
- No start time: it counts as already in effect.
- No end time: listed once, under its start day, or today if it has started.

## Home screen
- One sign per day, in date order: the day, then one icon per hazard, each in the colour of its most serious level that day. Days are "Today", "Tomorrow", then the short weekday; from a week ahead, the date.
- Three days at most, then one sign for the rest, such as "+4 days".
- Tapping a day opens the sheet at that day. "+4 days" opens it at the fourth day.
- `restore` stays last and works as now.
- Screen readers hear the whole sign, such as "Thursday: coast, severe; rain, moderate".
- With no names on the signs, each hazard needs its own icon. Today these share one: coast and flood, snow and ice, fog and air. Flood, ice and air get new icons.

## Sheet
- Every day with a warning is a heading, with its date beside it: "Thursday 31 Dec".
- Under it, each hazard has its icon, its name and one row per level with its times: "Severe 09:00 – midnight". The most serious level is in medium weight.
- A warning for the whole day says "All day". With no end time it says "From 09:00", or "In effect, no end time given" once it has started.
- Tapping a hazard opens its official text below it; tapping again closes it. All start closed.
- The text is grouped by level, most serious first, unchanged. Identical text appears once. It includes the official name, description, advice and source.
- The headline is shown only when it says something the name does not.
- The "What to do" label goes, because Portugal uses that field for impacts.

## Notifications
- One per hazard instead of one per warning.
- Title: "Coast warning · Porto". Text: "Thu 03:00 – Fri 18:00, severe from Thu 09:00". Expanded, it adds the official description of the most serious level.
- The times cover the current or next unbroken period. A later, separate period is added only if it is more serious: "Thu 03:00 – 09:00, moderate; severe from Fri 09:00". Others are in the app.
- Moving to another region counts as new.
- It is sent when a hazard is new, or when its times or level change. A reissued warning with the same times and level sends nothing. A change replaces the earlier notification.
- Hazards with only minor warnings send nothing, as now.
- If notifications are not allowed yet, they are sent once they are, as now.

## Design system
`design.md` changes first, then the generator runs: the `warning` sign becomes a day with icons, and the warnings sheet gets its own entry. No new colours or text sizes.

## Checks
- Unit tests for each rule above, including Porto's real three-part warning (added to the test resources) and the Alaska response already there.
- Unit tests for the notification text and for when one is sent.
- Screenshots of the home signs and the sheet, closed and open, in light and dark, and at a large font size.
- The full unit test suite and lint.

Not checked here: notifications on a real phone.

## Left to the builder
How the shared step is structured, the drawing of the three new icons, and how the sheet scrolls to the chosen day.
