# Join matching warning days

Status: approved by Fran on 2026-12-29. Changes the signs and sheet in `2026-12-29-warnings-by-day-design.md`.

## Why
One coastal warning in Porto, Thu 03:00 to Fri 18:00, appears as two identical signs. Both open the same view with the same text.

## Goal
Two signs next to each other never look the same, and each official text appears once per group.

Not included: notifications, Nimbus Glance, and where warnings come from.

It fails if a warning, a time or any official text can no longer be found in the app.

## Approaches
- **Join matching days (picked):** keeps the view by day and removes the repeats.
- **Show only the tapped day in the sheet:** still two identical signs with nearly the same text.
- **One sign and block per hazard:** never repeats, but loses the view by day.

## Rules
- Consecutive days are joined when they have the same hazards with the same most serious levels. A day without warnings between them keeps them apart.
- Days that differ stay separate, even if one hazard continues across them.
- Inside a group, periods are not cut at midnight. They are cut only at the edges of the group.
- Sign: "Thu – Fri", "Today – Fri". One day keeps its current name.
- Sheet heading: "Thursday – Friday", with "31 Dec – 1 Jan" beside it.
- In a group of several days, times carry the weekday: "Thu 09:00 – Fri 06:00". The weekday is not repeated within one day: "Thu 03:00 – 09:00". One day keeps its current times.
- Three signs at most, counting groups. "+N days" counts the days that are not shown.
- Screen readers hear the full range: "Thursday to Friday: coast, severe".

## Checks
Unit tests for each rule, with Porto's real warning giving one group; screenshots of the signs and the sheet; the full test suite and lint.
