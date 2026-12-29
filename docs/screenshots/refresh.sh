#!/bin/sh
# Rebuilds the README pictures. First run:
#   ./gradlew recordRoborazziDebug --tests '*GalleryTest' --tests '*.ScreenshotTest'
# Needs ImageMagick.
set -e
cd "$(dirname "$0")"
src=../../app/screenshots

# picture <source> <name> <width> <corner radius>
picture() {
  magick "$src/$1.png" -resize "$3x" -depth 8 \
    \( +clone -alpha extract -fill black -colorize 100 -fill white \
       -draw "roundrectangle 0,0 %[fx:w-1],%[fx:h-1] $4,$4" \) \
    -alpha off -compose CopyOpacity -composite -strip -define png:compression-level=9 "$2.png"
}

for n in home_rain_dark home_rain_light home_sun_light home_evening_dark sheet_precipitation sheet_sun sheet_airquality; do
  picture "gallery/$n" "$n" 600 44
done
for n in settings_dark settings_light settings_theme_sheet_dark settings_home_cards_dark; do picture "$n" "$n" 600 44; done
for n in daily_list daily_lines; do picture "gallery/$n" "$n" 900 40; done
for n in hourly_sizes daily_sizes glance_sizes; do picture "gallery/$n" "$n" 1760 48; done
for n in hourly_sky hourly_dark hourly_light glance_warning glance_heat glance_calm; do picture "gallery/$n" "$n" 720 36; done
