# Icons and colours page: plan

Spec: `docs/superpowers/specs/2026-12-29-icon-guide-design.md`. Commits only when the user asks.

- [x] Update `design.md` (settings table, page rule, Guide row), run `gen.py`. Verify: contrast check passes.
- [x] `IconGuideTest`: page opens from Settings and returns; every condition, hazard, severity and signal is on it; imperial units are used; no text is cut off at font scale 2. Verify: fails.
- [x] `Notable`: public thresholds. `hazardIcon`, `severityLabel`, `toneFor`: internal. `signalDetail` shared with the Glance options.
- [x] `ui/settings/IconGuide.kt` and the Help row in `SettingsScreen.kt`. Verify: test passes.
- [x] Screenshots light, dark, font scale 2. Verify: look at them.
- [ ] README line, full tests, lint.
