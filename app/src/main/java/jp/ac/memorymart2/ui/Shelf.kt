package jp.ac.memorymart2.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.launch
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun DefaultCover(category: String, modifier: Modifier, id: String = "") {
    val seed = (category + "/" + id).hashCode().ushr(1)
    Canvas(modifier.background(Covers[seed % Covers.size])) {
        val unit = size.minDimension / 10
        val line = 1.5.dp.toPx()
        when (seed / Covers.size % 3) {
            0 -> for (i in 1..4) drawCircle(PrimaryBright, i * unit, style = Stroke(line))
            1 -> for (i in 0..6) drawLine(PrimaryBright,
                Offset(unit * (1 + i), unit * 7), Offset(unit * (3 + i), unit * 3), line)
            else -> for (i in 2..8) for (j in 2..8)
                drawCircle(PrimaryBright, line, Offset(i * unit, j * unit))
        }
    }
}

@Composable
fun Cover(repo: MartRepository, row: Memory, path: String?, modifier: Modifier, fit: Boolean = false) {
    var failed by remember(path) { mutableStateOf(false) }
    if (path == null || failed) DefaultCover(row.category, modifier, row.id)
    else AsyncImage(repo.url(path), row.title, modifier.background(Mist),
        contentScale = if (fit) ContentScale.Fit else ContentScale.Crop,
        onError = { failed = true })
}

@Composable
fun Categories(value: String, includeAll: Boolean = true, select: (String) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(categories.keys.drop(if (includeAll) 0 else 1)) { code ->
            Chip(stringResource(categories.getValue(code)), value == code) { select(code) }
        }
    }
}

@Composable
private fun Tile(repo: MartRepository, row: Memory, open: (String) -> Unit) {
    val (time, n) = relative(row.created_at)
    MemoryCard(row.title, row.profiles.nickname, stringResource(time, n), row.pickup_count,
        row.audio_path != null, row.is_hidden, { open(row.id) }) {
        Cover(repo, row, row.cover_thumb_path, Modifier.fillMaxSize())
    }
}

@Composable
fun MemoryCard(title: String, author: String, time: String, count: Int, audio: Boolean,
               hidden: Boolean, open: () -> Unit, image: @Composable () -> Unit) {
    Column(Modifier.clickable(role = Role.Button, onClick = open)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(ImageShape)) {
            image()
            PriceTag(Modifier.align(Alignment.BottomStart).padding(6.dp))
            if (audio) Wave(Modifier.align(Alignment.BottomEnd).padding(8.dp))
            if (hidden) Text(stringResource(R.string.review), Modifier.background(Alert).padding(6.dp), color = Paper)
        }
        Text(title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(author, Modifier.weight(1f), style = Caption, color = Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(time, color = Muted, style = Caption)
            Glyph(Tab.Cart, Muted, sizeDp = 14.dp)
            Text(stringResource(R.string.card_count, count), color = Muted, style = Caption)
        }
    }
}

