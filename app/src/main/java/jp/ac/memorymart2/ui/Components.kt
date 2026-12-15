package jp.ac.memorymart2.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.MartMessage
import jp.ac.memorymart2.ui.theme.*

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
fun PrimaryButton(id: Int, enabled: Boolean = true, onClick: () -> Unit) {
    SolidButton(onClick, Modifier.fillMaxWidth().heightIn(min = ButtonHeight), enabled) {
        Text(stringResource(id), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun SolidButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                content: @Composable RowScope.() -> Unit) {
    Button(onClick, modifier.heightIn(min = ButtonHeight), enabled, elevation = null, shape = ControlShape, content = content)
}

@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                    content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = ButtonHeight), enabled, shape = ControlShape, border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Paper, contentColor = Ink),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp), content = content)
}

@Composable
fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) PrimaryContainer else Paper,
        androidx.compose.animation.core.tween(200))
    Box(Modifier.height(ChipHeight).clip(ChipShape).background(background)
        .border(1.dp, if (selected) PrimaryContainerBorder else Line, ChipShape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) ChipText else Muted, style = Caption, maxLines = 1)
    }
}

@Composable
fun PriceTag(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.price), modifier.background(Shade, PriceShape)
        .padding(horizontal = 6.dp, vertical = 2.dp), color = Paper, style = TagStyle)
}

@Composable
fun Hairline() = HorizontalDivider(thickness = .5.dp, color = Line)

@Composable
fun Chevron() {
    Canvas(Modifier.size(16.dp)) {
        val u = size.width / 16
        val center = Offset(11*u, 8*u)
        drawLine(Muted, Offset(6*u, 3*u), center, 1.6f*u, StrokeCap.Round)
        drawLine(Muted, center, Offset(6*u, 13*u), 1.6f*u, StrokeCap.Round)
    }
}

@Composable
fun Header(title: Int, back: () -> Unit, enabled: Boolean = true,
           extra: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextButton(back, enabled = enabled) { Text(stringResource(R.string.back)) }
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        extra()
    }
}

@Composable
fun Feedback(id: Int, retry: (() -> Unit)? = null) = Feedback(MartMessage(id), retry)

@Composable
fun Feedback(message: MartMessage, retry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(message.id), color = Muted, textAlign = TextAlign.Center)
        message.debug?.let { Text(it, style = Caption, color = Muted) }
        if (retry != null) SecondaryButton(retry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Paper, unfocusedContainerColor = Paper,
    unfocusedBorderColor = Line, focusedBorderColor = Primary, focusedLabelColor = Muted, unfocusedLabelColor = Muted
)
