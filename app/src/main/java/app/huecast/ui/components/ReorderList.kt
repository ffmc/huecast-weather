package app.huecast.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.Tokens
import kotlin.math.roundToInt

/**
 * Rows of equal height that are dragged by their handle, or moved with spoken actions. [row] puts the handle modifier
 * on its drag icon. The lists are short, so a plain Column with offsets is simpler than a lazy one.
 */
@Composable
fun <T> ReorderList(
    items: List<T>, key: (T) -> String, name: (T) -> String, onReorder: (List<T>) -> Unit,
    spacing: Dp = 0.dp, row: @Composable (item: T, handle: Modifier) -> Unit,
) {
    val shown = remember(items) { items.toMutableStateList() }
    val save by rememberUpdatedState(onReorder)
    var dragging by remember(items) { mutableStateOf<String?>(null) }
    var offset by remember(items) { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { spacing.toPx() }
    val shape = RoundedCornerShape(Tokens.Radius.card)

    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        shown.forEachIndexed { index, item -> key(key(item)) {
            val id = key(item)
            val lifted = dragging == id
            val elevation by animateDpAsState(if (lifted) 12.dp else 0.dp, label = "lift")
            fun move(by: Int): Boolean {
                shown.add(index + by, shown.removeAt(index))
                save(shown.toList())
                return true
            }
            val handle = Modifier
                .semantics {
                    contentDescription = "Reorder ${name(item)}"
                    customActions = listOfNotNull(
                        CustomAccessibilityAction("Move up") { move(-1) }.takeIf { index > 0 },
                        CustomAccessibilityAction("Move down") { move(1) }.takeIf { index < shown.lastIndex },
                    )
                }
                .pointerInput(id, shown) {
                    detectDragGestures(
                        onDragStart = { dragging = id; offset = 0f },
                        onDragEnd = { dragging = null; save(shown.toList()) },
                        onDragCancel = { dragging = null; shown.clear(); shown.addAll(items) },
                        onDrag = { change, amount ->
                            change.consume()
                            offset += amount.y
                            val from = shown.indexOfFirst { key(it) == id }
                            val step = height + gap
                            val to = if (offset > step / 2) from + 1 else if (offset < -step / 2) from - 1 else from
                            if (to != from && to in shown.indices) {
                                shown.add(to, shown.removeAt(from))
                                offset -= (to - from) * step
                            }
                        },
                    )
                }
            Box(
                Modifier
                    .zIndex(if (lifted) 1f else 0f)
                    .onSizeChanged { height = it.height }
                    .offset { IntOffset(0, if (lifted) offset.roundToInt() else 0) }
                    .shadow(elevation, shape)
                    .then(if (lifted) Modifier.background(Huecast.colors.surface, shape) else Modifier),
            ) { row(item, handle) }
        } }
    }
}