@Composable
fun Wave(modifier: Modifier) {
    val desc = stringResource(R.string.voice)
    Canvas(modifier.size(22.dp).semantics { contentDescription = desc }) {
        listOf(6,12,16,9,5).forEachIndexed { i, h ->
            val x = (3 + 4*i).dp.toPx()
            val a = Offset(x, center.y - h.dp.toPx()/2)
            val b = Offset(x, center.y + h.dp.toPx()/2)
            drawLine(Ink.copy(.3f), a, b, 3.dp.toPx(), StrokeCap.Round)
            drawLine(Paper, a, b, 2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
internal fun SearchField(term: String, autoFocus: Boolean = false, onSearch: () -> Unit = {}, change: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    OutlinedTextField(term, { change(it.take(80).replace('\n', ' ')) },
        Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
        shape = ControlShape, colors = fieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { manager.clearFocus(); keyboard?.hide(); onSearch() }),
        placeholder = { Text(stringResource(R.string.hint), style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Glyph(Tab.Search, Muted) },
        trailingIcon = {
            if (term.isNotEmpty()) IconButton({ change("") }) {
                Icon(Icons.Filled.Close, stringResource(R.string.clear), tint = Muted)
            }
        })
}

@Composable
internal fun RecentSearches(
    history: List<String>, search: (String) -> Unit, remove: (String) -> Unit, clear: () -> Unit
) {
    if (history.isEmpty()) return
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.recent), Modifier.weight(1f), style = SectionStyle, color = Ink)
            TextButton(clear, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.clear_history), style = Caption, color = Primary)
            }
        }
        history.forEachIndexed { index, word ->
            if (index > 0) Hairline()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { search(word) },
                verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(20.dp)) {
                    val stroke = 1.6.dp.toPx()
                    drawCircle(InkMuted, 8.dp.toPx(), style = Stroke(stroke))
                    drawLine(InkMuted, center, center - Offset(0f, 4.dp.toPx()), stroke, StrokeCap.Round)
                    drawLine(InkMuted, center, center + Offset(3.dp.toPx(), 2.dp.toPx()), stroke, StrokeCap.Round)
                }
                Text(word, Modifier.weight(1f).padding(start = 12.dp), color = Ink, fontSize = 15.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton({ remove(word) }, Modifier.size(48.dp)) {
                    Icon(Icons.Filled.Close, stringResource(R.string.remove_search, word),
                        Modifier.size(18.dp), tint = Muted)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Shelf(model: MartModel, user: Session.Ready, tab: Tab, autoFocus: Boolean, snackbar: SnackbarHostState,
          search: () -> Unit, open: (String) -> Unit, create: () -> Unit) {
    val repo = model.repo
    val vm = viewModel<CatalogModel>(key = tab.name)
    val state by vm.state.collectAsStateWithLifecycle()
    val revision by model.version.collectAsStateWithLifecycle()
    val feed = tab == Tab.Home || tab == Tab.Search
    val searching = tab == Tab.Search
    var term by rememberSaveable { mutableStateOf("") }
    var applied by rememberSaveable { mutableStateOf("") }
    val history by repo.history.collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    val manager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val deleted = stringResource(R.string.history_deleted)
    val undo = stringResource(R.string.undo)
    fun dismissKeyboard() {
        manager.clearFocus()
        keyboard?.hide()
    }
    fun updateHistory(edit: (List<String>) -> List<String>) {
        scope.launch {
            attempt { repo.updateHistory(edit) }.onFailure { model.message.value = failureMessage(it) }
        }
    }
    fun submit(word: String) {
        applied = word.trim()
        val value = applied
        if (value.isNotEmpty()) updateHistory { listOf(value) + it }
    }
    var category by rememberSaveable { mutableStateOf("") }
    var popular by rememberSaveable { mutableStateOf(false) }
    val section = when (tab) {
        Tab.Cart -> Section.Cart
        Tab.Me -> Section.Own
        else -> Section.Feed
    }
    val query = if (feed) Query(section,category,if (searching) applied else "",popular) else Query(section)
    val grid = rememberLazyGridState()
    LaunchedEffect(searching,term) {
        if (searching && term.trim() != applied) {
            if (term.isNotBlank()) delay(400)
            if (term.trim() != applied) submit(term)
        }
    }
    val cartVersion by repo.cartVersion.collectAsStateWithLifecycle()
    LaunchedEffect(tab,query,revision,cartVersion) { vm.load(repo,query) }
    LaunchedEffect(tab,query) { grid.scrollToItem(0) }
    val list = (state as? UiState.Content)?.data
    val error = (state as? UiState.Error)?.reason ?: list?.error
    LaunchedEffect(error) {
        if (error?.id == R.string.expired) model.sessionExpired()
    }
    Column(Modifier.fillMaxSize().padding(top = 16.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (tab) {
                Tab.Home -> {
                    Row(Modifier.fillMaxWidth().height(40.dp).clip(ControlShape)
                        .background(Mist)
                        .clickable(role = Role.Button, onClick = search).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Glyph(Tab.Search, Muted)
                        Text(stringResource(R.string.hint), Modifier.weight(1f).padding(horizontal = 10.dp),
                            color = Muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Tab.Search -> SearchField(term, autoFocus, { submit(term) }) { term = it }
                else -> Text(stringResource(tab.label), style = MaterialTheme.typography.headlineSmall)
            }
        }
        Spacer(Modifier.height(8.dp))
        if (grid.canScrollBackward) Hairline()
        val bottom = LocalBarHeight.current + 16.dp
        PullToRefreshBox(list?.refreshing == true, { vm.load(repo, query, refresh = true) }, Modifier.weight(1f)) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), state = grid,
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = bottom)) {
                if (feed) item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (searching && term.isEmpty()) {
                            RecentSearches(history, search = { word ->
                                dismissKeyboard()
                                term = word
                                submit(word)
                            }, remove = { word ->
                                updateHistory { it - word }
                            }, clear = {
                                scope.launch {
                                    val previous = attempt { repo.updateHistory { emptyList() } }
                                        .getOrElse { model.message.value = failureMessage(it); return@launch }
                                    if (snackbar.showSnackbar(deleted, undo, duration = SnackbarDuration.Short)
                                        == SnackbarResult.ActionPerformed) {
                                        updateHistory { it + previous }
                                    }
                                }
                            })
                        }
                        Categories(category) { category = it }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { if (!searching && !popular) SectionLabel(R.string.arrivals) }
                            Chip(stringResource(R.string.newest), !popular) { popular = false }
                            Chip(stringResource(R.string.popular), popular) { popular = true }
                        }
                    }
                }
                if (tab == Tab.Me) item(span = { GridItemSpan(2) }) {
                    Account(model,user,if (state == UiState.Empty) 0 else list?.rows?.size)
                }
                if (list?.error != null) item(span = { GridItemSpan(2) }) {
                    Feedback(list.error) { vm.load(repo,query,more = list.next != null) }
                }
                when (val result = state) {
                    UiState.Loading -> items(6) { Skeleton() }
                    UiState.Empty -> item(span = { GridItemSpan(2) }) {
                        Column(Modifier.padding(vertical = 30.dp)) {
                            Feedback(when {
                                tab == Tab.Cart -> R.string.empty_cart
                                searching || query.category.isNotEmpty() -> R.string.no_matches
                                else -> R.string.empty
                            })
                            if (!searching) PrimaryButton(R.string.put,onClick = create)
                        }
                    }
                    is UiState.Error -> item(span = { GridItemSpan(2) }) {
                        Feedback(result.reason) { vm.load(repo,query) }
                    }
                    is UiState.Content -> {
                        val data = result.data
                        items(data.rows,key = { it.id }) { row ->
                            Tile(repo, row) { id ->
                                if (searching) dismissKeyboard()
                                open(id)
                            }
                        }
                        if (data.next != null && data.error == null) item(span = { GridItemSpan(2) }) {
                            LaunchedEffect(data.next,query) { vm.load(repo,query,more = true) }
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun Skeleton() {
    val alpha by rememberInfiniteTransition().animateFloat(.91f, 1f,
        infiniteRepeatable(tween(1000), RepeatMode.Reverse))
    Box(Modifier.aspectRatio(1f).background(Mist.copy(alpha), ImageShape))
}
