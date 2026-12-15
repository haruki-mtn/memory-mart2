package jp.ac.memorymart2.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import jp.ac.memorymart2.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data object Empty : UiState<Nothing>
    data class Content<T>(val data: T) : UiState<T>
    data class Error(val reason: MartMessage) : UiState<Nothing>
}

class ScreenModel<T> : ViewModel() {
    private val mutable = MutableStateFlow<UiState<T>>(UiState.Loading)
    val state = mutable.asStateFlow()
    private var job: Job? = null
    fun load(fetch: suspend () -> T?) {
        job?.cancel()
        mutable.value = UiState.Loading
        job = viewModelScope.launch {
            val result = attempt { fetch() }
            ensureActive()
            mutable.value = result.fold({ it?.let { UiState.Content(it) } ?: UiState.Empty },
                { UiState.Error(failureMessage(it)) })
        }
    }
}

data class Listing(val rows: List<Memory>, val next: Int?, val refreshing: Boolean = false,
                   val adding: Boolean = false, val error: MartMessage? = null)

class CatalogModel : ViewModel() {
    private val mutable = MutableStateFlow<UiState<Listing>>(UiState.Loading)
    val state = mutable.asStateFlow()
    private var job: Job? = null

    fun load(repo: MartRepository, query: Query, more: Boolean = false, refresh: Boolean = false) {
        val old = (mutable.value as? UiState.Content)?.data
        if (more && (old?.next == null || job?.isActive == true)) return
        job?.cancel()
        val keep = old?.takeIf { more || refresh }
        mutable.value = if (keep == null) UiState.Loading else
            UiState.Content(keep.copy(refreshing = refresh, adding = more, error = null))
        job = viewModelScope.launch {
            val result = attempt { repo.page(query, if (more) old?.next ?: 0 else 0) }
            ensureActive()
            mutable.value = result.fold({ page ->
                val items = if (more) (old!!.rows + page.rows).distinctBy { it.id } else page.rows
                if (items.isEmpty()) UiState.Empty else UiState.Content(Listing(items,page.next))
            }, {
                if (keep == null) UiState.Error(failureMessage(it))
                else UiState.Content(keep.copy(error = failureMessage(it), adding = false, refreshing = false))
            })
        }
    }
}
