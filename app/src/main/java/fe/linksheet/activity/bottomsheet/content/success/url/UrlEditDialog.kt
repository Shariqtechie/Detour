package fe.linksheet.activity.bottomsheet.content.success.url

import android.content.res.Configuration
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.linksheet.compose.theme.DialogTitleStyle
import fe.linksheet.R

/**
 * Edits the url the sheet shows in a popup of its own. The sheet under it does not move: the popup
 * is a separate window that fits the keyboard, so the field and its buttons are always on screen.
 */
@Composable
fun UrlEditDialog(
    url: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    // The cursor starts at the end of the url, which is where an edit usually goes
    var field by remember { mutableStateOf(TextFieldValue(url, selection = TextRange(url.length))) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    val trimmed = field.text.trim()
    val valid = isHttpUrl(trimmed)
    // Text was typed: a tap outside must not throw it away. Back and Cancel still close the popup.
    val changed = field.text != url

    fun close() {
        keyboard?.hide()
        onDismiss()
    }

    fun done() {
        keyboard?.hide()
        if (trimmed == url) onDismiss() else onApply(trimmed)
    }

    Dialog(
        onDismissRequest = {
            keyboard?.hide()
            onDismiss()
        },
        properties = DialogProperties(
            dismissOnClickOutside = !changed,
            decorFitsSystemWindows = false,
            usePlatformDefaultWidth = false,
        ),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // The dialog window does not fit system windows itself, so the keyboard inset is
                // applied here. This keeps the popup centred in the space above the keyboard.
                .imePadding()
                // The window covers the whole screen, so the room that the bars and the display
                // cutout take on the sides is given back here. Without it the popup is cut off at
                // the notch when the phone is in landscape.
                .windowInsetsPadding(
                    WindowInsets.systemBars
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Horizontal)
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val landscape =
                LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val statusBar = with(LocalDensity.current) {
                WindowInsets.statusBars.getTop(this).toDp()
            }
            // The room the popup may use: the window above the keyboard, minus the status bar
            val boxHeight = maxHeight
            val availableHeight = (boxHeight - statusBar).coerceAtLeast(0.dp)
            // Landscape, or too little room for the title, the field and the buttons. In both
            // cases the title goes and the buttons move next to the field, so the url stays visible
            val compact = landscape || availableHeight < 320.dp
            // The surface padding is the first thing to shrink when the room gets very small
            val contentPadding = when {
                !compact -> 24.dp
                availableHeight < 200.dp -> 8.dp
                else -> 16.dp
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (compact) Modifier.heightIn(max = availableHeight) else Modifier
                    ),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                if (compact) {
                    // Field on the left, Done over Cancel on the right. The field takes the whole
                    // height of the row and never drops below two lines.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(contentPadding),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        OutlinedTextField(
                            value = field,
                            onValueChange = { field = it },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .focusRequester(focusRequester),
                            minLines = 2,
                            maxLines = Int.MAX_VALUE,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (valid) done() },
                            ),
                        )

                        Column(
                            modifier = Modifier.align(Alignment.CenterVertically),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                enabled = valid,
                                onClick = { done() },
                            ) {
                                Text(stringResource(R.string.generic__button_text_done))
                            }

                            TextButton(onClick = { close() }) {
                                Text(stringResource(R.string.generic__button_text_cancel))
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(contentPadding),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.edit_link),
                            style = DialogTitleStyle,
                        )

                        // The whole url wraps; a very long one scrolls inside the field, never sideways
                        OutlinedTextField(
                            value = field,
                            onValueChange = { field = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .focusRequester(focusRequester),
                            minLines = if (boxHeight < 360.dp) 1 else 3,
                            maxLines = Int.MAX_VALUE,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (valid) done() },
                            ),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        ) {
                            TextButton(onClick = { close() }) {
                                Text(stringResource(R.string.generic__button_text_cancel))
                            }

                            Button(
                                enabled = valid,
                                onClick = { done() },
                            ) {
                                Text(stringResource(R.string.generic__button_text_done))
                            }
                        }
                    }
                }
            }

            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
                keyboard?.show()
            }
        }
    }
}

private fun isHttpUrl(value: String): Boolean {
    if (value.isEmpty()) return false

    return runCatching {
        val uri = Uri.parse(value)
        (uri.scheme == "http" || uri.scheme == "https") && !uri.host.isNullOrEmpty()
    }.getOrDefault(false)
}
