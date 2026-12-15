package jp.ac.memorymart2.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*
import kotlinx.coroutines.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickupActions(model: MartModel, row: Memory, selected: Boolean, update: (Boolean,Int) -> Unit) {
    val haptic = LocalHapticFeedback.current
    val busy by model.busy.collectAsStateWithLifecycle()
    val flight = remember { Animatable(0f) }
    var show by remember { mutableStateOf(false) }
    var count by remember(row) { mutableIntStateOf(row.pickup_count) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (selected) {
            Row(Modifier.fillMaxWidth().heightIn(min = 54.dp),verticalAlignment = Alignment.CenterVertically) {
                Glyph(Tab.Cart, Primary, filled = true)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.taken),Modifier.weight(1f).border(1.dp, Primary, ControlShape).padding(14.dp),
                    color = Primary, textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold)
                TextButton({
                    model.action {
                        update(false,(count-1).coerceAtLeast(0))
                        attempt { model.repo.putBack(row.id) }.onFailure {
                            update(true,count)
                            throw it
                        }
                        count = (count-1).coerceAtLeast(0)
                    }
                },enabled = !busy) { Text(stringResource(R.string.return_item), style = Caption) }
            }
        } else PrimaryButton(R.string.take,!busy) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            model.action {
                update(true,count+1)
                val result = coroutineScope {
                    val network = async { attempt { model.repo.pick(row.id) } }
                    flight.snapTo(0f)
                    flight.animateTo(1f,tween(500))
                    network.await()
                }
                result.onSuccess {
                    count = it
                    update(true,it)
                    show = true
                }.onFailure {
                    update(false,count)
                    throw it
                }
            }
        }
        val distance = maxWidth / 2 - 12.dp
        if (flight.value > 0f && flight.value < 1f) {
            val f = flight.value
            Cover(model.repo,row,row.cover_thumb_path,Modifier.align(Alignment.Center)
                .offset(x = -distance*f, y = (-120*(1-f)).dp)
                .size((60-54*f).dp).graphicsLayer { rotationZ = 20f*f }.clip(ImageShape))
        }
    }
    if (show) {
        val receipt = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        LaunchedEffect(Unit) {
            delay(2300)
            receipt.hide()
            show = false
        }
        ModalBottomSheet(onDismissRequest = { show = false }, sheetState = receipt,
            contentWindowInsets = { WindowInsets(0) }, shape = SheetShape, containerColor = Paper) {
            Box(Modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Slip(row.title, R.string.purchase)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Report(model: MartModel,id: String,back: () -> Unit) {
    var sheet by remember { mutableStateOf(false) }
    val busy by model.busy.collectAsStateWithLifecycle()
    SecondaryButton({ sheet = true }) { Text(stringResource(R.string.report),color = Muted) }
    if (sheet) ModalBottomSheet(onDismissRequest = { if (!busy) sheet = false },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true,
            confirmValueChange = { it != SheetValue.Hidden || !model.busy.value }),
        contentWindowInsets = { WindowInsets(0) }, shape = SheetShape, containerColor = Paper) {
        var reason by remember { mutableStateOf("") }
        var more by remember { mutableStateOf("") }
        Column(Modifier.navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.report_title),style = Heading)
            mapOf("inappropriate" to R.string.inappropriate,"privacy" to R.string.personal,
                "spam" to R.string.spam,"other" to R.string.other).forEach { (code,label) ->
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(ControlShape)
                    .background(if (reason == code) PrimaryContainer else Paper)
                    .border(1.dp, if (reason == code) PrimaryContainerBorder else Line, ControlShape)
                    .selectable(reason == code, role = Role.RadioButton) { reason = code }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(reason == code,null)
                    Text(stringResource(label),Modifier.padding(start = 12.dp))
                }
            }
            Field(more,R.string.more,200,2) { more = it }
            PrimaryButton(R.string.send_report,reason.isNotEmpty() && !busy) {
                model.action {
                    model.message.value = model.repo.report(id,reason,more)
                    sheet = false
                    back()
                }
            }
        }
    }
}
