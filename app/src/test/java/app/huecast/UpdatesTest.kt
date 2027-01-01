package app.huecast

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.huecast.data.SettingsStore
import app.huecast.data.UpdateCheck
import app.huecast.data.UpdateStep
import app.huecast.data.Updates
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.security.MessageDigest

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class UpdatesTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val apk = ByteArray(200_000) { (it % 251).toByte() }
    private val day = 86_400L
    private val asked = mutableListOf<String>()
    private var main: Map<String, ByteArray>? = null

    private val http = OkHttpClient.Builder().addInterceptor { chain ->
        val name = chain.request().url.pathSegments.last().also { asked += it }
        val body = (main ?: throw IOException("offline"))[name]
        Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).message("").code(if (body == null) 404 else 200)
            .body((body ?: ByteArray(0)).toResponseBody("application/octet-stream".toMediaType())).build()
    }.build()

    private fun updates() = Updates(context, http, SettingsStore(context), CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private fun release(code: Int, name: String = "9.0.0", of: ByteArray = apk): Map<String, ByteArray> {
        val sha = MessageDigest.getInstance("SHA-256").digest(of).joinToString("") { "%02x".format(it) }
        return mapOf("Huecast.apk" to apk, "update.json" to """{"versionCode":$code,"versionName":"$name","size":${of.size},"sha256":"$sha","changes":["New"]}""".toByteArray())
    }

    private fun Updates.until(step: UpdateStep) = runBlocking { withTimeout(10_000) { state.first { it?.step == step }!! } }
    private fun Updates.checked(now: Long) = runBlocking { check(now).join(); state.value }

    private fun Updates.touched() = runBlocking { checkNow(); withTimeout(10_000) { checked.first { it != UpdateCheck.Checking } } }

    // One test, as they share the settings file.
    @Test fun findsDownloadsAndChecksAnUpdate() {
        main = release(BuildConfig.VERSION_CODE)
        assertNull("the same version", updates().checked(10 * day))
        assertEquals(listOf("update.json"), asked)
        main = release(BuildConfig.VERSION_CODE + 1)
        assertNull("asked less than a day ago", updates().checked(10 * day + 3600))
        assertEquals(1, asked.size)

        val byHand = updates()
        assertEquals("touching does not wait a day", UpdateCheck.None, byHand.touched())
        assertEquals("9.0.0", byHand.state.value?.update?.versionName)
        main = null
        assertEquals(UpdateCheck.Failed, updates().touched())
        main = release(BuildConfig.VERSION_CODE)
        assertEquals(UpdateCheck.UpToDate, updates().touched())
        main = release(BuildConfig.VERSION_CODE + 1)

        val updates = updates()
        assertEquals("9.0.0", updates.checked(System.currentTimeMillis() / 1000 + 2 * day)?.update?.versionName)
        main = null
        assertEquals("kept for the next start", "9.0.0", updates().checked(System.currentTimeMillis() / 1000 + 2 * day + 60)?.update?.versionName)

        updates.download()
        updates.until(UpdateStep.Stopped)

        main = release(BuildConfig.VERSION_CODE + 2, "9.1.0", of = byteArrayOf(1))
        updates.download()
        updates.until(UpdateStep.Stopped)
        assertEquals("a file that does not match is not kept", emptyList<String>(), File(context.cacheDir, "update").list()!!.filter { it.endsWith(".apk") })

        main = release(BuildConfig.VERSION_CODE + 2, "9.1.0")
        updates.download()
        assertEquals("the newest, not the one offered", "9.1.0", updates.until(UpdateStep.Ready).update.versionName)
        assertArrayEquals(apk, File(context.cacheDir, "update/${BuildConfig.VERSION_CODE + 2}.apk").readBytes())

        asked.clear()
        val again = updates().apply { checked(System.currentTimeMillis() / 1000) }
        again.download()
        again.until(UpdateStep.Ready)
        assertEquals("already downloaded", emptyList<String>(), asked.filter { it == "Huecast.apk" })
    }
}
