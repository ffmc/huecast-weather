package app.nimbus

import app.nimbus.domain.Hazard
import app.nimbus.domain.Severity
import app.nimbus.domain.WarningPill
import app.nimbus.domain.WeatherAlert
import app.nimbus.domain.hazardOf
import app.nimbus.domain.hazardOfType
import app.nimbus.domain.warningPills
import org.junit.Assert.assertEquals
import org.junit.Test

class HazardTest {
    private fun check(hazard: Hazard, vararg events: String) =
        events.forEach { assertEquals(it, hazard, hazardOf(it)) }

    @Test fun meteoAlarmNames() {
        check(Hazard.Rain, "Yellow Rain Warning", "Aviso Amarelo Precipitação", "AVISO AMARELO PRECIPITAÇÃO", "Aviso Amarelo Chuva")
        check(Hazard.Flood, "Yellow Flood Warning", "Orange Rain-Flood Warning", "Yellow Flooding Warning")
        check(Hazard.Coast, "Orange Coastal Event Warning", "Aviso Laranja Agitação Marítima", "Yellow coastalevent Warning")
        check(Hazard.Wind, "Yellow Wind Warning", "Aviso Vermelho Vento")
        check(Hazard.Snow, "Yellow Snow Warning", "Aviso Amarelo Neve", "Yellow Snow-Ice Warning", "Orange Avalanches Warning", "Avalanche Warning")
        check(Hazard.Storm, "Yellow Thunderstorm Warning", "Orange Thunderstorms Warning", "Aviso Amarelo Trovoada")
        check(Hazard.Fog, "Yellow Fog Warning", "Aviso Amarelo Nevoeiro")
        check(Hazard.Heat, "Orange High-Temperature Warning", "Yellow high temperature warning", "Aviso Amarelo Tempo Quente")
        check(Hazard.Cold, "Yellow Low-Temperature Warning", "Yellow low temperature warning", "Aviso Amarelo Tempo Frio")
        check(Hazard.Fire, "Red Forest-Fire Warning", "Yellow Forest Fire Warning", "Yellow forestfire Warning")
        check(Hazard.Ice, "Yellow Ice Warning")
    }

    @Test fun nwsNames() {
        check(Hazard.Snow, "Winter Storm Watch", "Winter Weather Advisory", "Blizzard Warning", "Lake Effect Snow Warning")
        check(Hazard.Ice, "Ice Storm Warning", "Freezing Rain Advisory", "Freezing Spray Advisory")
        check(Hazard.Storm, "Severe Thunderstorm Warning", "Tornado Warning", "Hurricane Warning", "Tropical Storm Watch", "Typhoon Warning")
        check(Hazard.Flood, "Flash Flood Watch", "Flood Warning")
        check(Hazard.Coast, "Coastal Flood Advisory", "Lakeshore Flood Warning", "High Surf Advisory", "Rip Current Statement", "Storm Surge Warning", "Tsunami Warning", "Beach Hazards Statement")
        check(Hazard.Cold, "Wind Chill Warning", "Extreme Cold Watch", "Freeze Warning", "Frost Advisory")
        check(Hazard.Heat, "Excessive Heat Warning", "Heat Advisory")
        check(Hazard.Fog, "Dense Fog Advisory", "Freezing Fog Advisory")
        check(Hazard.Fire, "Red Flag Warning", "Fire Weather Watch")
        check(Hazard.Air, "Air Quality Alert", "Dust Storm Warning", "Blowing Dust Advisory", "Dense Smoke Advisory", "Air Stagnation Advisory", "Ashfall Warning")
        check(Hazard.Wind, "Gale Warning", "High Wind Warning", "Wind Advisory")
        check(Hazard.Other, "Special Weather Statement", "Small Craft Advisory")
    }

    @Test fun partsOfWordsDoNotMatch() = check(
        Hazard.Other,
        "Public notice", "Terrain advisory", "Police advice", "Window of concern",
        "Scolding", "Wheat harvest", "Evento especial", "Weather warning", "",
    )

    @Test fun otherIsLabelledWarning() = assertEquals("Warning", Hazard.Other.label)

    private fun alert(event: String, severity: Severity = Severity.Moderate, onset: Long? = null, expires: Long? = null) =
        WeatherAlert(id = event, event = event, severity = severity, onset = onset, expires = expires, source = "test")

