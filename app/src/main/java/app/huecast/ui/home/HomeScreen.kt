package app.huecast.ui.home

import app.huecast.R
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.huecast.domain.HomeCard
import app.huecast.domain.Place
import app.huecast.ui.components.BlockCanvas
import app.huecast.ui.components.Cell
import app.huecast.ui.components.GAP
import app.huecast.ui.components.Sky
import app.huecast.ui.components.blockRow
import app.huecast.ui.components.boardColors
import app.huecast.ui.components.dp
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.Tokens
import kotlinx.coroutines.delay

@Composable
fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis() / 1000) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis() / 1000
        }
    }
    return now
}

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    pagerState: PagerState,
    onOpenLocations: () -> Unit,
    onOpenSettings: () -> Unit,
    onRequestPermission: () -> Unit,
    cardOrder: List<HomeCard>,
    tenDays: Boolean,
    onTenDays: (Boolean) -> Unit,
    onCardOrder: (List<HomeCard>) -> Unit,
    hiddenCards: Set<HomeCard>,
    dismissedAlerts: Set<String>,
    onDismissAlerts: (List<String>) -> Unit,
    onRestoreAlerts: (List<String>) -> Unit,
    hasUpdate: Boolean,
) {
    val saved by vm.saved.collectAsStateWithLifecycle()
    val current by vm.current.collectAsStateWithLifecycle()
    val pages by vm.pages.collectAsStateWithLifecycle()
    val now = rememberNow()
    val currentPlace = (current as? CurrentLocation.Found)?.place
    fun placeAt(i: Int): Place? = if (i == 0) currentPlace else saved.getOrNull(i - 1)

    val visible = placeAt(pagerState.currentPage)

    HomeScaffold(
        title = visible?.name ?: if (pagerState.currentPage == 0) "My location" else "",
        isCurrent = pagerState.currentPage == 0,
        pageCount = pagerState.pageCount,
        page = pagerState.currentPage,
        onLocations = onOpenLocations,
        onSettings = onOpenSettings,
        hasUpdate = hasUpdate,
    ) {
        val pagerLocked = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        androidx.compose.runtime.CompositionLocalProvider(app.huecast.ui.components.LocalPagerLock provides { pagerLocked.value = it }) {
        HorizontalPager(pagerState, Modifier.fillMaxSize(), userScrollEnabled = !pagerLocked.value, beyondViewportPageCount = 1, key = { i -> placeAt(i)?.id ?: "page-$i" }) { i ->
            val place = placeAt(i)
            if (i == 0 && place == null) {
                CurrentLocationPlaceholder(current, onRequestPermission, onOpenLocations, onRetry = { vm.refresh(null) })
            } else if (place != null) {
                LaunchedEffect(place.id, place.latitude, place.longitude) { vm.load(place) }
                val state = pages[place.id]
                val bundle = state?.bundle
                when {
                    bundle != null -> WeatherPage(
                        bundle = bundle.copy(place = place),
                        now = now,
                        refreshing = state.loading,
                        error = state.error,
                        onRefresh = { vm.refresh(place) },
                        cardOrder = cardOrder,
                        tenDays = tenDays,
                        onTenDays = onTenDays,
                        onCardOrder = onCardOrder,
                        hiddenCards = hiddenCards,
                        dismissedAlerts = dismissedAlerts,
                        onDismissAlerts = onDismissAlerts,
                        onRestoreAlerts = onRestoreAlerts,
                    )
                    state?.error != null -> Message(
                        title = "No forecast",
                        body = state.error,
                        action = "Try again",
                        onAction = { vm.load(place, force = true) },
                    )
                    else -> Loading()
                }
            }
        }
        }
    }
}

