<img src="docs/logo/huecast.svg" width="96" alt="Huecast logo">

# Huecast

**Know the weather in one glance.** Huecast is an Android weather app built around clear charts, so you can see what it's like now and what's coming in a couple of seconds, from the app or from a widget on your Home Screen.

It's free, with no account, no ads and no API key.

<p>
  <img src="docs/screenshots/home_rain_dark.png" width="200" alt="Home screen on a rainy day, dark mode">
  <img src="docs/screenshots/home_rain_light.png" width="200" alt="The same rainy day in light mode">
  <img src="docs/screenshots/home_sun_light.png" width="200" alt="Home screen on a clear day">
  <img src="docs/screenshots/home_evening_dark.png" width="200" alt="Home screen on a clear evening">
</p>

## Made to be read quickly

- **Colour means temperature.** Cold and warm have the same colours in the hourly curve, the daily strips and the widgets, so you see a warm afternoon before you read a number.
- **Rain is easy to compare.** Hourly rain bars keep the same scale every day, so a tall bar always means heavy rain, and the exact amount is written above it.
- **The week fits in one look.** Every day's low and high sit on a shared scale, which shows the warmest and coldest days straight away.
- **The main point comes in words.** "Moderate rain starting in 15 min" or "3° warmer than yesterday" tells you what matters, and the chart shows the detail.
- **Widgets stay familiar at any size.** A larger widget adds information and keeps everything else where it was.

## Features

