package jp.ac.memorymart2.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.ac.memorymart2.BuildConfig
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*

@Composable
fun Account(model: MartModel, user: Session.Ready, posts: Int?) {
    var dialog by remember { mutableIntStateOf(0) }
    val busy by model.busy.collectAsStateWithLifecycle()
    var name by remember(user) { mutableStateOf(user.name) }
    var erase by remember { mutableStateOf(false) }
    var stats by remember { mutableStateOf<Pair<Int,Int>?>(null) }
    val version by model.version.collectAsStateWithLifecycle()
    LaunchedEffect(version,posts) {
        if (posts == null) return@LaunchedEffect
        attempt { model.repo.ownCount() to model.repo.cartCount() }
            .onSuccess { stats = it }.onFailure { model.message.value = failureMessage(it) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Panel {
            Text(user.name, style = MaterialTheme.typography.titleLarge)
            stats?.let { Text(stringResource(R.string.stats, it.first, it.second), color = Muted,
                style = MaterialTheme.typography.bodyMedium) }
        }
        Column(Modifier.fillMaxWidth()) {
            listOf(R.string.rename, R.string.about, R.string.rules, R.string.end).forEachIndexed { index, id ->
                if (index > 0) Hairline()
                Row(Modifier.fillMaxWidth().clickable(role = Role.Button) {
                    if (id == R.string.rename) name = user.name
                    erase = false
                    dialog = id
                }.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    AccountIcon(id)
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(id), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                        color = if (id == R.string.end) Alert else Ink)
                    Chevron()
                }
            }
        }
        Text(stringResource(R.string.mine), style = MaterialTheme.typography.titleLarge)
    }
    if (dialog == 0) return
    val action = dialog == R.string.rename || dialog == R.string.end
    AlertDialog(onDismissRequest = { if (!busy) dialog = 0 },
        title = { Text(stringResource(dialog)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (dialog) {
                    R.string.end -> {
                        Text(stringResource(R.string.end_note))
                        Text(stringResource(R.string.end_warning),color = Alert)
                        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ControlShape)
                            .toggleable(erase, role = Role.Checkbox) { erase = it },
                            verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(erase,null)
                            Text(stringResource(R.string.erase),Modifier.padding(start = 8.dp))
                        }
                        AnimatedVisibility(erase, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) { Text(stringResource(R.string.deleting), color = Alert) }
                    }
                    R.string.rename -> Field(name,R.string.name,20) { name = it }
                    R.string.rules -> Text(stringResource(R.string.rules_body))
                    R.string.about -> {
                        Brand()
                        Text(stringResource(R.string.about_note))
                        Text(stringResource(R.string.version,BuildConfig.VERSION_NAME))
                    }
                }
                if (busy) LinearProgressIndicator()
            }
        },
        confirmButton = {
            SolidButton({
                when (dialog) {
                    R.string.rename -> model.rename(user.id,name,false)
                    R.string.end -> model.end(erase)
                }
                dialog = 0
            },enabled = !busy && (dialog != R.string.rename || validNickname(name))) {
                Text(stringResource(when (dialog) {
                    R.string.rename -> R.string.save
                    R.string.end -> R.string.end
                    else -> R.string.close
                }))
            }
        },
        dismissButton = {
            if (action) SecondaryButton({ dialog = 0 },enabled = !busy) { Text(stringResource(R.string.cancel)) }
        })
}

@Composable
fun OwnerActions(model: MartModel, row: Memory, back: () -> Unit, edit: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val busy by model.busy.collectAsStateWithLifecycle()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondaryButton({ confirm = true },enabled = !busy) { Text(stringResource(R.string.delete),color = Alert) }
        Box(Modifier.weight(1f)) { PrimaryButton(R.string.edit,!busy,edit) }
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.delete_title)) },
        text = { Text(stringResource(R.string.deleting)) },
        confirmButton = {
            SolidButton({
                confirm = false
                model.action {
                    model.repo.remove(row)
                    back()
                }
            }) { Text(stringResource(R.string.delete)) }
        },dismissButton = { SecondaryButton({ confirm = false }) { Text(stringResource(R.string.cancel)) } })
}


@Composable
private fun AccountIcon(id: Int) {
    if (id == R.string.rename) return Glyph(Tab.Me, Muted)
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24
        val color = if (id == R.string.end) Alert else Muted
        fun line(a: Int, b: Int, c: Int, d: Int) =
            drawLine(color, Offset(a*u,b*u), Offset(c*u,d*u), 1.6f*u)
        when (id) {
            R.string.about -> {
                drawCircle(color, 9*u, style = Stroke(1.6f*u))
                drawCircle(color, u, Offset(12*u,8*u))
                line(12,11,12,17)
            }
            R.string.rules -> for (y in listOf(6,12,18)) {
                line(3,y,5,y)
                line(8,y,21,y)
            }
            else -> {
                line(4,4,4,20)
                line(4,4,12,4)
                line(4,20,12,20)
                line(9,12,21,12)
                line(16,7,21,12)
                line(16,17,21,12)
            }
        }
    }
}
