package app.huecast

import android.appwidget.AppWidgetManager
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.xmlpull.v1.XmlPullParser

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class WidgetSetupTest {
    /** A setup page missing from the manifest keeps the widget from being added. */
    @Test fun everySetupPageIsDeclared() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val declared = context.packageManager.queryIntentActivities(Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE), 0)
            .map { it.activityInfo }.filter { it.packageName == context.packageName }.map { it.name }.toSet()
        val used = listOf(R.xml.widget_board, R.xml.widget_outlook).map { xml ->
            val parser = context.resources.getXml(xml)
            while (parser.next() != XmlPullParser.START_TAG) Unit
            parser.getAttributeValue("http://schemas.android.com/apk/res/android", "configure")
        }.toSet()
        assertEquals(used, declared)
    }
}
