package app.huecast

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.provider.Settings
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.data.SettingsStore
import app.huecast.data.dataStore
import app.huecast.domain.Hazard
import app.huecast.domain.LevelPeriod
import app.huecast.domain.Place
import app.huecast.domain.Severity
import app.huecast.domain.Severity.Extreme
import app.huecast.domain.Severity.Minor
import app.huecast.domain.Severity.Moderate
import app.huecast.domain.Severity.Severe
import app.huecast.domain.WeatherAlert
import app.huecast.domain.hazardPeriods
import app.huecast.ui.preview.SampleData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class WarningNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val store = SettingsStore(context)
    private val now = at("2026-12-29T20:00Z")
    private val thu = at("2026-12-31T00:00Z")

    private fun thu(hour: Int) = thu + hour * 3600L

    private fun coast(vararg periods: LevelPeriod) = mapOf(Hazard.Coast to periods.toList())

    private fun mark(periods: Map<Hazard, List<LevelPeriod>>, seen: Long = now) = runBlocking { store.markNotified("Porto", periods, seen) }

    private fun alert(severity: Severity, description: String? = null, hazard: Hazard = Hazard.Coast, to: Int = 9) =
        WeatherAlert("$hazard$severity$to", "x", description = description, severity = severity, onset = thu(3), expires = thu(to), source = "test", hazard = hazard)

    private fun send(alerts: List<WeatherAlert>, seen: Long = now, place: Place = SampleData.rainy().place) = runBlocking {
        val bundle = SampleData.rainy().copy(place = place, alerts = alerts, utcOffsetSeconds = 0)
        Notifications.showWarnings(context, store, bundle, seen)
    }

    private fun shown(): List<Notification> =
        context.getSystemService(NotificationManager::class.java).activeNotifications.map { it.notification }

    private fun Notification.text(key: String) = extras.getCharSequence(key).toString()

    @Before fun start() {
        runBlocking { context.dataStore.edit { it.clear() } }
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        Notifications.createChannels(context)
    }

    @Test fun newHazardIsSent() = assertEquals(setOf(Hazard.Coast), mark(coast(LevelPeriod(Severe, thu(3), thu(9)))))

    @Test fun sameTimesWithNewIdsAreNotSentAgain() {
        send(portoWarnings(now))
        context.getSystemService(NotificationManager::class.java).cancelAll()
        send(portoWarnings(now).map { it.copy(id = it.id + "-2") })
        assertEquals(0, shown().size)
    }

    @Test fun anExpiredFirstPeriodIsNotAChange() {
        mark(hazardPeriods(portoWarnings(now), now))
        assertEquals(emptySet<Hazard>(), mark(hazardPeriods(portoWarnings(thu(10)), thu(10)), thu(10)))
    }

    @Test fun aMissingUpdateDoesNotRepeat() {
        mark(coast(LevelPeriod(Severe, thu(3), thu(9))))
        mark(emptyMap())
        assertEquals(emptySet<Hazard>(), mark(coast(LevelPeriod(Severe, thu(3), thu(9)))))
    }

    @Test fun aWarningWithNoEndCanBeSentAgainOnceItHasGone() {
        val open = coast(LevelPeriod(Severe, null, null))
        mark(open)
        assertEquals(emptySet<Hazard>(), mark(open))
        mark(emptyMap())
        assertEquals(setOf(Hazard.Coast), mark(open))
    }

    @Test fun aLongerOrMoreSeriousPeriodIsSent() {
        mark(coast(LevelPeriod(Moderate, thu(3), thu(9))))
        assertEquals(setOf(Hazard.Coast), mark(coast(LevelPeriod(Moderate, thu(3), thu(12)))))
        assertEquals(setOf(Hazard.Coast), mark(coast(LevelPeriod(Extreme, thu(3), thu(12)))))
    }

    @Test fun portoSendsOneNotification() {
        send(portoWarnings(now))
        val n = shown().single()
        assertEquals("Coast warning · Porto", n.text(Notification.EXTRA_TITLE))
        assertEquals("Thu 03:00 – Fri 18:00, severe from Thu 09:00", n.text(Notification.EXTRA_TEXT))
    }

    @Test fun aChangeReplacesTheNotification() {
        send(listOf(alert(Moderate)))
        send(listOf(alert(Moderate, to = 12)))
        assertEquals("Thu 03:00 – 12:00, moderate", shown().single().text(Notification.EXTRA_TEXT))
    }

    @Test fun expandedTextAddsTheMostSeriousDescription() {
        send(listOf(alert(Moderate, "High waves"), alert(Severe, "Very high waves", to = 12)))
        assertEquals("Thu 03:00 – 12:00, severe\nVery high waves", shown().single().text(Notification.EXTRA_BIG_TEXT))
    }

    @Test fun theSameTimesInAnotherRegionAreSent() {
        val warnings = listOf(alert(Moderate))
        send(warnings)
        send(warnings, place = SampleData.rainy().place.copy(name = "Lisbon", region = "Lisbon"))
        assertEquals("Coast warning · Lisbon", shown().single().text(Notification.EXTRA_TITLE))
    }

    @Test fun minorOnlySendsNothing() {
        send(listOf(alert(Minor)))
        assertEquals(0, shown().size)
    }

    @Test fun otherHazardTitle() {
        send(listOf(alert(Moderate, hazard = Hazard.Other)))
        assertEquals("Weather warning · Porto", shown().single().text(Notification.EXTRA_TITLE))
    }

    @Test fun nothingIsMarkedUntilNotificationsAreAllowed() {
        shadowOf(context).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        send(portoWarnings(now))
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        send(portoWarnings(now))
        assertEquals(1, shown().size)
    }
}
