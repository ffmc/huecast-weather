package app.huecast.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.huecast.ui.theme.Huecast
import app.huecast.ui.theme.HuecastType
import app.huecast.ui.theme.Tokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSheetFrame(onDismiss: () -> Unit, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) {
    val c = Huecast.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = Tokens.Radius.card, topEnd = Tokens.Radius.card),
        containerColor = c.surface,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.border) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(scroll)
                .navigationBarsPadding()
                .padding(horizontal = Tokens.Space.xl)
                .padding(bottom = Tokens.Space.xxl),
            content = content,
        )
    }
}

/** One choice; the caller closes it once a choice is made. */
@Composable
fun ChoiceSheet(title: String, onDismiss: () -> Unit, help: String? = null, content: @Composable ColumnScope.() -> Unit) {
    DetailSheetFrame(onDismiss) {
        Text(title, style = HuecastType.title, color = Huecast.colors.text, modifier = Modifier.padding(bottom = Tokens.Space.sm))
        content()
        if (help != null) Text(help, style = HuecastType.small, color = Huecast.colors.textSecondary, modifier = Modifier.padding(top = Tokens.Space.md))
    }
}
