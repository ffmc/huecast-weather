package app.huecast.ui.locations

import app.huecast.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.huecast.domain.Place
import app.huecast.domain.WeatherBundle
import app.huecast.domain.forecastDays
import app.huecast.ui.components.CardShape
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.components.ReorderList
import app.huecast.ui.components.SectionLabel
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import app.huecast.ui.components.BlockCanvas
import app.huecast.ui.components.Cell
import app.huecast.ui.components.blockRow
import app.huecast.ui.components.boardColors
import app.huecast.ui.components.dp
import app.huecast.ui.components.sky
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.Tokens

private val ROW_HEIGHT = 72.dp

@Composable
fun LocationsScreen(
    vm: LocationsViewModel,
    onBack: () -> Unit,
    /** Index in the home pager: 0 is the current location, saved cities follow. */
    onOpenPage: (Int) -> Unit,
) {
    val c = Huecast.colors
    val search by vm.search.collectAsStateWithLifecycle()
    val saved by vm.saved.collectAsStateWithLifecycle()
    val last by vm.lastLocation.collectAsStateWithLifecycle()
    val previews by vm.previews.collectAsStateWithLifecycle()

    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .imePadding(),
    ) {
        Row(Modifier.fillMaxWidth().padding(Tokens.Space.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back", tint = c.text) }
            Text("Locations", style = HuecastType.title, color = c.text)
        }
        SearchField(search.query, vm::onQuery, search.searching, Modifier.padding(horizontal = Tokens.Space.lg))
        Spacer(Modifier.height(Tokens.Space.md))

        if (search.query.trim().length >= 2) {
            SearchResults(search, saved, onPick = { place ->
                val existing = saved.indexOfFirst { it.id == place.id }
                if (existing >= 0) onOpenPage(existing + 1) else {
                    vm.add(place)
                    onOpenPage(saved.size + 1)
                }
            })
        } else {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Tokens.Space.lg).navigationBarsPadding(),
            ) {
                PlaceRow(
                    title = "My location",
                    subtitle = last?.name ?: "Uses your device location",
                    bundle = last?.let { previews[it.id] },
                    numberWidth = temperatureWidth(previews),
                    leading = { Icon(painterResource(R.drawable.ic_pin), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconSm)) },
                    onClick = { onOpenPage(0) },
                )
                Spacer(Modifier.height(Tokens.Space.xxl))
                if (saved.isEmpty()) {
                    Text(
                        "Search for a city above to save it here. Swipe between saved cities on the main screen.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.textSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionLabel("Saved", Modifier.weight(1f))
                        Text("Drag to reorder · swipe to remove", style = HuecastType.small, color = c.textSecondary)
                    }
                    Spacer(Modifier.height(Tokens.Space.sm))
                    ReorderableSaved(
                        saved = saved,
                        previews = previews,
                        onOpen = { i -> onOpenPage(i + 1) },
                        onRemove = vm::remove,
                        onReorder = vm::persistOrder,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, searching: Boolean, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = Tokens.Size.hit)
            .clip(CardShape)
            .background(c.surface)
            .border(1.dp, c.border, CardShape)
            .padding(start = Tokens.Space.lg, end = Tokens.Space.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
        Spacer(Modifier.width(Tokens.Space.md))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search for a city", style = MaterialTheme.typography.bodyLarge, color = c.textSecondary)
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
                cursorBrush = SolidColor(c.text),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (searching) {
            Box(Modifier.size(Tokens.Size.hit), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(Tokens.Size.iconMd), strokeWidth = 2.dp, color = c.textSecondary)
            }
        } else if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }) {
                Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear", tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
            }
        }
    }
}

