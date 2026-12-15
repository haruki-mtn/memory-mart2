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
internal fun SearchField(term: String, change: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    val manager = LocalFocusManager.current
    LaunchedEffect(Unit) { focus.requestFocus() }
    OutlinedTextField(term, { change(it.take(80).replace('\n', ' ')) },
        Modifier.fillMaxWidth().focusRequester(focus), singleLine = true,
        shape = ControlShape, colors = fieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { manager.clearFocus() }),
        placeholder = { Text(stringResource(R.string.hint), style = MaterialTheme.typography.bodyMedium) },
        leadingIcon = { Glyph(Tab.Search, Muted) },
        trailingIcon = {
            if (term.isNotEmpty()) SecondaryButton({ change("") }, Modifier.padding(end = 8.dp)) {
                Text(stringResource(R.string.clear))
            }
        })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Shelf(model: MartModel, user: Session.Ready, tab: Tab, search: () -> Unit, open: (String) -> Unit, create: () -> Unit) {
    val repo = model.repo
    val vm = viewModel<CatalogModel>(key = tab.name)
    val state by vm.state.collectAsStateWithLifecycle()
    val revision by model.version.collectAsStateWithLifecycle()
    val feed = tab == Tab.Home || tab == Tab.Search
    val searching = tab == Tab.Search
    var term by rememberSaveable { mutableStateOf("") }
    var applied by rememberSaveable { mutableStateOf("") }
    var history by remember { mutableStateOf(emptyList<String>()) }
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
        if (searching) {
            history = attempt { repo.history() }.getOrDefault(emptyList())
            if (term.isNotBlank()) delay(400)
            applied = term.trim()
            if (applied.isNotEmpty()) attempt { repo.rememberTerm(applied) }
        }
    }
    LaunchedEffect(tab,query,revision) { vm.load(repo,query) }
    LaunchedEffect(tab,query) { grid.scrollToItem(0) }
    val list = (state as? UiState.Content)?.data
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
                Tab.Search -> SearchField(term) { term = it }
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
                        AnimatedVisibility(searching && term.isEmpty() && history.isNotEmpty(), enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
                            LazyRow(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Text(stringResource(R.string.recent), color = Muted, style = Caption) }
                                items(history) { previous ->
                                    SecondaryButton({ term = previous }, Modifier.widthIn(max = 210.dp)) {
                                        Text(previous, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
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
                        items(data.rows,key = { it.id }) { Tile(repo,it,open) }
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
