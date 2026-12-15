package jp.ac.memorymart2.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.*
import jp.ac.memorymart2.R
import jp.ac.memorymart2.data.*
import jp.ac.memorymart2.ui.theme.*

data class Record(val memory: Memory, val picked: Boolean)

@Composable
fun Details(model: MartModel, user: Session.Ready, id: String, back: () -> Unit, edit: (String) -> Unit) {
    val vm = viewModel<ScreenModel<Record>>()
    val state by vm.state.collectAsStateWithLifecycle()
    val version by model.version.collectAsStateWithLifecycle()
    fun load() = vm.load {
        val memory = model.repo.detail(id)
        Record(memory, memory.author_id != user.id && model.repo.picked(id))
    }
    LaunchedEffect(id,version) { load() }
    val record = (state as? UiState.Content)?.data
    val row = record?.memory
    val own = row?.author_id == user.id
    var selected by remember(record) { mutableStateOf(record?.picked == true) }
    var count by remember(record) { mutableIntStateOf(row?.pickup_count ?: 0) }
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Header(R.string.detail,back) {
            if (row != null && !own) Report(model,id,back)
        }
        if (scroll.canScrollBackward) Hairline()
        if (record == null || row == null) {
            val error = state as? UiState.Error
            if (error != null) Feedback(error.reason) { load() }
            else CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
            return@Column
        }
        Column(Modifier.weight(1f).verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val photos = listOf(row.cover_path) + row.memory_images.sortedBy { it.position }.map { it.path }
            val pager = rememberPagerState { photos.size }
            val position = stringResource(R.string.page_no,pager.currentPage + 1,photos.size)
            Box {
                HorizontalPager(pager,Modifier.fillMaxWidth().aspectRatio(1f)
                    .semantics { stateDescription = position }) { index ->
                    Cover(model.repo,row,photos[index],Modifier.fillMaxSize(),fit = true)
                }
                if (photos.size > 1) Row(Modifier.align(Alignment.BottomCenter).padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(photos.size) {
                        Box(Modifier.size(if (it == pager.currentPage) 14.dp else 6.dp,6.dp)
                            .background(Ink.copy(.18f), CircleShape).padding(1.dp)
                            .background(Paper.copy(if (it == pager.currentPage) 1f else .72f), CircleShape))
                    }
                }
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.price), style = PriceStyle)
                    Spacer(Modifier.width(16.dp))
                    Text(stringResource(R.string.count, count), color = Muted)
                }
                Text(row.title, style = Heading)
                Text(row.profiles.nickname, color = Muted)
                InfoRow(R.string.category_label, row.category)
                row.memory_year?.let { InfoRow(R.string.year_label, stringResource(R.string.year_display, it)) }
                row.place?.let { InfoRow(R.string.place_label, it) }
                InfoRow(R.string.date, OffsetDateTime.parse(row.created_at)
                    .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().toString())
                if (row.audio_path != null) PlayerCard(model.repo.url(row.audio_path), row.audio_duration_ms ?: 0)
                if (row.body.isNotBlank()) Text(row.body)
                if (row.tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.tags.forEach { Text(stringResource(R.string.tag_display, it), color = Muted) }
                }
            }
        }
        Hairline()
        Box(Modifier.background(Paper).padding(16.dp)) {
            if (own) OwnerActions(model,row,back) { edit(row.id) }
            else PickupActions(model,row,selected) { value,number -> selected = value; count = number }
        }
    }
}


@Composable
private fun InfoRow(label: Int, value: String) {
    Hairline()
    Row(Modifier.fillMaxWidth()) {
        Text(stringResource(label), Modifier.weight(1f), color = Muted)
        Text(value, Modifier.weight(2f))
    }
}
