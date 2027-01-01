package app.huecast.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.huecast.BuildConfig
import app.huecast.data.UpdateState
import app.huecast.data.UpdateStep
import app.huecast.ui.components.PrimaryButton
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens
import java.util.Locale

class UpdateActions(val check: () -> Unit, val download: () -> Unit, val cancel: () -> Unit, val install: () -> Unit, val allow: () -> Unit, val page: () -> Unit)

private fun mb(bytes: Long) = "%.1f".format(Locale.US, bytes / 1e6)

/** A newer version, from its changes to its install. */
@Composable
internal fun UpdateCard(state: UpdateState, actions: UpdateActions) = Group("Update") {
    val c = Huecast.colors
    val version = state.update.versionName
    val size = mb(state.update.size)
    Column(Modifier.padding(vertical = Tokens.Space.lg), verticalArrangement = Arrangement.spacedBy(Tokens.Space.sm)) {
        Text(
            when (state.step) {
                UpdateStep.Offer -> "Huecast $version"
                UpdateStep.Loading -> "Downloading $version"
                UpdateStep.Ready -> "$version is ready"
                UpdateStep.Stopped -> "The download stopped"
                UpdateStep.NotAllowed -> "Huecast may not install apps yet"
                UpdateStep.NotInstalled -> "$version is not installed"
            },
            style = HuecastType.title, color = c.text,
        )
        if (state.step == UpdateStep.Loading) {
            val part = (state.loaded.toFloat() / state.update.size).coerceIn(0f, 1f)
            val shape = RoundedCornerShape((Tokens.Board.track * Tokens.Board.blockCorner).dp)
            Box(
                Modifier.fillMaxWidth().height(Tokens.Board.track.dp).clip(shape).background(c.surfaceRaised)
                    .semantics { progressBarRangeInfo = ProgressBarRangeInfo(part, 0f..1f) },
            ) { Box(Modifier.fillMaxWidth(part).fillMaxHeight().background(c.text)) }
        }
        when (state.step) {
            UpdateStep.Offer -> state.update.changes
            UpdateStep.Loading -> listOf("${mb(state.loaded)} of $size MB")
            UpdateStep.Ready -> listOf("The app closes while it installs. Your cities, settings and widgets stay.")
            UpdateStep.Stopped -> listOf("Check your connection and try again.")
            UpdateStep.NotAllowed -> listOf("Allow it in Android's settings, then come back here. You only do this once.")
            UpdateStep.NotInstalled -> listOf("You still have ${BuildConfig.VERSION_NAME} and it works as before. You can also download $version in your browser.")
        }.forEach { Text(it, style = HuecastType.body, color = c.textSecondary) }
        val wide = Modifier.fillMaxWidth().padding(top = Tokens.Space.sm)
        when (state.step) {
            UpdateStep.Offer -> PrimaryButton("Update · $size MB", actions.download, wide)
            UpdateStep.Loading -> Quiet("Cancel", actions.cancel)
            UpdateStep.Ready -> PrimaryButton("Install", actions.install, wide)
            UpdateStep.Stopped -> PrimaryButton("Try again", actions.download, wide)
            UpdateStep.NotAllowed -> PrimaryButton("Open settings", actions.allow, wide)
            UpdateStep.NotInstalled -> {
                PrimaryButton("Try again", actions.install, wide)
                Quiet("Open the download page", actions.page)
            }
        }
    }
}

@Composable
private fun Quiet(label: String, onClick: () -> Unit) = Box(
    Modifier.fillMaxWidth().heightIn(min = Tokens.Size.hit).clickable(role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Text(label, style = HuecastType.label, color = Huecast.colors.text) }
