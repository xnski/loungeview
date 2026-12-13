package io.github.jqssun.airplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.jqssun.airplay.R

object TvColors {
    val bg = Color(0xFF14171A)
    val row = Color(0xFF1D2225)
    val raised = Color(0xFF272D31)
    val ink = Color(0xFFE8ECEE)
    val sub = Color(0xFFA7B1B6)
    val accent = Color(0xFFCDEB3A)
    val onAccent = Color(0xFF1B2406)
    val accentOnLight = Color(0xFF6B8A00)
    val subOnLight = Color(0xFF3B464B)
    val rings = listOf(0xFF171C1F, 0xFF1A2226, 0xFF1E2B31, 0xFF25383F, 0xFF305059, 0xFFCDEB3A).map { Color(it) }
}

// receives the explanation of whichever row has focus
val LocalRowHelp = staticCompositionLocalOf<(String) -> Unit> { {} }

@Composable
private fun RowBody(
    title: String, focused: Boolean, modifier: Modifier, idle: Color,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) TvColors.ink else idle)
            .then(modifier)
            .padding(horizontal = 21.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            title, Modifier.weight(1f), color = if (focused) TvColors.bg else TvColors.ink,
            fontSize = 18.sp, fontWeight = FontWeight.Medium
        )
        trailing()
    }
}

@Composable
fun TvSwitchRow(title: String, help: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val showHelp = LocalRowHelp.current
    RowBody(
        title, focused,
        Modifier
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) showHelp(help) }
            .toggleable(checked, remember { MutableInteractionSource() }, null, role = Role.Switch, onValueChange = onChange),
        TvColors.row
    ) {
        val track = when {
            checked && focused -> TvColors.accentOnLight
            checked -> TvColors.accent
            focused -> Color(0xFFA3ADB2)
            else -> Color(0xFF454D52)
        }
        Box(
            Modifier.size(40.dp, 22.dp).background(track, CircleShape).padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart
        ) { Box(Modifier.size(16.dp).background(if (checked && !focused) TvColors.onAccent else Color.White, CircleShape)) }
    }
}

@Composable
fun TvValueRow(
    title: String, help: String, value: String, onClick: () -> Unit,
    modifier: Modifier = Modifier, idle: Color = TvColors.row
) {
    var focused by remember { mutableStateOf(false) }
    val showHelp = LocalRowHelp.current
    RowBody(
        title, focused,
        modifier
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) showHelp(help) }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick),
        idle
    ) {
        Text(
            value, color = if (focused) TvColors.subOnLight else TvColors.sub, fontSize = 18.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 260.dp)
        )
    }
}

@Composable
fun TvButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier
            .clip(CircleShape)
            .background(if (focused) TvColors.ink else TvColors.raised)
            .then(modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(remember { MutableInteractionSource() }, null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp)
    ) { Text(label, color = if (focused) TvColors.bg else TvColors.ink, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun TvDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .width(400.dp)
                .heightIn(max = 480.dp)
                .background(TvColors.raised, RoundedCornerShape(16.dp))
                .padding(16.dp)
        ) {
            Text(
                title, color = TvColors.ink, fontSize = 22.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(start = 21.dp, top = 8.dp, bottom = 12.dp)
            )
            content()
        }
    }
}

// a row that shows its current value and opens the choices; customLabel adds a typed value
@Composable
fun <T> TvChoiceRow(
    title: String, help: String, value: T, options: List<Pair<T, String>>, onSelect: (T) -> Unit,
    customLabel: String? = null, onCustom: () -> Unit = {}, fallback: String = value.toString()
) {
    var open by remember { mutableStateOf(false) }
    TvValueRow(title, help, options.firstOrNull { it.first == value }?.second ?: fallback, { open = true })
    if (!open) return
    TvDialog(title, { open = false }) {
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocusUntilLanded() }
        val known = options.any { it.first == value }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEachIndexed { i, (key, label) ->
                val selected = key == value
                TvValueRow(
                    label, help, if (selected) "✓" else "", { open = false; onSelect(key) },
                    if (selected || (!known && i == 0)) Modifier.focusRequester(focus) else Modifier, Color.Transparent
                )
            }
            if (customLabel != null) {
                TvValueRow(customLabel, help, if (known) "" else "✓", { open = false; onCustom() }, idle = Color.Transparent)
            }
        }
    }
}

@Composable
fun TvEditDialog(
    title: String, initial: String, numeric: Boolean, valid: (String) -> Boolean,
    onDismiss: () -> Unit, onCommit: (String) -> Unit
) = TvDialog(title, onDismiss) {
    var field by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    val ok = valid(field.text)
    fun commit() { if (ok) { onDismiss(); onCommit(field.text) } }
    LaunchedEffect(Unit) { focus.requestFocusUntilLanded() }
    OutlinedTextField(
        value = field,
        onValueChange = { field = it },
        singleLine = true,
        isError = !ok,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text, imeAction = ImeAction.Done
        ),
        keyboardActions = KeyboardActions(onDone = { commit() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).focusRequester(focus)
    )
    Row(Modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        TvButton(stringResource(R.string.btn_ok), ::commit)
        TvButton(stringResource(R.string.btn_cancel), onDismiss)
    }
}

@Composable
fun TvTextRow(
    title: String, help: String, value: String, numeric: Boolean = false,
    valid: (String) -> Boolean = { it.isNotBlank() }, onCommit: (String) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    TvValueRow(title, help, value, { open = true })
    if (open) TvEditDialog(title, value, numeric, valid, { open = false }, onCommit)
}
