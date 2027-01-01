package app.huecast.ui.components

import app.huecast.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

private val KNOB_INSET = (Tokens.Size.switchHeight - Tokens.Size.switchKnob) / 2
private val ROW = Modifier.fillMaxWidth().heightIn(min = Tokens.Size.hit)

private fun <T> quick() = tween<T>(Tokens.Motion.quick, easing = LinearOutSlowInEasing)

/** The drawing only; the row or button around it handles the tap. */
@Composable
fun HuecastSwitch(checked: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Huecast.colors
    val on = checked && enabled
    val track by animateColorAsState(if (on) c.sun else c.surfaceRaised, quick(), label = "track")
    val knob by animateColorAsState(if (on) c.onSun else if (enabled) c.textSecondary else c.textDisabled, quick(), label = "knob")
    val x by animateDpAsState(if (checked) Tokens.Size.switchWidth - Tokens.Size.switchHeight else 0.dp, quick(), label = "x")
    Box(modifier.size(Tokens.Size.switchWidth, Tokens.Size.switchHeight).clip(CircleShape).background(track).padding(KNOB_INSET)) {
        Box(Modifier.offset(x = x).size(Tokens.Size.switchKnob).clip(CircleShape).background(knob))
    }
}

@Composable
private fun Label(title: String, detail: String?, modifier: Modifier, enabled: Boolean = true) {
    val c = Huecast.colors
    Column(modifier.padding(vertical = Tokens.Space.sm)) {
        Text(title, style = HuecastType.body, color = if (enabled) c.text else c.textDisabled)
        if (detail != null) Text(detail, style = HuecastType.small, color = if (enabled) c.textSecondary else c.textDisabled)
    }
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, detail: String? = null, enabled: Boolean = true) {
    Row(
        Modifier.toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).then(ROW),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(title, detail, Modifier.weight(1f), enabled)
        HuecastSwitch(checked, enabled = enabled)
    }
}

/** For two or three short options. The drawn pill is slimmer than the area that can be tapped. */
@Composable
private fun Track(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        Box(Modifier.matchParentSize().padding(vertical = Tokens.Space.xs).clip(CircleShape).background(Huecast.colors.surfaceRaised))
        content()
    }
}

@Composable
private fun Segment(selected: Boolean, onSelect: () -> Unit, modifier: Modifier, content: @Composable () -> Unit) {
    val c = Huecast.colors
    val back by animateColorAsState(if (selected) c.segment else c.surfaceRaised, quick(), label = "segment")
    Box(
        modifier
            .selectable(selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = Tokens.Size.hit)
            .padding(horizontal = 3.dp, vertical = Tokens.Space.xs + 3.dp)
            .clip(CircleShape)
            .background(back)
            .heightIn(min = Tokens.Size.hit - (Tokens.Space.xs + 3.dp) * 2)
            .padding(horizontal = Tokens.Space.md),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun <T> Segmented(options: List<Pair<String, T>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, full: Boolean = false) {
    val c = Huecast.colors
    Track(modifier) {
        Row(Modifier.selectableGroup()) {
            options.forEach { (label, value) ->
                Segment(value == selected, { onSelect(value) }, if (full) Modifier.weight(1f) else Modifier) {
                    Text(label, style = HuecastType.label, color = if (value == selected) c.text else c.textSecondary, maxLines = 1)
                }
            }
        }
    }
}

/** Switches a card between views; each option is a drawable and its spoken name. */
@Composable
fun IconSegmented(icons: List<Pair<Int, String>>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = Huecast.colors
    Track(modifier) {
        Row(Modifier.selectableGroup()) {
            icons.forEachIndexed { i, (icon, name) ->
                Segment(i == selected, { onSelect(i) }, Modifier) {
                    Icon(painterResource(icon), contentDescription = name, tint = if (i == selected) c.text else c.textSecondary, modifier = Modifier.size(Tokens.Size.iconSm))
                }
            }
        }
    }
}

/** One choice from a list. Only the chosen row has a mark. */
@Composable
fun SelectRow(title: String, selected: Boolean, onClick: () -> Unit, detail: String? = null) {
    val c = Huecast.colors
    Row(
        Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick).then(ROW),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Label(title, detail, Modifier.weight(1f))
        Box(Modifier.size(Tokens.Size.mark).clip(CircleShape).background(if (selected) c.sun else c.sun.copy(alpha = 0f)), contentAlignment = Alignment.Center) {
            if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = c.onSun, modifier = Modifier.size(14.dp))
        }
    }
}

/** A setting and its current value, after [blocks] of its colours. A value that does not fit is shortened. Without [opens], it acts in place. */
@Composable
fun SettingsRow(title: String, value: String, onClick: () -> Unit, blocks: List<Color> = emptyList(), opens: Boolean = true) {
    val c = Huecast.colors
    Row(
        Modifier.clickable(role = Role.Button, onClick = onClick).then(ROW),
        horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = HuecastType.body, color = c.text, modifier = Modifier.padding(vertical = Tokens.Space.sm))
        Row(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Tokens.Space.sm, Alignment.End), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (blocks.isNotEmpty()) SmallBlocks(blocks)
            Text(value, style = HuecastType.body, color = c.textSecondary, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (opens) Icon(painterResource(R.drawable.ic_next), contentDescription = null, tint = c.textSecondary, modifier = Modifier.size(Tokens.Size.iconMd))
    }
}

@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val c = Huecast.colors
    Box(
        modifier
            .clip(CircleShape)
            .background(if (enabled) c.text else c.surfaceRaised)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = Tokens.Size.hit)
            .padding(horizontal = Tokens.Space.xxl),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = HuecastType.label, color = if (enabled) c.surface else c.textDisabled) }
}

@Composable
private fun SmallBlocks(colors: List<Color>) = Row(horizontalArrangement = Arrangement.spacedBy(Tokens.Space.xxs)) {
    val shape = RoundedCornerShape((SMALL * Tokens.Board.blockCorner).dp)
    colors.forEach { Box(Modifier.size(SMALL.dp).background(it, shape).border(1.dp, Huecast.colors.border, shape)) }
}

private const val SMALL = 14