/** Background plus the top bar; the pager (or a preview page) goes in [content]. */
@Composable
fun HomeScaffold(
    title: String,
    isCurrent: Boolean,
    pageCount: Int,
    page: Int,
    onLocations: () -> Unit,
    onSettings: () -> Unit,
    hasUpdate: Boolean = false,
    content: @Composable () -> Unit,
) {
    val c = Huecast.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(c.background),
    ) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            TopBar(title, isCurrent, pageCount, page, onLocations, onSettings, hasUpdate)
            content()
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    isCurrent: Boolean,
    pageCount: Int,
    page: Int,
    onLocations: () -> Unit,
    onSettings: () -> Unit,
    hasUpdate: Boolean,
) {
    val c = Huecast.colors
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onLocations) {
            Icon(painterResource(R.drawable.ic_menu), contentDescription = "Locations", tint = c.text)
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    Icon(painterResource(R.drawable.ic_near_me), contentDescription = "Current location", tint = c.text, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                }
                Text(title, style = MaterialTheme.typography.titleMedium, color = c.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (pageCount > 1) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(pageCount) { i ->
                        Box(
                            Modifier.size(if (i == page) 6.dp else 5.dp).clip(CircleShape)
                                .background(if (i == page) c.text else c.textSecondary.copy(alpha = 0.6f)),
                        )
                    }
                }
            }
        }
        IconButton(onClick = onSettings) {
            Box {
                Icon(painterResource(R.drawable.ic_settings), contentDescription = if (hasUpdate) "Settings, update available" else "Settings", tint = c.text)
                if (hasUpdate) Box(
                    Modifier.align(Alignment.TopEnd).offset(Tokens.Space.xs, -Tokens.Space.xs).size(Tokens.Space.md)
                        .background(c.background, CircleShape).padding(Tokens.Space.xxs).background(c.sun, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun CurrentLocationPlaceholder(
    state: CurrentLocation,
    onRequestPermission: () -> Unit,
    onOpenLocations: () -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        CurrentLocation.NoPermission -> Message(
            title = "Weather where you are",
            body = "Allow location access to see the forecast for your current location. You can also add any city by hand.",
            action = "Allow location",
            onAction = onRequestPermission,
            secondary = "Search for a city",
            onSecondary = onOpenLocations,
        )
        CurrentLocation.Unavailable -> Message(
            title = "Can't find your location",
            body = "Make sure location is turned on, then try again.",
            action = "Try again",
            onAction = onRetry,
            secondary = "Search for a city",
            onSecondary = onOpenLocations,
        )
        else -> Loading()
    }
}

@Composable
fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SampleBlocks()
            Spacer(Modifier.height(12.dp))
            Text("Loading forecast…", style = MaterialTheme.typography.bodyMedium, color = Huecast.colors.textSecondary)
        }
    }
}

@Composable
fun Message(
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
) {
    val c = Huecast.colors
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SampleBlocks()
            Spacer(Modifier.height(20.dp))
            Text(title, style = MaterialTheme.typography.headlineMedium, color = c.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = c.textSecondary, textAlign = TextAlign.Center)
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onAction,
                colors = ButtonDefaults.buttonColors(containerColor = c.text, contentColor = c.background),
            ) { Text(action, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) }
            if (secondary != null) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onSecondary) {
                    Text(secondary, style = MaterialTheme.typography.labelLarge, color = c.textSecondary)
                }
            }
        }
    }
}

/** A clear, a partly cloudy and a rainy hour, where there is no weather to show yet. */
@Composable
private fun SampleBlocks() {
    val axis = dp(HuecastType.body)
    val high = blockRow(axis)
    val each = high * 1.9f
    BlockCanvas(Modifier.size((each * 3 + GAP * 2).dp, high.dp), boardColors(Huecast.colors.background), axis) {
        listOf(Sky.Clear to 0, Sky.Partly to 0, Sky.Overcast to 65).forEachIndexed { i, (sky, chance) ->
            weatherBlock(Cell("", sky, true, chance, if (chance > 0) 2.5 else 0.0, 0.0, 0, 0.0, null), i * (each + GAP), 0f, each, high)
        }
    }
}
