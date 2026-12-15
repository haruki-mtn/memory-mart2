package jp.ac.memorymart2.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import jp.ac.memorymart2.R
import jp.ac.memorymart2.ui.theme.*

fun Modifier.panel() = shadow(2.dp, CardShape, ambientColor = Ink.copy(.25f), spotColor = Ink.copy(.25f))
    .background(Paper, CardShape).border(1.dp, Line, CardShape).clip(CardShape)

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().panel().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
fun Primary(id: Int, enabled: Boolean = true, onClick: () -> Unit) {
    SolidButton(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled) {
        Text(stringResource(id), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun SolidButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                content: @Composable RowScope.() -> Unit) {
    Button(onClick, modifier, enabled, shape = ControlShape, content = content)
}

@Composable
fun SecondaryButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
                    content: @Composable RowScope.() -> Unit) {
    OutlinedButton(onClick, modifier, enabled, shape = ControlShape, border = BorderStroke(1.dp, Line),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Mist, contentColor = Ink),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp), content = content)
}

@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val background by animateColorAsState(if (selected) Ink else Mist)
    val foreground by animateColorAsState(if (selected) Paper else Ink)
    Box(Modifier.heightIn(min = 48.dp).padding(vertical = 4.dp)
        .clip(CircleShape).background(background).border(1.dp, if (selected) Ink else Line, CircleShape)
        .selectable(selected, role = Role.RadioButton, onClick = onClick)
        .padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = foreground, style = MaterialTheme.typography.labelLarge)
    }
}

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
    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        SecondaryButton(back, enabled = enabled) { Text(stringResource(R.string.back)) }
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        extra()
    }
}

@Composable
fun Feedback(id: Int, retry: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(id), color = Muted, textAlign = TextAlign.Center)
        if (retry != null) SecondaryButton(retry) { Text(stringResource(R.string.retry)) }
    }
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Paper, unfocusedContainerColor = Paper,
    unfocusedBorderColor = Line, focusedBorderColor = Ink
)
