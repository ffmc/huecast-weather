package app.huecast.data

import app.huecast.domain.ForecastModel
import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.huecast.domain.Hazard
import app.huecast.domain.HomeCard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Place
import app.huecast.domain.Signal
import app.huecast.domain.ColorSet
import app.huecast.domain.UnitSystem
import app.huecast.domain.remaining
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.serializer

enum class ThemeMode { System, Light, Dark }

data class Settings(
    val units: UnitSystem = UnitSystem.Metric,
    val theme: ThemeMode = ThemeMode.System,
    val refreshMinutes: Int = 30,
    val alertNotifications: Boolean = true,
    val cardOrder: List<HomeCard> = HomeCard.default,
    val tenDays: Boolean = false,
    val colorSet: ColorSet = ColorSet.Standard,
    val forecastModel: ForecastModel = ForecastModel.Best,
    val hiddenCards: Set<HomeCard> = emptySet(),
    val dismissedAlerts: Set<String> = emptySet(),
    val hiddenSignals: Set<Signal> = emptySet(),
    /** The saved city widgets show; null for the current location. */
    val widgetPlaceId: String? = null,
)

internal val Context.dataStore by preferencesDataStore(name = "huecast")

class SettingsStore(private val context: Context) {
    private val store get() = context.dataStore

    private object Keys {
        val units = stringPreferencesKey("units")
        val theme = stringPreferencesKey("theme")
        val refresh = intPreferencesKey("refresh_minutes")
        val alertNotifications = booleanPreferencesKey("alert_notifications")
        val cardOrder = stringPreferencesKey("card_order")
        val tenDays = booleanPreferencesKey("ten_days")
        val colorSet = stringPreferencesKey("temp_palette")
        val forecastModel = stringPreferencesKey("forecast_model")
        val hiddenCards = stringSetPreferencesKey("hidden_cards")
        val dismissedAlerts = stringSetPreferencesKey("dismissed_alerts")
        val hiddenSignals = stringSetPreferencesKey("hidden_signals")
        val widgetPlace = stringPreferencesKey("widget_place")
        val places = stringPreferencesKey("saved_places")
        val lastLocation = stringPreferencesKey("last_location")
        val notifiedRegion = stringPreferencesKey("notified_region")
        val helpSeen = booleanPreferencesKey("help_seen")
        val update = stringPreferencesKey("update")
        val updateCheckedAt = longPreferencesKey("update_checked_at")
        val notifiedWarnings = stringPreferencesKey("notified_warnings")
    }

    val settings: Flow<Settings> = store.data.map { p ->
        Settings(
            units = p[Keys.units]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() } ?: UnitSystem.Metric,
            theme = p[Keys.theme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
            refreshMinutes = p[Keys.refresh] ?: 30,
            alertNotifications = p[Keys.alertNotifications] ?: true,
            cardOrder = HomeCard.parse(p[Keys.cardOrder]),
            tenDays = p[Keys.tenDays] ?: false,
            colorSet = p[Keys.colorSet]?.let { runCatching { ColorSet.valueOf(it) }.getOrNull() } ?: ColorSet.Standard,
            forecastModel = p[Keys.forecastModel]?.let { runCatching { ForecastModel.valueOf(it) }.getOrNull() } ?: ForecastModel.Best,
            hiddenCards = HomeCard.parseSet(p[Keys.hiddenCards]),
            dismissedAlerts = p[Keys.dismissedAlerts].orEmpty(),
            hiddenSignals = Signal.alerts.filter { it.name in p[Keys.hiddenSignals].orEmpty() }.toSet(),
            widgetPlaceId = p[Keys.widgetPlace],
        )
    }

    suspend fun current(): Settings = settings.first()

    suspend fun setUnits(units: UnitSystem) = store.edit { it[Keys.units] = units.name }
    suspend fun setTheme(theme: ThemeMode) = store.edit { it[Keys.theme] = theme.name }
    suspend fun setRefreshMinutes(minutes: Int) = store.edit { it[Keys.refresh] = minutes }
    suspend fun setAlertNotifications(on: Boolean) = store.edit { it[Keys.alertNotifications] = on }

    suspend fun setCardOrder(order: List<HomeCard>) = store.edit { it[Keys.cardOrder] = order.joinToString(",") { c -> c.name } }

    suspend fun setColorSet(palette: ColorSet) = store.edit { it[Keys.colorSet] = palette.name }
    suspend fun setForecastModel(model: ForecastModel) = store.edit { it[Keys.forecastModel] = model.name }
    suspend fun setTenDays(on: Boolean) = store.edit { it[Keys.tenDays] = on }

