package jp.ac.memorymart2.ui

import androidx.compose.animation.AnimatedVisibility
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
fun DefaultCover(category: String, modifier: Modifier) {
    Box(modifier.background(Mist).padding(10.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().border(1.dp, Line, ControlShape), contentAlignment = Alignment.Center) {
            Text(category.ifEmpty { stringResource(R.string.cover) }, color = Muted,
                fontSize = 18.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun Cover(repo: MartRepository, row: Memory, path: String?, modifier: Modifier, fit: Boolean = false) {
    var failed by remember(path) { mutableStateOf(false) }
    if (path == null || failed) DefaultCover(row.category, modifier)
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
    Column(Modifier.panel().clickable(role = Role.Button) { open(row.id) }) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Cover(repo, row, row.cover_thumb_path, Modifier.fillMaxSize())
            if (row.audio_path != null) Wave(Modifier.align(Alignment.TopEnd).padding(8.dp))
            if (row.is_hidden) Text(stringResource(R.string.review),
                Modifier.background(Alert).padding(6.dp), color = Paper)
        }
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(row.title, style = MaterialTheme.typography.titleMedium, minLines = 2,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
            val (time, n) = relative(row.created_at)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(row.profiles.nickname, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(stringResource(time, n), color = Muted, style = MaterialTheme.typography.bodySmall)
            }
            HorizontalDivider(color = Line)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.price), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.card_count, row.pickup_count), Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall, color = Muted)
                Chevron()
            }
        }
    }
}

@Composable
fun Wave(modifier: Modifier) {
    val desc = stringResource(R.string.voice)
    Row(modifier.background(Shade, CircleShape).padding(8.dp).semantics { contentDescription = desc },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(6, 12, 16, 9, 5).forEach { Box(Modifier.size(2.dp, it.dp).background(Paper, CircleShape)) }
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
        Tab.Bag -> Section.Bag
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
        Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (tab) {
                Tab.Home -> {
                    Brand()
                    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(ControlShape)
                        .background(Paper).border(1.dp, Line, ControlShape)
                        .clickable(role = Role.Button, onClick = search).padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Glyph(Tab.Search, Muted)
                        Text(stringResource(R.string.hint), Modifier.weight(1f).padding(horizontal = 10.dp),
                            color = Muted, style = MaterialTheme.typography.bodyMedium)
                        Chevron()
                    }
                }
                Tab.Search -> SearchField(term) { term = it }
                else -> Text(stringResource(tab.label), style = MaterialTheme.typography.headlineSmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        val bottom = LocalBarHeight.current + 16.dp
        PullToRefreshBox(list?.refreshing == true, { vm.load(repo, query, refresh = true) }, Modifier.weight(1f)) {
            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize(), state = grid,
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = bottom)) {
                if (feed) item(span = { GridItemSpan(2) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AnimatedVisibility(searching && term.isEmpty() && history.isNotEmpty()) {
                            LazyRow(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item { Text(stringResource(R.string.recent), color = Muted, fontSize = 12.sp) }
                                items(history) { previous ->
                                    SecondaryButton({ term = previous }, Modifier.widthIn(max = 210.dp)) {
                                        Text(previous, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                        Categories(category) { category = it }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { SectionLabel(if (popular) R.string.popular_en else R.string.arrivals) }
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
                    UiState.Loading -> items(6) { Box(Modifier.aspectRatio(.8f).background(Mist,CardShape)) }
                    UiState.Empty -> item(span = { GridItemSpan(2) }) {
                        Column(Modifier.padding(vertical = 30.dp)) {
                            Feedback(when {
                                tab == Tab.Bag -> R.string.empty_bag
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
