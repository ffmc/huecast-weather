package app.huecast.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.huecast.R
import app.huecast.domain.Hazard
import app.huecast.domain.HomeCard
import app.huecast.domain.Notable
import app.huecast.domain.Summary
import app.huecast.domain.WeatherBundle
import app.huecast.domain.warningDays
import app.huecast.domain.warningTimelines
import app.huecast.ui.components.AlertsSheet
import app.huecast.ui.components.DaySign
import app.huecast.ui.components.MoreDaysSign
import app.huecast.ui.components.DailyCard
import app.huecast.ui.components.DetailSheet
import app.huecast.ui.components.DetailTile
import app.huecast.ui.components.HourlyCard
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.components.NextHourCard
import app.huecast.ui.components.Sign
import app.huecast.ui.components.hasSheet
import app.huecast.ui.components.hasTile
import app.huecast.ui.icons.WeatherIcon
import app.huecast.ui.theme.LocalTempPalette
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import app.huecast.ui.theme.WeatherPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The scrolling forecast for one place. Stateless apart from scroll and sheet state. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WeatherPage(
    bundle: WeatherBundle,
    now: Long,
    refreshing: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    cardOrder: List<HomeCard> = HomeCard.default,
    tenDays: Boolean = false,
    onTenDays: (Boolean) -> Unit = {},
    onCardOrder: (List<HomeCard>) -> Unit = {},
    hiddenCards: Set<HomeCard> = emptySet(),
    dismissedAlerts: Set<String> = emptySet(),
    onDismissAlerts: (List<String>) -> Unit = {},
    onRestoreAlerts: (List<String>) -> Unit = {},
) {
    val f = LocalFormats.current
    val time = remember(bundle.utcOffsetSeconds, f.is24h) { f.time(bundle) }
    val listState = rememberLazyGridState()
    var openHazard by rememberSaveable(bundle.place.id) { mutableStateOf<Hazard?>(null) }
    val warnings = remember(bundle.alerts, now, time) { warningDays(bundle.alerts, now, time) }
    var openTile by rememberSaveable(bundle.place.id) { mutableStateOf<HomeCard?>(null) }
    var suppressClick by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val headerAlpha by remember {
        derivedStateOf {
            val header = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "header" }
            if (header == null) 0f else (1f + header.offset.y.toFloat() / header.size.height).coerceIn(0f, 1f)
        }
    }
    val c = Huecast.colors

    val haptics = LocalHapticFeedback.current
    var order by remember(cardOrder) { mutableStateOf(cardOrder) }
    var dragging by remember { mutableStateOf<HomeCard?>(null) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    var fingerDelta by remember { mutableStateOf(Offset.Zero) }
    var awaitingLayout by remember { mutableStateOf(false) }
    LaunchedEffect(dragging) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } }.collect { awaitingLayout = false }
    }

    fun layoutTop(card: HomeCard): Offset? =
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == cardKey(card) }?.offset?.let { Offset(it.x.toFloat(), it.y.toFloat()) }

    fun startDrag(card: HomeCard) {
        dragStart = layoutTop(card) ?: return
        fingerDelta = Offset.Zero
        dragging = card
        suppressClick = true
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // Swap with the card the dragged card's centre has moved over; wait for the new layout before swapping again.
    fun drag(delta: Offset) {
        fingerDelta += delta
        val card = dragging ?: return
        if (awaitingLayout) return
        val items = listState.layoutInfo.visibleItemsInfo
        val cur = items.firstOrNull { it.key == cardKey(card) } ?: return
        val centre = dragStart + fingerDelta + Offset(cur.size.width / 2f, cur.size.height / 2f)
        val target = items.firstOrNull {
            it.key != cur.key && it.key.toString().startsWith("card-") &&
                centre.x >= it.offset.x && centre.x <= it.offset.x + it.size.width &&
                centre.y >= it.offset.y && centre.y <= it.offset.y + it.size.height
        } ?: return
        val to = HomeCard.valueOf(target.key.toString().removePrefix("card-"))
        order = order.toMutableList().apply { add(indexOf(to), removeAt(indexOf(card))) }
        awaitingLayout = true
    }

    fun endDrag() {
        dragging = null
        scope.launch { delay(400); suppressClick = false }
        if (order != cardOrder) onCardOrder(order)
    }

    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (LocalDensity.current.fontScale > PAIRED_TILES_MAX_FONT) 1 else 2),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = Tokens.Space.lg, end = Tokens.Space.lg, bottom = Tokens.Space.xxl),
            verticalArrangement = Arrangement.spacedBy(Tokens.Space.md),
            horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Header(bundle, now, Modifier.graphicsLayer { alpha = headerAlpha; translationY = (1 - headerAlpha) * 60f })
            }
            if (error != null) {
                item(key = "error", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        "$error Showing the forecast from ${time.clock(bundle.fetchedAt)}.",
                        style = HuecastType.small,
                        color = c.textSecondary,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    )
                }
            }
            val nextHourKey = "nexthour:${bundle.place.id}:${now / 10800}"
            val closedNextHour = HomeCard.NextHour !in hiddenCards && nextHourKey in dismissedAlerts && Summary.hasNextHourPrecip(bundle, now)
            if (warnings.isNotEmpty() || closedNextHour) {
                item(key = "signs", span = { GridItemSpan(maxLineSpan) }) {
                    FlowRow(Modifier.padding(horizontal = 4.dp), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
                        warnings.take(MAX_DAY_SIGNS).forEach { DaySign(it, now, time) { openHazard = it.hazards.first().hazard } }
                        if (warnings.size > MAX_DAY_SIGNS) MoreDaysSign(warnings.drop(MAX_DAY_SIGNS).sumOf { it.days }) { openHazard = warnings[MAX_DAY_SIGNS].hazards.first().hazard }
                        if (closedNextHour) {
                            val label = Summary.nextHourShort(bundle, now)
                            Sign(painterResource(R.drawable.ic_rain), label, c.rain, c.surface, label, onClick = { onRestoreAlerts(listOf(nextHourKey)) })
                        }
                    }
                }
            }
            order.forEach { card ->
                if (card in hiddenCards) return@forEach
                if (card == HomeCard.NextHour && !Summary.hasNextHourPrecip(bundle, now)) return@forEach
                if (card == HomeCard.NextHour && nextHourKey in dismissedAlerts) return@forEach
                if (!hasTile(card, bundle)) return@forEach
                item(key = cardKey(card), span = { GridItemSpan(if (card.full) maxLineSpan else 1) }) {
                    val active = dragging == card
                    Box(
                        Modifier
                            .testTag(cardKey(card))
                            .clickable(enabled = hasSheet(card, bundle, now)) { if (!suppressClick) openTile = card }
                            .pointerInput(card) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { startDrag(card) },
                                    onDrag = { change, amount -> change.consume(); drag(amount) },
                                    onDragEnd = { endDrag() },
                                    onDragCancel = { endDrag() },
                                )
                            }
                            .then(
                                if (active) {
                                    Modifier.zIndex(1f).graphicsLayer {
                                        val pos = layoutTop(card) ?: dragStart
                                        translationX = dragStart.x + fingerDelta.x - pos.x
                                        translationY = dragStart.y + fingerDelta.y - pos.y
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                    }
                                } else Modifier.animateItem(),
                            ),
                    ) {
                        when (card) {
                            HomeCard.NextHour -> NextHourCard(bundle, now, onDismiss = { onDismissAlerts(listOf(nextHourKey)) })
                            HomeCard.Hourly -> HourlyCard(bundle, now)
                            HomeCard.Daily -> DailyCard(bundle, now, tenDays, onTenDays)
                            else -> DetailTile(card, bundle, now, Modifier.fillMaxWidth())
                        }
                        if (hasSheet(card, bundle, now)) {
                            Icon(
                                Icons.Filled.KeyboardArrowRight, contentDescription = null, tint = c.textSecondary,
                                modifier = Modifier.align(Alignment.TopEnd).padding(top = Tokens.Space.md, end = Tokens.Space.md).size(Tokens.Size.iconMd),
                            )
                        }
                    }
                }
            }
            item(key = "footer", span = { GridItemSpan(maxLineSpan) }) { Footer(bundle, time.clock(bundle.fetchedAt)) }
        }
    }

    openTile?.let { DetailSheet(it, bundle, now, onDismiss = { openTile = null }) }
    LaunchedEffect(warnings.isEmpty()) { if (warnings.isEmpty()) openHazard = null }
    openHazard?.let { if (warnings.isNotEmpty()) AlertsSheet(warningTimelines(bundle.alerts, now), it, time, now, onDismiss = { openHazard = null }) }
}

