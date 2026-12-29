package app.huecast

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.huecast.data.SettingsStore
import app.huecast.domain.Hazard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Place
import app.huecast.domain.Severity
import app.huecast.domain.TimeFormat
import app.huecast.domain.WeatherAlert
import app.huecast.domain.WeatherBundle
import app.huecast.domain.current
import app.huecast.domain.hazardOrName
import app.huecast.domain.hazardPeriods
import app.huecast.domain.ordinalRank
import app.huecast.domain.warningSummary

object Notifications {
    private const val ALERTS = "alerts"

    fun createChannels(context: Context) {
        val channel = NotificationChannel(ALERTS, "Severe weather alerts", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Official weather warnings for your location"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun canNotify(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Sends one notification for each hazard that is new or has changed. */
    suspend fun showWarnings(context: Context, settings: SettingsStore, bundle: WeatherBundle, now: Long) {
        // Warnings that cannot be posted stay unmarked, so they go out once notifications are allowed.
        if (!bundle.alertsSupported || !canNotify(context)) return
        val periods = hazardPeriods(bundle.alerts, now).filterValues { p -> p.any { it.severity != Severity.Minor } }
        val time = TimeFormat(bundle.utcOffsetSeconds, DateFormat.is24HourFormat(context))
        settings.markNotified(bundle.place.region ?: bundle.place.name, periods, now).forEach { hazard ->
            showWarning(context, bundle.place, hazard, periods.getValue(hazard), bundle.alerts.current(now).filter { it.hazardOrName() == hazard }, now, time)
        }
    }

    @SuppressLint("MissingPermission")
    private fun showWarning(context: Context, place: Place, hazard: Hazard, periods: List<LevelPeriod>, alerts: List<WeatherAlert>, now: Long, time: TimeFormat) {
        val id = hazard.name.hashCode()
        val intent = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val name = if (hazard == Hazard.Other) "Weather" else hazard.label
        val summary = warningSummary(periods, now, time)
        val description = alerts.maxBy { it.severity.ordinalRank() }.description?.trim()
        val notification = NotificationCompat.Builder(context, ALERTS)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle("$name warning · ${place.name}")
            .setContentText(summary)
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOfNotNull(summary, description).joinToString("\n")))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }
}