@Composable
private fun SearchResults(state: SearchState, saved: List<Place>, onPick: (Place) -> Unit) {
    val c = Huecast.colors
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        when {
            state.error -> Hint("Couldn't search right now. Check your connection.")
            state.results.isEmpty() && !state.searching -> Hint("No places found for “${state.query}”.")
        }
        state.results.forEach { place ->
            val isSaved = saved.any { it.id == place.id }
            Row(
                Modifier.fillMaxWidth().clickable { onPick(place) }.padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(flag(place.countryCode), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    Text(place.name, style = MaterialTheme.typography.titleMedium, color = c.text)
                    Text(
                        listOfNotNull(place.region, place.country).distinct().joinToString(", "),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (isSaved) Text("Saved", style = MaterialTheme.typography.labelMedium, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = Huecast.colors.textSecondary, modifier = Modifier.padding(20.dp))
}

private fun flag(cc: String?): String {
    if (cc == null || cc.length != 2) return "🌐"
    val base = 0x1F1E6 - 'A'.code
    return String(Character.toChars(base + cc[0].uppercaseChar().code)) + String(Character.toChars(base + cc[1].uppercaseChar().code))
}

/** Saved cities, dragged by the handle to reorder and swiped to remove. */
@Composable
internal fun ReorderableSaved(
    saved: List<Place>,
    previews: Map<String, WeatherBundle>,
    onOpen: (Int) -> Unit,
    onRemove: (Place) -> Unit,
    onReorder: (List<Place>) -> Unit,
) {
    val numberWidth = temperatureWidth(previews)
    ReorderList(saved, key = { it.id }, name = { it.name }, onReorder = onReorder, spacing = Tokens.Space.sm) { place, handle ->
        DismissibleRow(place, onRemove) {
            PlaceRow(
                title = place.name,
                subtitle = listOfNotNull(place.region, place.country).distinct().joinToString(", "),
                bundle = previews[place.id],
                numberWidth = numberWidth,
                onClick = { onOpen(saved.indexOf(place)) },
                handle = handle,
            )
        }
    }
}

@Composable
private fun DismissibleRow(place: Place, onRemove: (Place) -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove(place); true
            } else false
        },
    )
    LaunchedEffect(place.id) { state.snapTo(SwipeToDismissBoxValue.Settled) }
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            // Only while swiping, or the red shows around the row's rounded corners.
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier.fillMaxSize().clip(CardShape).background(Huecast.colors.danger).padding(end = Tokens.Space.xxl),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(painterResource(R.drawable.ic_delete), contentDescription = "Remove", tint = Huecast.colors.onDanger)
                }
            }
        },
    ) { content() }
}

/** The width of the widest temperature, so the weather blocks of all rows line up. */
@Composable
private fun temperatureWidth(previews: Map<String, WeatherBundle>): Dp {
    val measurer = rememberTextMeasurer()
    val u = LocalFormats.current.units
    val style = MaterialTheme.typography.headlineMedium
    val widest = previews.values.maxOfOrNull { measurer.measure(u.temp(it.current.temperature), style).size.width } ?: 0
    return with(LocalDensity.current) { widest.toDp() }
}

@Composable
private fun PlaceRow(
    title: String,
    subtitle: String,
    bundle: WeatherBundle?,
    numberWidth: Dp,
    onClick: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
    handle: Modifier? = null,
) {
    val c = Huecast.colors
    val u = LocalFormats.current.units
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clip(CardShape)
            .background(c.surface)
            .border(1.dp, c.border, CardShape)
            .clickable(onClick = onClick)
            .padding(start = if (handle == null) Tokens.Space.lg else Tokens.Space.xs, end = Tokens.Space.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (handle != null) {
            Box(handle.size(Tokens.Size.hit), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_grip), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
            }
            Spacer(Modifier.width(Tokens.Space.xs))
        }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(6.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                bundle?.let {
                    val today = forecastDays(it, it.fetchedAt).firstOrNull()?.point
                    "${it.current.condition.label} · H ${u.temp(today?.tempMax ?: it.current.temperature)} L ${u.temp(today?.tempMin ?: it.current.temperature)}"
                }
                    ?: subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (bundle != null) {
            val now = bundle.current
            val colors = boardColors(c.surface)
            val axis = dp(HuecastType.small)
            val high = blockRow(axis)
            val block = high * 1.9f
            BlockCanvas(Modifier.size(block.dp, high.dp), colors, axis) { w ->
                weatherBlock(Cell("", sky(now.condition, null), now.isDay, 0, now.precipitation, 0.0, 0, 0.0, null, snow = now.condition.isSnow), 0f, 0f, w, high)
            }
            Spacer(Modifier.width(8.dp))
            Text(u.temp(now.temperature), Modifier.widthIn(min = numberWidth), textAlign = TextAlign.End, style = MaterialTheme.typography.headlineMedium, color = Color(colors.temperatureText(now.temperature, large = true)))
        }
    }
}
