package app.huecast

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Colours, text sizes and corners come from Tokens.kt, which is generated from design_system/design.md. */
class TokensGuardTest {
    private val raw = Regex("""0x[0-9A-Fa-f]{8}\b|\b\d+(\.\d+)?\.sp\b|RoundedCornerShape\(\d|\bColor\.(White|Black)\b""")
    private val approved = setOf("Tokens.kt", "WeatherIconPainter.kt", "WeatherPalette.kt", "TempPalette.kt")

    @Test fun valuesComeFromTokens() = assertEquals(
        "",
        File("src/main/java").walk().filter { it.extension == "kt" && it.name !in approved }.flatMap { file ->
            file.readLines().withIndex().filter { raw.containsMatchIn(it.value) }.map { "${file.name}:${it.index + 1} ${it.value.trim()}" }
        }.joinToString("\n"),
    )
}
