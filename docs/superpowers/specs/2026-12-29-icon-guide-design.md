# Icons and colours page

**Why:** the app should be clear without help, but anyone unsure about an icon or colour can look it up.

**Goal:** a page in Settings (group Help, row "Icons and colours") that explains every weather, measure and warning icon and every colour with a meaning, in the app and on widgets.

**Not included:** standard buttons (back, search, delete), a tutorial, help beside each chart.

**Approaches**
- Page drawn with the app's own icons and colours. Chosen: it follows the icon style, palette, units and theme, and cannot go out of date.
- Static pictures: go out of date.
- Help beside each chart: adds clutter.

**Sections:** weather, measures, temperature, rain and wind, chart colours, levels, warnings, Nimbus Glance and widgets.
- Icons that stand for two things get one row naming both (coast and flood, snow and ice, fog and air quality, freezing rain and sleet).
- Thresholds come from the code that applies them, never typed again in the text.
- `design.md` allows this third page, and this row has no current value.

**Checks:** a test that every condition, hazard, severity and Glance signal is explained; screenshots in light, dark and the largest font.
