package jp.ac.memorymart2.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import androidx.navigation.toRoute
import jp.ac.memorymart2.R
import jp.ac.memorymart2.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object Shop
@Serializable data class Detail(val id: String)
@Serializable data class Editor(val id: String)
@Serializable data class Receipt(val id: String, val title: String)

enum class Tab(val label: Int) {
    Home(R.string.home), Search(R.string.search), Put(R.string.put),
    Bag(R.string.bag), Me(R.string.me)
}

@Composable
internal fun AppFrame(content: @Composable BoxScope.() -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = CanvasGray, contentColor = Ink) {
        // safeDrawing includes the IME. Only scrollable content should avoid it.
        Box(Modifier.fillMaxSize().systemBarsPadding().displayCutoutPadding(), content = content)
    }
}

@Composable
fun Store(model: MartModel) {
    // Timeout cleanup must dispose the guest's screens even while the activity is stopped.
    val session by model.session.collectAsState()
    val message by model.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val text = message?.let { stringResource(it) }
    LaunchedEffect(text) {
        if (text != null) {
            snackbar.showSnackbar(text)
            model.message.value = null
        }
    }
    var creating by rememberSaveable(session is Session.Ready) { mutableStateOf(false) }
    AppFrame {
        val user = session as? Session.Ready
        if (user == null) Welcome(model, session)
        else key(user.id) {
            val nav = rememberNavController()
            var tab by rememberSaveable { mutableStateOf(Tab.Home) }
            val back: () -> Unit = { nav.popBackStack() }
            NavHost(nav, startDestination = Shop) {
                composable<Shop> {
                    val create = { creating = true }
                    ShopFrame(tab, { tab = it }, create) {
                        Shelf(model, user, tab,
                            search = { tab = Tab.Search },
                            open = { nav.navigate(Detail(it)) },
                            create = create)
                    }
                    if (creating) {
                        val busy by model.busy.collectAsStateWithLifecycle()
                        PostSheet(busy, model::touch, { creating = false }) { close ->
                            Box {
                                ComposePost(model, user, null, close) { id, title ->
                                    creating = false
                                    nav.navigate(Receipt(id, title))
                                }
                                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
                            }
                        }
                    }
                }
                composable<Detail> {
                    Details(model, user, it.toRoute<Detail>().id, back) { id ->
                        nav.navigate(Editor(id))
                    }
                }
                composable<Editor> {
                    val id = it.toRoute<Editor>().id
                    ComposePost(model, user, id, back) { _, _ -> back() }
                }
                composable<Receipt> {
                    val result = it.toRoute<Receipt>()
                    ReceiptPage(result.title) {
                        tab = Tab.Home
                        nav.navigate(Detail(result.id)) { popUpTo<Shop>() }
                    }
                }
            }
            IdleDialog(model)
        }
        if (!creating) SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).imePadding().padding(bottom = 78.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PostSheet(busy: Boolean, touch: () -> Unit, dismiss: () -> Unit,
                       content: @Composable (close: () -> Unit) -> Unit) {
    val locked by rememberUpdatedState(busy)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !locked })
    val scope = rememberCoroutineScope()
    ModalBottomSheet(
        onDismissRequest = { if (!locked) dismiss() },
        sheetState = state, shape = SheetShape, containerColor = CanvasGray,
        modifier = Modifier.fillMaxHeight(.94f).pointerInput(Unit) {
            // The sheet has its own window and bypasses Activity.onUserInteraction.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                touch()
            }
        }
    ) {
        content {
            if (!locked) scope.launch {
                state.hide()
                if (!state.isVisible) dismiss()
            }
        }
    }
}

@Composable
internal fun ShopFrame(tab: Tab, select: (Tab) -> Unit, create: () -> Unit, content: @Composable () -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissOnBlank = if (tab == Tab.Search) Modifier.pointerInput(focus, keyboard) {
        detectTapGestures {
            focus.clearFocus()
            keyboard?.hide()
        }
    } else Modifier
    val barHeight = 80.dp
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth().then(dismissOnBlank)
            .consumeWindowInsets(PaddingValues(bottom = barHeight)).imePadding()) {
            content()
        }
        BottomBar(tab, Modifier.height(barHeight)) {
            focus.clearFocus()
            if (it == Tab.Put) create() else select(it)
        }
    }
}

@Composable
private fun BottomBar(active: Tab, modifier: Modifier, select: (Tab) -> Unit) {
    Column(modifier.background(Paper)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Tab.entries.forEach { tab ->
                val selected = tab == active
                val put = tab == Tab.Put
                val color by animateColorAsState(if (put) Paper else if (selected) Ink else Muted)
                val fill by animateColorAsState(if (put) Ink else if (selected) Mist else Paper)
                val action = if (put) Modifier.clickable(role = Role.Button) { select(tab) }
                    else Modifier.selectable(selected, role = Role.Tab) { select(tab) }
                Column(Modifier.weight(1f).fillMaxHeight().clip(ControlShape).background(fill)
                    .border(1.dp, if (put) Ink else Line, ControlShape).then(action),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
                    Glyph(tab, color)
                    Text(stringResource(tab.label), color = color, fontSize = 11.sp, lineHeight = 16.sp,
                        letterSpacing = 0.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        fontWeight = if (selected || put) FontWeight.Bold else FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
fun Glyph(tab: Tab, color: Color = Ink) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24
        val stroke = Stroke(1.9f*u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Int, y: Int) = Offset(x*u,y*u)
        fun line(x: Int,y: Int,a: Int,b: Int) =
            drawLine(color,point(x,y),point(a,b),stroke.width,StrokeCap.Round)
        when (tab) {
            Tab.Home -> drawPath(Path().apply {
                moveTo(3*u,10*u)
                for ((x,y) in listOf(12 to 3,21 to 10,21 to 21,15 to 21,15 to 14,9 to 14,9 to 21,3 to 21))
                    lineTo(x*u,y*u)
                close()
            },color,style = stroke)
            Tab.Search -> {
                drawCircle(color,7*u,point(10,10),style = stroke)
                line(15,15,21,21)
            }
            Tab.Put -> { line(4,12,20,12); line(12,4,12,20) }
            Tab.Bag -> {
                line(3, 9, 21, 9)
                line(3, 9, 6, 20)
                line(6, 20, 18, 20)
                line(18, 20, 21, 9)
                line(6, 9, 10, 3)
                line(18, 9, 14, 3)
                line(10, 13, 10, 16)
                line(14, 13, 14, 16)
            }
            Tab.Me -> {
                drawCircle(color,4*u,point(12,7),style = stroke)
                drawArc(color,180f,180f,false,point(4,14),Size(16*u,14*u),style = stroke)
            }
        }
    }
}
