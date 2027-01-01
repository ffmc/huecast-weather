package app.huecast

import app.huecast.ui.theme.Huecast
import app.huecast.ui.settings.WelcomePage
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.huecast.data.ThemeMode
import app.huecast.domain.UnitFormatter
import app.huecast.ui.components.Formats
import app.huecast.ui.components.LocalFormats
import app.huecast.ui.home.HomeScreen
import app.huecast.ui.home.HomeViewModel
import app.huecast.ui.locations.LocationsScreen
import app.huecast.ui.locations.LocationsViewModel
import app.huecast.ui.settings.SettingsScreen
import app.huecast.ui.settings.UpdateActions
import app.huecast.ui.theme.LocalColorSet
import app.huecast.ui.theme.HuecastTheme
import app.huecast.ui.theme.Tokens
import app.huecast.widget.WidgetScheduler
import app.huecast.widget.WidgetUpdater
import kotlinx.coroutines.launch

private enum class Screen { Home, Locations, Settings }

class MainActivity : ComponentActivity() {
    private val home: HomeViewModel by viewModels()
    private val locations: LocationsViewModel by viewModels()
    private var canNotify by mutableStateOf(false)
    private val updateActions by lazy {
        val updates = graph.updates
        UpdateActions(updates::checkNow, updates::download, updates::cancel, { updates.install(this) }, { updates.openPermission(this) }, { updates.openPage(this) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        home.onPermission(graph.location.hasPermission())

        val newInstall = packageManager.getPackageInfo(packageName, 0).run { firstInstallTime == lastUpdateTime }

        setContent {
            val settings by home.settings.collectAsStateWithLifecycle()
            val update by graph.updates.state.collectAsStateWithLifecycle()
            val updateCheck by graph.updates.checked.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings.theme) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
                else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val context = LocalContext.current
            val formats = remember(settings.units) {
                Formats(UnitFormatter(settings.units), DateFormat.is24HourFormat(context))
            }

            HuecastTheme(dark) {
                CompositionLocalProvider(LocalFormats provides formats, LocalColorSet provides settings.colorSet) {
                    var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                    val saved by home.saved.collectAsStateWithLifecycle()
                    val pager = rememberPagerState { 1 + saved.size }
                    val scope = rememberCoroutineScope()

                    val locationPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestMultiplePermissions(),
                    ) { result ->
                        home.onPermission(result.values.any { it })
                    }
                    val notificationPermission = rememberLauncherForActivityResult(
                        ActivityResultContracts.RequestPermission(),
                    ) { granted ->
                        canNotify = granted
                        scope.launch { graph.settings.setAlertNotifications(granted) }
                    }

                    // Null until the store has been read.
                    var welcome by rememberSaveable { mutableStateOf(if (newInstall) null else false) }
                    LaunchedEffect(Unit) { if (welcome == null) welcome = graph.settings.opensWithHelp(newInstall) }

                    // Ask for location once on a fresh launch; afterwards the home page offers a button.
                    var asked by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(welcome) {
                        if (welcome != false || asked) return@LaunchedEffect
                        asked = true
                        if (!graph.location.hasPermission()) {
                            locationPermission.launch(
                                arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                            )
                        }
                    }

                    if (welcome != false) {
                        if (welcome == true) WelcomePage(settings.units) {
                            welcome = false
                            scope.launch { graph.settings.setHelpSeen() }
                        } else Box(Modifier.fillMaxSize().background(Huecast.colors.background))
                        return@CompositionLocalProvider
                    }

                    BackHandler(enabled = screen != Screen.Home) { screen = Screen.Home }

                    AnimatedContent(
                        targetState = screen,
                        transitionSpec = {
                            val move = tween<IntOffset>(Tokens.Motion.screen, easing = LinearOutSlowInEasing)
                            val fade = tween<Float>(Tokens.Motion.screen, easing = LinearOutSlowInEasing)
                            if (targetState != Screen.Home) {
                                (slideInHorizontally(move) { it / 3 } + fadeIn(fade)) togetherWith fadeOut(fade)
                            } else {
                                fadeIn(fade) togetherWith (slideOutHorizontally(move) { it / 3 } + fadeOut(fade))
                            }
                        },
                        label = "screen",
                    ) { target ->
                        when (target) {
                            Screen.Home -> HomeScreen(
                                vm = home,
                                hasUpdate = update != null,
                                pagerState = pager,
                                onOpenLocations = { screen = Screen.Locations },
                                onOpenSettings = { screen = Screen.Settings },
                                cardOrder = settings.cardOrder,
                                tenDays = settings.tenDays,
                                onTenDays = { scope.launch { graph.settings.setTenDays(it) } },
                                onCardOrder = { scope.launch { graph.settings.setCardOrder(it) } },
                                hiddenCards = settings.hiddenCards,
                                dismissedAlerts = settings.dismissedAlerts,
                                onDismissAlerts = { scope.launch { graph.settings.dismissAlerts(it) } },
                                onRestoreAlerts = { scope.launch { graph.settings.restoreAlerts(it) } },
                                onRequestPermission = {
                                    locationPermission.launch(
                                        arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION),
                                    )
                                },
                            )
                            Screen.Locations -> LocationsScreen(
                                vm = locations,
                                onBack = { screen = Screen.Home },
                                onOpenPage = { page ->
                                    screen = Screen.Home
                                    scope.launch {
                                        // A newly added city may not be in the pager yet; wait a frame for it.
                                        kotlinx.coroutines.delay(60)
                                        pager.scrollToPage(page.coerceIn(0, maxOf(0, pager.pageCount - 1)))
                                    }
                                },
                            )
                            Screen.Settings -> SettingsScreen(
                                // The switch reads off while Android is not letting notifications through.
                                settings = settings.copy(alertNotifications = settings.alertNotifications && canNotify),
                                onBack = { screen = Screen.Home },
                                update = update,
                                updateCheck = updateCheck,
                                updateActions = updateActions,
                                onUnits = { units ->
                                    scope.launch {
                                        graph.settings.setUnits(units)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onTheme = { scope.launch { graph.settings.setTheme(it) } },
                                savedPlaces = saved,
                                onWidgetPlace = {
                                    scope.launch {
                                        graph.settings.setWidgetPlace(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onHiddenSignals = {
                                    scope.launch {
                                        graph.settings.setHiddenSignals(it)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onColorSet = { palette ->
                                    scope.launch {
                                        graph.settings.setColorSet(palette)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onForecastModel = { model ->
                                    scope.launch {
                                        graph.settings.setForecastModel(model)
                                        WidgetUpdater.updateAll(context)
                                    }
                                },
                                onCardOrder = { scope.launch { graph.settings.setCardOrder(it) } },
                                onCardHidden = { card, hidden -> scope.launch { graph.settings.setCardHidden(card, hidden) } },
                                onRefresh = { minutes ->
                                    scope.launch {
                                        graph.settings.setRefreshMinutes(minutes)
                                        WidgetScheduler.schedule(context, minutes, replace = true)
                                    }
                                },
                                onAlerts = { on ->
                                    if (on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canNotify(context)) {
                                        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        scope.launch { graph.settings.setAlertNotifications(on) }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Pick up a permission granted from system settings while we were away.
        home.onPermission(graph.location.hasPermission())
        canNotify = Notifications.canNotify(this)
        graph.updates.onReturn()
        graph.updates.check()
    }
}
