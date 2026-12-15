package jp.ac.memorymart2.ui

import android.os.Build
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.drawscope.Fill
import dev.chrisbanes.haze.*
import dev.chrisbanes.haze.blur.*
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
    Home(R.string.home), Search(R.string.search), Put(R.string.place_memory),
    Bag(R.string.bag), Me(R.string.me)
}

@Composable
internal fun AppFrame(content: @Composable BoxScope.() -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = CanvasGray, contentColor = Ink) {
        // safeDrawing includes the IME. Only scrollable content should avoid it.
        Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).displayCutoutPadding(), content = content)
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
            NavHost(nav, startDestination = Shop, enterTransition = { fadeIn(tween(220)) },
                exitTransition = { fadeOut(tween(200)) }) {
                composable<Shop> {
                    val create = { creating = true }
                    ShopFrame(tab, { tab = it }, create, creating,
                        transition.targetState == EnterExitState.Visible) {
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
        contentWindowInsets = { WindowInsets(0) }, sheetState = state, shape = SheetShape, containerColor = CanvasGray,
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

const val GLASS_ENABLED = true
val LocalBarHeight = compositionLocalOf { BarHeight }

@Composable
internal fun ShopFrame(tab: Tab, select: (Tab) -> Unit, create: () -> Unit,
                       creating: Boolean = false, active: Boolean = true, content: @Composable () -> Unit) {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val dismissOnBlank = if (tab == Tab.Search) Modifier.pointerInput(focus, keyboard) {
        detectTapGestures {
            focus.clearFocus()
            keyboard?.hide()
        }
    } else Modifier
    val height = BarHeight + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val glass = GLASS_ENABLED && Build.VERSION.SDK_INT >= 31
    val haze = rememberHazeState()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().then(if (glass) Modifier.hazeSource(haze) else Modifier)
            .then(dismissOnBlank).imePadding()) {
            CompositionLocalProvider(LocalBarHeight provides height) { content() }
        }
        // Remove immediately, including during the dialog's first and last frames.
        if (!creating) {
            val visible = remember { MutableTransitionState(false) }
            visible.targetState = active
            AnimatedVisibility(visible, Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(200)) { it } + fadeIn(tween(200)),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200))) {
                MemoryMartBottomBar(tab, if (glass) haze else null) {
                    focus.clearFocus()
                    if (it == Tab.Put) create() else select(it)
                }
            }
        }
    }
}

private val barStyle = HazeBlurStyle {
    blurEnabled(true)
    blurRadius(20.dp)
    noiseFactor(0f)
    backgroundColor(Paper)
    colorEffects(listOf(HazeColorEffect.tint(Paper.copy(.72f))))
    fallbackColorEffect(HazeColorEffect.tint(Paper.copy(.94f)))
}

@Composable
fun MemoryMartBottomBar(active: Tab, haze: HazeState? = null, select: (Tab) -> Unit) {
    val background = if (haze == null) Modifier.background(Paper.copy(.94f))
        else Modifier.hazeBlur(input = HazeInput.Sources(haze), style = barStyle)
    Box(Modifier.fillMaxWidth()) {
        Box(Modifier.matchParentSize().padding(top = 14.dp).then(background)) {
            HorizontalDivider(thickness = .5.dp, color = Ink.copy(.08f))
        }
        Row(Modifier.navigationBarsPadding().fillMaxWidth().height(BarHeight + 14.dp),
            verticalAlignment = Alignment.Bottom) {
            Tab.entries.forEach { tab ->
                val selected = tab == active
                val color by animateColorAsState(if (selected || tab == Tab.Put) Primary else Muted, tween(200))
                if (tab == Tab.Put) {
                    val presses = remember { MutableInteractionSource() }
                    val pressed by presses.collectIsPressedAsState()
                    val scale by animateFloatAsState(if (pressed) .94f else 1f, tween(200))
                    Column(Modifier.weight(1f).fillMaxHeight().clickable(presses, null, role = Role.Button) {
                        select(tab)
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(BarHeight).scale(scale)
                            .shadow(4.dp, CircleShape, spotColor = Primary.copy(.25f))
                            .background(Primary, CircleShape).border(3.dp, Paper.copy(.9f), CircleShape),
                            contentAlignment = Alignment.Center) { Glyph(tab, Paper, sizeDp = 26.dp) }
                        Text(stringResource(tab.label), color = color, style = TabStyle, maxLines = 1)
                    }
                } else {
                    Column(Modifier.weight(1f).height(BarHeight)
                        .selectable(selected, role = Role.Tab) { select(tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)) {
                        Glyph(tab, color, selected)
                        Text(stringResource(tab.label), color = color, style = TabStyle, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun Glyph(tab: Tab, color: Color = Ink, filled: Boolean = false, sizeDp: Dp = 24.dp) {
    Canvas(Modifier.size(sizeDp)) {
        val u = size.width / 24
        val stroke = Stroke(1.65f*u, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun point(x: Int, y: Int) = Offset(x*u,y*u)
        fun line(x: Int,y: Int,a: Int,b: Int) =
            drawLine(color,point(x,y),point(a,b),stroke.width,StrokeCap.Round)
        when (tab) {
            Tab.Home -> drawPath(Path().apply {
                moveTo(3*u,10*u)
                for ((x,y) in listOf(12 to 3,21 to 10,21 to 21,15 to 21,15 to 14,9 to 14,9 to 21,3 to 21))
                    lineTo(x*u,y*u)
                close()
            },color,style = if (filled) Fill else stroke)
            Tab.Search -> {
                drawCircle(color,7*u,point(10,10),style = if (filled) Fill else stroke)
                line(15,15,21,21)
            }
            Tab.Put -> { line(4,12,20,12); line(12,4,12,20) }
            Tab.Bag -> {
                if (filled) drawPath(Path().apply {
                    moveTo(3*u,9*u)
                    lineTo(21*u,9*u)
                    lineTo(18*u,20*u)
                    lineTo(6*u,20*u)
                    close()
                }, color)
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
                drawCircle(color,4*u,point(12,7),style = if (filled) Fill else stroke)
                drawArc(color,180f,180f,false,point(4,14),Size(16*u,14*u),style = if (filled) Fill else stroke)
            }
        }
    }
}
