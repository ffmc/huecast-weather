package app.huecast

import app.huecast.domain.CHANGELOG
import org.junit.Assert.assertEquals
import org.junit.Test

class ChangelogTest {
    @Test fun startsWithThisVersion() = assertEquals(BuildConfig.VERSION_NAME, CHANGELOG.first().version)
}
