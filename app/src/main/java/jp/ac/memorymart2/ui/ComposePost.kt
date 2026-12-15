package jp.ac.memorymart2.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*

@Composable
fun ComposePost(model: MartModel, user: Session.Ready, id: String?, back: () -> Unit,
                done: (String,String) -> Unit) {
    val busy by model.busy.collectAsStateWithLifecycle()
    val repo = model.repo
    var retry by remember { mutableIntStateOf(0) }
    val state by produceState<UiState<Draft>>(UiState.Loading, id, retry) {
        value = UiState.Loading
        value = attempt {
            when {
                id != null -> repo.detail(id).also { require(it.author_id == user.id) }.toDraft()
                else -> {
                    model.finishSaving()
                    if (repo.ownCount() >= repo.limits.max_posts_per_user) null else repo.readDraft()
                }
            }
        }.fold({ it?.let { draft -> UiState.Content(draft) } ?: UiState.Empty },
            { UiState.Error(failureMessage(it)) })
    }
    val scroll = rememberScrollState()
    val media = remember { PostMedia() }
    Column(Modifier.fillMaxSize().background(Paper).navigationBarsPadding().imePadding()) {
        if (id == null) PostHeader(media.hasSelection, busy, back)
        else {
            BackHandler(busy) {}
            Header(R.string.edit, back, enabled = !busy)
        }
        if (scroll.canScrollBackward) Hairline()
        when (val result = state) {
            UiState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            UiState.Empty -> Feedback(R.string.limit)
            is UiState.Error -> Feedback(result.reason) { retry++ }
            is UiState.Content -> PostForm(scroll,model,id,result.data,media,done)
        }
    }
}

private class PostMedia {
    var cover by mutableStateOf<Uri?>(null)
    var extras by mutableStateOf(emptyList<Uri>())
    var voice by mutableStateOf<Voice?>(null)
    val hasSelection get() = cover != null || extras.isNotEmpty() || voice != null
}

@Composable
internal fun PostHeader(hasMedia: Boolean, busy: Boolean, back: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    fun close() {
        if (busy) return
        if (hasMedia) confirm = true else back()
    }
    BackHandler { close() }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(::close, enabled = !busy) {
            Icon(Icons.Filled.Close, stringResource(R.string.close))
        }
        Text(stringResource(R.string.post_title), style = Heading)
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        text = { Text(stringResource(R.string.discard_media)) },
        confirmButton = { TextButton({ confirm = false; back() }) { Text(stringResource(R.string.close)) } },
        dismissButton = { TextButton({ confirm = false }) { Text(stringResource(R.string.keep_editing)) } }
    )
}