    suspend fun setCardHidden(card: HomeCard, hidden: Boolean) = store.edit { p ->
        val old = p[Keys.hiddenCards].orEmpty()
        p[Keys.hiddenCards] = if (hidden) old + card.name else old - card.name
    }

    suspend fun setHiddenSignals(signals: Set<Signal>) = store.edit { it[Keys.hiddenSignals] = signals.map { s -> s.name }.toSet() }

    /** Only a new install opens with the help page, until it has been read. */
    suspend fun opensWithHelp(newInstall: Boolean) = newInstall && store.data.first()[Keys.helpSeen] != true

    suspend fun setHelpSeen() = store.edit { it[Keys.helpSeen] = true }

    /** The newest version found, and when it was looked for. */
    suspend fun update(): Pair<AppUpdate?, Long> = store.data.first().let { p ->
        p[Keys.update]?.let { runCatching { AppJson.decodeFromString(AppUpdate.serializer(), it) }.getOrNull() } to (p[Keys.updateCheckedAt] ?: 0)
    }

    suspend fun setUpdate(update: AppUpdate, checkedAt: Long) = store.edit {
        it[Keys.update] = AppJson.encodeToString(AppUpdate.serializer(), update)
        it[Keys.updateCheckedAt] = checkedAt
    }

    suspend fun setWidgetPlace(id: String?) = store.edit { if (id == null) it.remove(Keys.widgetPlace) else it[Keys.widgetPlace] = id }

    suspend fun dismissAlerts(ids: Collection<String>) = store.edit { p ->
        p[Keys.dismissedAlerts] = (p[Keys.dismissedAlerts].orEmpty() + ids).toList().takeLast(100).toSet()
    }

    suspend fun restoreAlerts(ids: Collection<String>) = store.edit { p ->
        p[Keys.dismissedAlerts] = p[Keys.dismissedAlerts].orEmpty() - ids.toSet()
    }

    private val placeList = ListSerializer(Place.serializer())
    private val warningMap = serializer<Map<Hazard, List<LevelPeriod>>>()

    private fun decodePlaces(p: Preferences): List<Place> =
        p[Keys.places]?.let { runCatching { AppJson.decodeFromString(placeList, it) }.getOrNull() }.orEmpty()

    val savedPlaces: Flow<List<Place>> = store.data.map(::decodePlaces)

    suspend fun setSavedPlaces(places: List<Place>) =
        store.edit { it[Keys.places] = AppJson.encodeToString(placeList, places) }

    suspend fun addPlace(place: Place) = store.edit { p ->
        val list = decodePlaces(p)
        if (list.none { it.id == place.id }) p[Keys.places] = AppJson.encodeToString(placeList, list + place)
    }

    suspend fun removePlace(id: String) = store.edit { p ->
        p[Keys.places] = AppJson.encodeToString(placeList, decodePlaces(p).filterNot { it.id == id })
    }

    /** The last resolved device location, used by widgets when a fresh fix is not available. */
    val lastLocation: Flow<Place?> = store.data.map { p ->
        p[Keys.lastLocation]?.let { runCatching { AppJson.decodeFromString(Place.serializer(), it) }.getOrNull() }
    }

    /** The city chosen for widgets, or null when they follow the location or the city was deleted. */
    suspend fun chosenWidgetPlace(): Place? = current().widgetPlaceId?.let { id -> savedPlaces.first().find { it.id == id } }

    suspend fun setLastLocation(place: Place) =
        store.edit { it[Keys.lastLocation] = AppJson.encodeToString(Place.serializer(), place) }

    /** Saves the warnings as notified; returns the hazards that are new or whose remaining times or levels changed. */
    suspend fun markNotified(region: String, periods: Map<Hazard, List<LevelPeriod>>, now: Long): Set<Hazard> {
        var fresh = emptySet<Hazard>()
        store.edit { p ->
            val saved = p[Keys.notifiedWarnings]?.takeIf { p[Keys.notifiedRegion] == region }?.let { runCatching { AppJson.decodeFromString(warningMap, it) }.getOrNull() }.orEmpty()
            fresh = periods.filter { (hazard, current) -> remaining(saved[hazard].orEmpty(), now) != remaining(current, now) }.keys
            // A missed update must not repeat a notification, but a warning with no end time would never leave.
            val missing = saved.filter { (hazard, old) -> hazard !in periods && old.all { it.end != null } && remaining(old, now).isNotEmpty() }
            p[Keys.notifiedRegion] = region
            p[Keys.notifiedWarnings] = AppJson.encodeToString(warningMap, missing + periods)
        }
        return fresh
    }
}
