<img src="docs/logo/huecast.svg" width="96" alt="Huecast logo">

# Huecast

**Know the weather in one glance.** Huecast is an Android weather app built around colour and clear charts, so you can see what it's like now and what's coming in a couple of seconds, from the app or from a widget on your Home Screen.

It's free, with no account, no ads and no API key.

<p>
  <img src="docs/screenshots/home_rain_dark.png" width="200" alt="Home screen on a rainy day, dark mode">
  <img src="docs/screenshots/home_rain_light.png" width="200" alt="The same rainy day in light mode">
  <img src="docs/screenshots/home_sun_light.png" width="200" alt="Home screen on a clear day">
  <img src="docs/screenshots/home_evening_dark.png" width="200" alt="Home screen on a clear evening">
</p>

## Made to be read quickly

- **Colour means temperature.** Cold and warm have the same colours in the hourly curve, the daily strips and the widgets, so you see a warm afternoon before you read a number.
- **One block for sky and rain.** An outline is a clear sky, and the fuller the block, the more cloud. It turns blue when rain is likely, darker for more rain, with the chance written inside. Snow has a snowflake on the grey of its sky. A dry day shows its usual sky by day, not its worst hour.
- **The week fits in one look.** Every day is a strip with the colours of its temperatures, which shows the warmest and coldest days straight away.
- **Wind and humidity stay quiet.** They are grey on a normal day and get colour when the wind is strong or the air is dry or very humid. More arrows mean stronger wind.
- **The main point comes in words.** "Moderate rain starting in 15 min" or "Overcast, feels 11°" tells you what matters, and the chart shows the detail.
- **Widgets stay familiar at any size.** A larger widget adds information and keeps everything else where it was.

## Features

