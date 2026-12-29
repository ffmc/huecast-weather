# Warning timelines

Status: approved by Fran on 2026-12-29. Replaces the sheet in `2026-12-29-warnings-by-day-design.md` and `2026-12-29-join-matching-warning-days-design.md`. The home signs stay as they are.

## Why
The combined sign on the home screen works, but the sheet behind it is confusing: its times cross days, such as "Thu 09:00 – Fri 06:00", and the official text of every level opens as one long block.

## Goal
Read a warning from top to bottom as it happens: when it starts, when it gets worse, when it ends. With several warnings, see all of them and their worst period at once.

Not included: the home signs, notifications, Nimbus Glance, and where warnings come from.

It fails if a warning, a time or any official text can no longer be found in the app.

## Approaches
Mockups: https://claude.ai/artifact/UeUEu8sUVK9W7M9ZL2pjiD
- **One timeline per warning (picked):** shows every warning at once and works for one or five. Overlaps are seen by comparing rows.
- **One shared timeline:** shows overlaps, but is long and mixes the warnings.
- **Buttons to switch:** short, but hides the other warnings, and gets cramped with three or more.

## The sheet
- The title is "Warnings". Under it is one row per hazard for all days, most serious first, then the one that starts first.
- A row has the hazard's square, its name, and its worst period: "Severe Thu 09:00 – Fri 06:00". With several equally serious periods, it is the current or next one.
- Tapping a row opens or closes its timeline. Several can be open.
- Tapping a sign opens the sheet with that day's most serious hazard open and scrolled to. "+N days" does the same for the first day not shown. The other rows start closed.
- A timeline is never cut at midnight or by the days on the signs.

## The timeline
- One step per change of level, with its time on the left: "Thu 03:00 Moderate", "Thu 09:00 Rises to severe", "Fri 06:00 Back to moderate", "Fri 18:00 Ends". Falling to a level not seen before is "Drops to moderate".
- A dot and a line in the level's colour join each step to the next. The end is an empty dot.
- A period already in effect starts with "Now". Periods that are over are not shown.
- With no end time, the last step is "No end time given".
- If the hazard stops and returns, both parts are in the same timeline, with "Ends" and no line between them.
- Times use the weekday, or the date from a week ahead.
- At large font sizes the time goes above its step.

## Official text
- Each step shows the official description. "Full text" opens the rest: the official name, the headline when it adds something, and the advice.
- When a step's text is the same as an earlier step's, it says "Same as Thu 03:00" instead.
- Where a less serious warning overlaps a more serious one, its text is under "Full text" of the first step it covers, so none is lost.
- Text is never shortened or reworded. The source is at the end of each timeline.

## Screen readers
A row is read as "Coast, severe, Thursday 09:00 to Friday 06:00", expanded or collapsed. A step is read as one item, time first.

## Design system
`design.md` changes first: a new entry for the timeline and a new text for the warnings sheet. No new colours or text sizes. The dot is 12, the line 4, from the spacing scale.

## Code
- A new function in `domain/` turns the warnings into timelines, using the periods that notifications already use, so both show the same times.
- The functions used only by the old sheet are removed: `headingDays`, `headingDates`, `periodText`.

## Checks
- Unit tests for each rule above, with Porto's real warning giving four steps.
- Interface tests: opening from a sign, several rows open, "Full text", and large font.
- Screenshots of one warning and of several, in light and dark.
- Tests are run only after asking Fran.

## Left to the builder
How the timeline is structured in code, and how the sheet scrolls to a row.