@Composable
private fun ColumnScope.PostForm(scroll: ScrollState, model: MartModel, id: String?, initial: Draft, media: PostMedia, done: (String,String) -> Unit) {
    val context = LocalContext.current
    val repo = model.repo
    val busy by model.busy.collectAsStateWithLifecycle()
    var data by remember { mutableStateOf(initial) }
    var recording by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    val max = repo.limits.max_extra_images.coerceIn(0,4)
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { if (it != null) media.cover = it }
    val pickMany = rememberLauncherForActivityResult(PickMultipleVisualMedia(max.coerceAtLeast(2))) {
        media.extras = (media.extras+it).distinct().take(max)
    }
    val request = PickVisualMediaRequest(PickVisualMedia.ImageOnly)
    fun change(value: Draft) {
        data = value
        if (id == null) model.autosave(value)
    }
    if (busy) {
        Column(Modifier.fillMaxWidth().padding(24.dp),verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(stringResource(R.string.posting))
            LinearProgressIndicator(progress = { progress },modifier = Modifier.fillMaxWidth())
        }
        return
    }
    Column(Modifier.weight(1f).verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (id == null) Panel {
            Text(stringResource(R.string.cover), style = SectionStyle)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Box(Modifier.size(104.dp).clip(ImageShape)) {
                    if (media.cover == null) DefaultCover(data.category, Modifier.fillMaxSize())
                    else AsyncImage(media.cover, stringResource(R.string.cover), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column {
                    SecondaryButton({ pick.launch(request) }) { Text(stringResource(R.string.choose)) }
                    AnimatedVisibility(media.cover != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                        SecondaryButton({ media.cover = null }) { Text(stringResource(R.string.remove)) }
                    }
                }
            }
            Text(stringResource(R.string.cover_hint), color = Muted, style = Caption)
            if (max > 0) {
                Hairline()
                Text(stringResource(R.string.extras, media.extras.size, max), style = SectionStyle)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(media.extras, key = { it.toString() }) { uri ->
                        Box(Modifier.size(96.dp).clip(ImageShape).clickable(role = Role.Button) {
                            media.extras = media.extras - uri
                        }) {
                            AsyncImage(uri, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Text(stringResource(R.string.remove), Modifier.align(Alignment.BottomCenter)
                                .fillMaxWidth().background(Shade).padding(4.dp), color = Paper,
                                style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
                        }
                    }
                    if (media.extras.size < max) item {
                        Box(Modifier.size(96.dp).clip(ImageShape).drawBehind {
                            val radius = ImageRadius.toPx()
                            drawRoundRect(Line, cornerRadius = CornerRadius(radius),
                                style = Stroke(2.dp.toPx(), pathEffect = dash()))
                        }.clickable(role = Role.Button) { pickMany.launch(request) },
                            contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Glyph(Tab.Put)
                                Text(stringResource(R.string.add_photo), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        } else Text(stringResource(R.string.edit_note), color = Muted)
        Panel {
            Hairline()
            Field(data.title, R.string.title, 40) { change(data.copy(title = it)) }
            Field(data.body, R.string.body, 1000, 4) { change(data.copy(body = it)) }
            Text(stringResource(R.string.category), style = SectionStyle)
            Categories(data.category, false) { change(data.copy(category = it)) }
            Field(data.year, R.string.year, 4) { if (it.all(Char::isDigit)) change(data.copy(year = it)) }
            Field(data.location, R.string.location, 40) { change(data.copy(location = it)) }
            Field(data.tags, R.string.tags, 200) { change(data.copy(tags = it)) }
        }
        if (id == null) Panel {
            Hairline()
            VoiceInput(repo.limits.audio_max_seconds, media.voice, recording) { audio, on ->
                media.voice = audio
                recording = on
            }
        }
        Text(stringResource(R.string.note),style = Caption,color = Muted)
        if (data.title.isNotBlank() && data.category.isNotBlank() && !data.valid()) Feedback(R.string.invalid)
    }
    Hairline()
    Box(Modifier.background(Paper).padding(16.dp)) {
        PrimaryButton(if (id == null) R.string.submit else R.string.save,data.valid() && !recording && !busy) {
            progress = 0f
            model.action {
                val memoryId = if (id == null) {
                    model.finishSaving()
                    val created = repo.publish(context.contentResolver,data,media.cover,media.extras,media.voice) { progress = it }
                    attempt { repo.saveDraft(null) }
                    media.voice?.file?.delete()
                    created
                } else {
                    repo.edit(id,data)
                    id
                }
                model.changed()
                done(memoryId,data.title.trim())
            }
        }
    }
}

@Composable
fun Field(value: String, label: Int, max: Int, lines: Int = 1, change: (String) -> Unit) {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val imeBottom = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(focused, imeBottom) {
        if (focused && imeBottom > 0) requester.bringIntoView()
    }
    OutlinedTextField(value,{ if (it.characters() <= max) change(it) },
        Modifier.fillMaxWidth().bringIntoViewRequester(requester).onFocusChanged { focused = it.isFocused },
        singleLine = lines == 1, minLines = lines,
        label = { Text(stringResource(label), style = Caption) }, shape = ControlShape, colors = fieldColors())
}

@Composable
fun Slip(title: String, thanks: Int) {
    Column(Modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),horizontalAlignment = Alignment.CenterHorizontally) {
        Brand()
        SectionLabel(R.string.receipt)
        DashedLine()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title,Modifier.weight(1f),fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.price),fontFamily = FontFamily.Monospace,style = Heading)
        }
        DashedLine()
        Text(stringResource(thanks),color = Ink,fontWeight = FontWeight.Bold)
        Canvas(Modifier.size(160.dp,30.dp)) {
            var x = 0f
            var i = 0
            while (x < size.width) {
                val width = (1+((title.hashCode().ushr(i%24))%3))*density
                drawRect(Ink,topLeft = androidx.compose.ui.geometry.Offset(x,0f),
                    size = androidx.compose.ui.geometry.Size(width,size.height))
                x += width + (i++ % 2+1)*density
            }
        }
    }
}

@Composable
fun ReceiptPage(title: String, next: () -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding().background(Paper).verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center) {
        Slip(title,R.string.thanks)
        Spacer(Modifier.height(30.dp))
        PrimaryButton(R.string.view,onClick = next)
    }
}


private fun androidx.compose.ui.graphics.drawscope.DrawScope.dash() =
    PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))

@Composable
private fun DashedLine() {
    Canvas(Modifier.fillMaxWidth().height(1.dp)) {
        drawLine(Muted, Offset(0f, center.y), Offset(size.width, center.y), pathEffect = dash())
    }
}
