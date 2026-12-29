package app.nimbus

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Colours, text sizes and corners come from Tokens.kt, which is generated from design_system/design.md. */
class TokensGuardTest {
    private val raw = Regex("""0x[0-9A-Fa-f]{8}\b|\b\d+(\.\d+)?\.sp\b|RoundedCornerShape\(\d|\bColor\.(White|Black)\b""")
    private val approved = setOf("Tokens.kt", "WeatherIconPainter.kt", "WeatherPalette.kt", "TempPalette.kt")
    private val pending = setOf(
        "Alerts.kt",
        "AstroSheets.kt",
        "Common.kt",
        "DailyForecast.kt",
        "DetailSheet.kt",
        "DetailTiles.kt",
        "HourlyTimeline.kt",
        "LocationsScreen.kt",
        "OutlookWidget.kt",
        "PrecipGraph.kt",
        "SettingsScreen.kt",
        "WeatherPage.kt",
        "WeatherWidgets.kt",
    )

    private val found: Map<String, List<String>> = File("src/main/java").walk().filter { it.extension == "kt" }.associate { file ->
        file.name to file.readLines().withIndex().filter { raw.containsMatchIn(it.value) }.map { "${file.name}:${it.index + 1} ${it.value.trim()}" }
    }.filterValues { it.isNotEmpty() }

    @Test fun valuesComeFromTokens() =
        assertEquals("", found.filterKeys { it !in approved && it !in pending }.values.flatten().joinToString("\n"))

    @Test fun finishedFilesLeaveTheList() = assertEquals(emptySet<String>(), pending - found.keys)
}
