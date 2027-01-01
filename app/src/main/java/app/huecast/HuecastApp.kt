package app.huecast

import android.app.Application
import android.content.Context
import app.huecast.data.AlertsApi
import app.huecast.data.AppJson
import app.huecast.data.LocationProvider
import app.huecast.data.OpenMeteoApi
import app.huecast.data.SettingsStore
import app.huecast.data.Updates
import app.huecast.data.WeatherRepository
import app.huecast.data.buildHttpClient
import app.huecast.widget.WidgetScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Hand-rolled dependency graph: small enough not to need a DI framework. */
class AppGraph(context: Context) {
    val http = buildHttpClient()
    val api = OpenMeteoApi(http, AppJson)
    val alertsApi = AlertsApi(http, AppJson)
    val settings = SettingsStore(context)
    val location = LocationProvider(context)
    val repository = WeatherRepository(context, api, alertsApi, settings, location)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val updates = Updates(context, http, settings, scope)
}

class HuecastApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
        Notifications.createChannels(this)
        graph.scope.launch {
            runCatching { WidgetScheduler.schedule(this@HuecastApp, graph.settings.current().refreshMinutes) }
        }
    }
}

val Context.graph: AppGraph get() = (applicationContext as HuecastApp).graph