    private fun hazards(vararg alerts: WeatherAlert) = warningPills(alerts.toList(), NOW).map { it.hazard }

    @Test fun noAlerts() = assertEquals(emptyList<WarningPill>(), warningPills(emptyList(), NOW))

    @Test fun onePillPerHazardWithTheMostSeriousSeverity() = assertEquals(
        listOf(WarningPill(Hazard.Coast, Severity.Extreme), WarningPill(Hazard.Wind, Severity.Moderate)),
        warningPills(
            listOf(
                alert("Yellow Coastal Event Warning", Severity.Moderate),
                alert("Yellow Wind Warning"),
                alert("Aviso Vermelho Agitação Marítima", Severity.Extreme),
                alert("High Surf Advisory", Severity.Unknown),
            ),
            NOW,
        ),
    )

    @Test fun mostSeriousFirstAndUnknownLast() = assertEquals(
        listOf(Hazard.Fog, Hazard.Wind, Hazard.Rain, Hazard.Snow, Hazard.Heat),
        hazards(
            alert("Heat", Severity.Unknown), alert("Snow", Severity.Minor), alert("Rain", Severity.Moderate),
            alert("Wind", Severity.Severe), alert("Fog", Severity.Extreme, onset = NOW + 9000),
        ),
    )

    @Test fun inEffectBeforeNotStarted() = assertEquals(
        listOf(Hazard.Fog, Hazard.Wind, Hazard.Rain),
        hazards(alert("Rain", onset = NOW + 1), alert("Wind", onset = NOW), alert("Fog")),
    )

    @Test fun earliestOnsetFirst() {
        assertEquals(listOf(Hazard.Wind, Hazard.Rain), hazards(alert("Rain", onset = NOW + 200), alert("Wind", onset = NOW + 100)))
        assertEquals(listOf(Hazard.Wind, Hazard.Rain), hazards(alert("Rain", onset = NOW - 100), alert("Wind", onset = NOW - 200)))
        assertEquals(listOf(Hazard.Wind, Hazard.Rain), hazards(alert("Rain", onset = NOW - 100), alert("Wind")))
    }

    @Test fun tiesKeepInputOrder() {
        assertEquals(listOf(Hazard.Rain, Hazard.Wind), hazards(alert("Rain", onset = NOW), alert("Wind", onset = NOW)))
        assertEquals(listOf(Hazard.Wind, Hazard.Rain), hazards(alert("Wind"), alert("Rain")))
    }

    @Test fun onlyTheMostSeriousAlertsDecideTiming() {
        assertEquals(
            listOf(Hazard.Wind, Hazard.Rain),
            hazards(
                alert("Yellow Rain", Severity.Moderate), alert("Red Rain", Severity.Extreme, onset = NOW + 100),
                alert("Red Wind", Severity.Extreme, onset = NOW),
            ),
        )
        assertEquals(
            listOf(Hazard.Wind, Hazard.Rain),
            hazards(
                alert("Yellow Rain", Severity.Moderate, onset = NOW + 10), alert("Red Rain", Severity.Extreme, onset = NOW + 200),
                alert("Red Wind", Severity.Extreme, onset = NOW + 100),
            ),
        )
    }

    @Test fun expiredAlertsLeave() =
        assertEquals(emptyList<Hazard>(), hazards(alert("Rain", onset = NOW - 200, expires = NOW - 100)))

    private companion object {
        const val NOW = 1_000_000L
    }

    @Test fun officialTypeWinsOverTheName() {
        assertEquals(listOf(Hazard.Storm, Hazard.Wind, null), listOf("3; Thunderstorm", "1; Wind", "99; x").map { hazardOfType(it, "Orange Warning") })
        assertEquals(listOf(Hazard.Snow, Hazard.Ice), listOf("Snow warning", "Moderate icing warning").map { hazardOfType("2; snow-ice", it) })
        val rain = alert("Storm").copy(hazard = Hazard.Rain)
        assertEquals(listOf(Hazard.Rain), hazards(rain))
    }

    @Test fun joinedWordForms() {
        assertEquals(listOf(Hazard.Rain, Hazard.Snow, Hazard.Heat), listOf("Heavy Rainfall Warning", "Heavy Snowfall", "Heatwave").map(::hazardOf))
    }
}