private const val MAX_DAY_SIGNS = 3

/** Above this font size half a row is too narrow for a tile's value and unit. */
private const val PAIRED_TILES_MAX_FONT = 1.5f

private fun cardKey(card: HomeCard) = "card-${card.name}"

@Composable
private fun Header(bundle: WeatherBundle, now: Long, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    val u = LocalFormats.current.units
    val cur = bundle.current
    val today = bundle.daily.firstOrNull()
    Column(modifier.fillMaxWidth().padding(start = Tokens.Space.sm, end = Tokens.Space.xs, top = Tokens.Space.md, bottom = Tokens.Space.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(u.temp(cur.temperature), style = HuecastType.hero, color = c.text)
                Text("Feels like ${u.temp(cur.feelsLike)}", style = HuecastType.bodyLg, color = c.textSecondary)
            }
            WeatherIcon(cur.condition, cur.isDay, Modifier.size(116.dp))
        }
        Spacer(Modifier.height(Tokens.Space.md))
        // When precipitation is coming, the next-hour card carries the sentence; the header names the sky.
        val headline = if (Summary.hasNextHourPrecip(bundle, now)) "${cur.condition.label}." else Summary.nextHour(bundle, now)
        Text(headline, style = HuecastType.title, color = c.text)
        bundle.yesterdayTemp?.let {
            Spacer(Modifier.height(Tokens.Space.xs))
            Text(u.sinceYesterday(cur.temperature, it), style = HuecastType.bodyLg, color = c.textSecondary)
        }
        if (today != null) {
            Spacer(Modifier.height(Tokens.Space.xl))
            val rain = WeatherPalette.rainSteps(c.textSecondary)
            val wind = WeatherPalette.windSteps(c.textSecondary)
            val palette = LocalTempPalette.current
            val (precipValue, precipUnit) = u.precip(today.precipSum).split(' ').let { it[0] to it.getOrElse(1) { "" } }
            Column(verticalArrangement = Arrangement.spacedBy(Tokens.Space.lg)) {
                Row(Modifier.fillMaxWidth()) {
                    TodayStat(R.drawable.ic_high, "High", u.temp(today.tempMax), null, WeatherPalette.temperature(today.tempMax, palette), Modifier.weight(1f))
                    TodayStat(R.drawable.ic_low, "Low", u.temp(today.tempMin), null, WeatherPalette.temperature(today.tempMin, palette), Modifier.weight(1f))
                    TodayStat(R.drawable.ic_humidity, "Humidity", "${cur.humidity}%", null, c.textSecondary, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth()) {
                    TodayStat(R.drawable.ic_rain, "Chance of rain", "${today.precipProbability}%", null, rain[Notable.rainChance(today.precipProbability)], Modifier.weight(1f))
                    TodayStat(R.drawable.ic_precip, "Precipitation", precipValue, precipUnit, rain[Notable.rainAmount(today.precipSum)], Modifier.weight(1f))
                    TodayStat(R.drawable.ic_wind, "Wind", "${u.windValue(today.windMax)}", u.windUnit, wind[Notable.wind(today.windMax)], Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TodayStat(icon: Int, label: String, value: String, unit: String?, tint: Color, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), contentDescription = label, tint = tint, modifier = Modifier.size(Tokens.Size.iconMd))
        Spacer(Modifier.width(Tokens.Space.sm))
        Text(
            buildAnnotatedString {
                append(value)
                if (unit != null) withStyle(SpanStyle(fontSize = HuecastType.small.fontSize, color = c.textSecondary)) { append(" $unit") }
            },
            style = HuecastType.heading,
            color = c.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun Footer(bundle: WeatherBundle, updated: String) {
    val c = Huecast.colors
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Updated $updated", style = HuecastType.small, color = c.textSecondary)
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                append("Weather data by Open-Meteo.com")
                if (bundle.alertsSupported) {
                    append(if (bundle.place.countryCode == "US") " · Alerts by NWS" else " · Alerts by MeteoAlarm")
                }
            },
            style = HuecastType.small,
            color = c.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (!bundle.alertsSupported) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Severe weather alerts aren't available for this region.",
                style = HuecastType.small,
                color = c.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}