- **Current weather** for your location, with a one-line summary of what matters most ("Overcast, feels 11°, rain in 15 min").
- **Saved cities.** Search for any city, save it, and swipe between places on the main screen. Reorder them by holding the handle and dragging, remove them by swiping.
- **Next hour:** rain or snow over the next 60 minutes, shown when some is coming.
- **Now and the next 24 hours:** one curve that scrolls sideways, with the current temperature on it and the weather block and wind of each hour above it. Hours with rain or snow also show how much.
- **Next 5 or 10 days** as a list, where a strip shows how warm each part of the day is and when it rains, with arrows on days with strong wind or gusts, or as a scrollable line chart of highs and lows (switch with the pill in the card's corner). Each day runs from morning to night, 06:00 to 06:00. Touch one to see its hours.
- **Severe weather alerts** (US via the National Weather Service, Europe via MeteoAlarm), with optional notifications.
- **Detail cards** for wind, humidity, UV index, air quality, pollen, feels like, precipitation, pressure, visibility, sun and moon. Most show the next 24 hours in colour and what changes next. Tap a card for a chart made for that measure; for most of them you can touch a day to see its hours.
- **Dark and light mode** that follow the phone, or force either in Settings. Widgets follow the phone.
- **Choose the forecast model:** Best match (default), ECMWF, NOAA GFS, DWD ICON, Météo-France, UK Met Office or Canada GEM, all served by Open-Meteo. Handy when models disagree about your area.
- **Customisable:** a standard and a colour-blind friendly set of colours, metric or imperial units, and you can hide or reorder the home screen cards.
- **How to read Huecast**, a help page that opens once on a new install and stays in Settings, drawn in the colours and units you chose.
- **What's new** lists the changes of every version. Touch the version at the bottom of Settings.

<p>
  <img src="docs/screenshots/daily_list.png" valign="top" width="266" alt="Next 5 days as a list with a temperature strip for each day">
  <img src="docs/screenshots/daily_lines.png" valign="top" width="266" alt="Next 5 days as lines of highs and lows">
  <img src="docs/screenshots/day_hours.png" valign="top" width="266" alt="Monday opened, with the hours of its night: sky, chance of rain, temperature and wind">
</p>

<p>
  <img src="docs/screenshots/sheet_precipitation.png" valign="top" width="266" alt="Precipitation details: the next days, and a bar with amount and chance for every three hours">
  <img src="docs/screenshots/sheet_wind.png" valign="top" width="266" alt="Wind details: a band that gets thicker and more colourful with the wind, with arrows below">
  <img src="docs/screenshots/sheet_sun.png" valign="top" width="266" alt="Sun details: day, twilight and golden hour on a strip">
  <img src="docs/screenshots/sheet_airquality.png" valign="top" width="266" alt="Air quality details: the next days, blocks for every three hours and the pollutants">
</p>

<p>
  <img src="docs/screenshots/settings_dark.png" width="200" alt="Settings: one list with every current choice, dark mode">
  <img src="docs/screenshots/settings_light.png" width="200" alt="Settings in light mode">
  <img src="docs/screenshots/settings_theme_sheet_dark.png" width="200" alt="Choosing the theme in a sheet">
  <img src="docs/screenshots/settings_home_cards_dark.png" width="200" alt="Showing, hiding and reordering the home screen cards">
</p>

## Widgets

There are two widgets, and you can resize each one from a small tile to most of the screen.

**Huecast** shows the current weather on the left (temperature, feels like, sky, next rain and wind) and the forecast on the right. Touch the forecast to change between hours and days. Large sizes show both: the hours, with a list of the coming days below them. Touching anywhere else opens the app.

<img src="docs/screenshots/widget_sizes.png" width="820" alt="The Huecast widget at several sizes, from small to large">

<p>
  <img src="docs/screenshots/widget_dark.png" width="400" alt="The Huecast widget in dark mode">
  <img src="docs/screenshots/widget_light.png" width="400" alt="The Huecast widget in light mode">
</p>

**Huecast Glance** has one message at a time: the temperature, one sentence, and one row of blocks that shows the same. It says the most important thing in the next 12 hours: severe official warnings, gusts from 50 km/h, rain or snow, 32° or more, or a drop of 6° within 3 hours. When nothing is coming, it says how long it stays dry and shows the next days. A larger widget shows the same things larger. You choose the alerts when you add it, and can change them later in Settings > Widgets.

<img src="docs/screenshots/glance_sizes.png" width="820" alt="Huecast Glance at five sizes, with rain and gusts coming">

<p>
  <img src="docs/screenshots/glance_warning.png" width="266" alt="Huecast Glance with a severe warning">
  <img src="docs/screenshots/glance_heat.png" width="266" alt="Huecast Glance on a hot day">
  <img src="docs/screenshots/glance_calm.png" width="266" alt="Huecast Glance when nothing is coming">
</p>

Widgets refresh every 30 minutes by default (30 min, 1 hour or 2 hours in Settings), and follow the phone's dark or light mode. Apart from the forecast that swaps, touching one opens the app.

Widgets show your current location (the last one the app saw), or your first saved city if location is off. You can pick a saved city for them instead in Settings > Widgets.

## Install

Requires Android 8.0 (API 26) or newer.

1. Download [`Huecast.apk`](Huecast.apk) on your phone (use the "Download raw file" button on GitHub).
2. Open it. When Android asks, allow installing apps from your browser or file manager ("Install unknown apps").
3. Open Huecast and allow location access to see your local weather. You can skip it and search for a city instead.
4. For widgets: long-press the Home Screen, choose Widgets, and look for Huecast.

The app is not on the Play Store. From version 1.10.0 it updates from inside: a dot on the gear means there is a new version, and Settings installs it. Settings > Check for updates looks right away. To update an older version, install a newer APK over it. Version 1.1.0 has a new signing key, so uninstall version 1.0.0 first: Android refuses to update across keys, and your saved cities and settings are cleared.

Huecast was called Nimbus until December 2026. Android treats it as a new app, so it does not update an installed Nimbus: add your cities and widgets again, then uninstall Nimbus.

### Permissions

| Permission | Why |
| --- | --- |
| Location | Weather for where you are. Optional. |
| Internet | Fetching forecasts. |
| Notifications | Severe weather alerts. Optional, can be turned off in Settings. |
| Install apps | Only for Huecast's own updates. Android asks the first time you update from the app. |

## Privacy

Huecast has no account, analytics or ads. Forecasts and city searches go to [Open-Meteo](https://open-meteo.com) (no API key) and alerts to the National Weather Service or MeteoAlarm. Those requests contain the coordinates of the place you are looking at, and your search text when you search for a city. Once a day, when you open the app, and when you touch Check for updates, it also reads a small file in this repository on GitHub to see if there is a new version. Saved cities and settings stay on the phone.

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
- `ui/components/Blocks.kt` the weather blocks, arrows and temperature chart, drawn once and shared by the app and both widgets
- `widget/` Glance widgets, WorkManager refresh and alert notifications
- `design_system/design.md` the design system: colours, text, spacing, controls, charts and widget rules. `design_system/generator/gen.py` turns it into the app's tokens and a style guide
- `docs/screenshots/refresh.sh` rebuilds the pictures in this README

## License

Copyright (c) 2026 Francisco Cardoso. All rights reserved. See [LICENSE](LICENSE). You are welcome to install and use the app, but the code may not be copied, modified or redistributed without permission.