- **Current weather** for your location, with a one-line summary ("Overcast. 3° warmer than yesterday") and a background that changes with the conditions and time of day.
- **Saved cities.** Search for any city, save it, and swipe between places on the main screen. Reorder them by holding the handle and dragging, remove them by swiping.
- **Next hour:** a graph of rain over the next 60 minutes.
- **Next 24 hours:** weather icons, temperature curve, rain amount bars, chance of rain and wind for each hour.
- **Next 5 or 10 days** as a list, where a strip shows how warm each part of the day is and when it rains, or as a scrollable line chart of highs and lows (switch with the pill in the card's corner).
- **Severe weather alerts** (US via the National Weather Service, Europe via MeteoAlarm), with optional notifications.
- **Detail cards** for wind, humidity, UV index, air quality, pollen, feels like, precipitation, pressure, visibility, sun and moon. Tap a card for a chart and more numbers.
- **Dark and light mode** that follow the phone, or force either in Settings. The home screen and widgets can use a background that matches the weather, or a plain light/dark one.
- **Choose the forecast model:** Best match (default), ECMWF, NOAA GFS, DWD ICON, Météo-France, UK Met Office or Canada GEM, all served by Open-Meteo. Handy when models disagree about your area.
- **Customisable:** four icon styles, several temperature colour palettes, metric or imperial units, and you can hide or reorder the home screen cards.
- **Icons and colours explained** on a page in Settings, drawn in the icon style, palette and units you chose.

<p>
  <img src="docs/screenshots/daily_list.png" valign="top" width="405" alt="Next 5 days as a list with a temperature strip for each day">
  <img src="docs/screenshots/daily_lines.png" valign="top" width="405" alt="Next 5 days as lines of highs and lows">
</p>

<p>
  <img src="docs/screenshots/sheet_precipitation.png" valign="top" width="266" alt="Precipitation details: hourly bars, chance and the next days">
  <img src="docs/screenshots/sheet_sun.png" valign="top" width="266" alt="Sun details: day, twilight and golden hour on a strip">
  <img src="docs/screenshots/sheet_airquality.png" valign="top" width="266" alt="Air quality details with a scale for each pollutant">
</p>

<p>
  <img src="docs/screenshots/settings_dark.png" width="200" alt="Settings: one list with every current choice, dark mode">
  <img src="docs/screenshots/settings_light.png" width="200" alt="Settings in light mode">
  <img src="docs/screenshots/settings_theme_sheet_dark.png" width="200" alt="Choosing the theme in a sheet">
  <img src="docs/screenshots/settings_home_cards_dark.png" width="200" alt="Showing, hiding and reordering the home screen cards">
</p>

## Widgets

There are three widgets, and you can resize each one from a small tile to most of the screen.

**Huecast Hourly** shows the current weather and the next hours, plus a list of the coming days with the chance of rain and wind when large, and humidity when there is room.

<img src="docs/screenshots/hourly_sizes.png" width="820" alt="Huecast Hourly at five sizes, from 2x2 to 4x4">

**Huecast Daily** shows the current weather and the coming days: a line of highs, a line of lows, and the chance of rain. Taller sizes add wind, humidity, air quality, sunrise, sunset and bars for the amount of rain.

<img src="docs/screenshots/daily_sizes.png" width="820" alt="Huecast Daily at five sizes, from 2x2 to 4x4">

On the medium size, touching the chart of Huecast Hourly or Daily switches between hours and days. Touching anywhere else opens the app.

**Huecast Glance** says what is coming in the next 12 hours in one or two lines, and its background colour shows which kind: red for severe official warnings, amber for gusts from 50 km/h, blue for rain, orange for 32° or more, violet for a drop of 6° within 3 hours, and neutral when nothing is coming. It goes from 2x1 to 4x4, where it adds a chart: rain and wind when either is coming, temperature otherwise, or always the one you pick. You choose the alerts and the chart when you add it, and can change them later in Settings > Widgets.

<img src="docs/screenshots/glance_sizes.png" width="820" alt="Huecast Glance at five sizes, with rain and gusts coming">

<p>
  <img src="docs/screenshots/glance_warning.png" width="266" alt="Huecast Glance in red for a severe warning">
  <img src="docs/screenshots/glance_heat.png" width="266" alt="Huecast Glance in orange for heat">
  <img src="docs/screenshots/glance_calm.png" width="266" alt="Huecast Glance when nothing is coming">
</p>

The background can follow the weather, or be plain dark or light:

<p>
  <img src="docs/screenshots/hourly_sky.png" width="266" alt="Widget with the weather background">
  <img src="docs/screenshots/hourly_dark.png" width="266" alt="Widget with the plain dark background">
  <img src="docs/screenshots/hourly_light.png" width="266" alt="Widget with the plain light background">
</p>

Widgets refresh every 30 minutes by default (30 min, 1 hour or 2 hours in Settings), and tapping one opens the app.

Widgets show your current location (the last one the app saw), or your first saved city if location is off. You can pick a saved city for them instead in Settings > Widgets.

## Install

Requires Android 8.0 (API 26) or newer.

1. Download [`Huecast.apk`](Huecast.apk) on your phone (use the "Download raw file" button on GitHub).
2. Open it. When Android asks, allow installing apps from your browser or file manager ("Install unknown apps").
3. Open Huecast and allow location access to see your local weather. You can skip it and search for a city instead.
4. For widgets: long-press the Home Screen, choose Widgets, and look for Huecast.

The APK is signed with a debug key, so it is not on the Play Store and cannot be updated over a Play Store version. To update, install a newer APK over it.

Huecast was called Nimbus until December 2026. Android treats it as a new app, so it does not update an installed Nimbus: add your cities and widgets again, then uninstall Nimbus.

### Permissions

| Permission | Why |
| --- | --- |
| Location | Weather for where you are. Optional. |
| Internet | Fetching forecasts. |
| Notifications | Severe weather alerts. Optional, can be turned off in Settings. |

## Privacy

Huecast has no account, analytics or ads. Forecasts and city searches go to [Open-Meteo](https://open-meteo.com) (no API key) and alerts to the National Weather Service or MeteoAlarm. Those requests contain the coordinates of the place you are looking at, and your search text when you search for a city. Saved cities and settings stay on the phone.

## Data sources

- Forecast, air quality, pollen and city search: [Open-Meteo](https://open-meteo.com)
- Alerts: [NWS](https://www.weather.gov) (US), [MeteoAlarm](https://meteoalarm.org) (Europe)

## Known limitations

- There is no radar map.
- Alerts exist only for the US and MeteoAlarm countries. MeteoAlarm warnings are matched to a place by region name, so a nearby region's warning can be missed or included.
- Widgets use the last location from when the app was opened and do not request background location. A city chosen in Settings > Widgets applies to all of them.
- Tested through unit tests and rendered screenshots; the on-device behaviour (permission flow, widget refresh, notifications) has had limited testing.

## Build from source

Requires JDK 17+ and the Android SDK (platform 35, build-tools 35). Create `local.properties` with `sdk.dir=/path/to/android/sdk`.

```sh
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests
./gradlew recordRoborazziDebug     # renders screens and widgets to app/screenshots/
```

`settings.gradle.kts` lists a Google-hosted Maven Central mirror first because Maven Central was blocked in the environment where the app was first built. On a normal machine you can use plain `mavenCentral()`.

## Project layout

Kotlin, Jetpack Compose and Glance, with hand-written dependency injection (no Hilt or Room). Package `app.huecast`.

- `domain/` models, weather code mapping, units, moon phase, summary sentences
- `data/` Open-Meteo and alerts clients, settings (DataStore), location, repository with file cache
- `ui/` Compose screens (home pager, locations, settings) and components; charts are drawn on Canvas
- `ui/icons/WeatherIconPainter.kt` the weather icons, drawn once and shared by the app (animated) and the widgets (bitmaps)
- `widget/` Glance widgets, WorkManager refresh and alert notifications
- `design_system/design.md` the design system: colours, text, spacing, controls, charts and widget rules. `design_system/generator/gen.py` turns it into the app's tokens and a style guide
- `docs/screenshots/refresh.sh` rebuilds the pictures in this README

## License

Copyright (c) 2026 Francisco Cardoso. All rights reserved. See [LICENSE](LICENSE). You are welcome to install and use the app, but the code may not be copied, modified or redistributed without permission.
