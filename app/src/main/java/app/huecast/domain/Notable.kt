package app.huecast.domain

/** How far a day's value is above normal: 0 = unremarkable, 3 = extreme. Inputs are metric (km/h, mm). */
object Notable {
    val WIND = listOf(30.0, 50.0, 75.0)
    val RAIN_AMOUNT = listOf(5.0, 15.0, 30.0)
    val RAIN_CHANCE = listOf(60.0, 80.0, 95.0)

    fun wind(kmh: Double) = level(kmh, WIND)
    fun rainAmount(mm: Double) = level(mm, RAIN_AMOUNT)
    fun rainChance(percent: Int) = level(percent.toDouble(), RAIN_CHANCE)

    private fun level(v: Double, from: List<Double>) = from.count { v >= it }
}
