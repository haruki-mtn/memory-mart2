package jp.ac.memorymart2

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import jp.ac.memorymart2.ui.*
import jp.ac.memorymart2.ui.theme.MemoryMartTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ShopUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Volatile private var postIme = false

    @OptIn(ExperimentalLayoutApi::class)
    @Before
    fun showShop() {
        compose.activityRule.scenario.onActivity {
            it.enableEdgeToEdge()
            // Match MainActivity's manifest setting on pre-Android 11 devices too.
            @Suppress("DEPRECATION")
            it.window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        compose.setContent {
            MemoryMartTheme {
                var tab by remember { mutableStateOf(Tab.Home) }
                var creating by remember { mutableStateOf(false) }
                AppFrame {
                    if (!creating) ShopFrame(tab, { tab = it }, { creating = true }) {
                        if (tab == Tab.Search) Column {
                            var term by remember { mutableStateOf("") }
                            SearchField(term) { term = it }
                            LazyVerticalGrid(GridCells.Fixed(2), Modifier.fillMaxSize().testTag("results")) {}
                        }
                    }
                    else {
                        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
                            val ime = WindowInsets.isImeVisible
                            SideEffect { postIme = ime }
                            PostHeader(false, false) { creating = false }
                            var title by remember { mutableStateOf("") }
                            Field(title, R.string.title, 40) { title = it }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun listingOpensOverTheCurrentTabAndCloses() {
        compose.onNodeWithText("カート").performClick().assertIsSelected()
        compose.onNodeWithText("置く").performClick()
        compose.onNodeWithText("置く").assertDoesNotExist()
        compose.onNodeWithContentDescription("閉じる").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("閉じる").assertDoesNotExist()
        compose.onNodeWithText("カート").assertIsSelected()
    }

    @Test
    fun listingKeepsNavigationHiddenWhileTyping() {
        compose.onNodeWithText("置く").performClick()
        compose.onNode(hasSetTextAction()).performClick().performTextInput("旅")
        compose.waitUntil(10000) { postIme }
        compose.onNodeWithText("置く").assertDoesNotExist()
        compose.onNodeWithContentDescription("閉じる").performClick()
        compose.onNodeWithText("置く").assertIsDisplayed()
    }

    @Test
    fun searchKeepsBarAtBottomAndBlankTapClearsFocus() {
        val search = compose.onNodeWithText("さがす")
        val top = search.fetchSemanticsNode().boundsInRoot.top
        search.performClick()
        val field = compose.onNode(hasSetTextAction())
        field.assertIsNotFocused().performClick().assertIsFocused().performTextInput("旅")
        compose.waitUntil(10000) { keyboardVisible() }
        assertEquals(top, search.fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.onNodeWithTag("results").performTouchInput { click(center) }
        field.assertIsNotFocused().assertTextContains("旅")
        compose.waitUntil(10000) { !keyboardVisible() }
    }

    @Test
    fun searchDoesNotRefocusOnRevisitOrAfterImeSearch() {
        compose.onNodeWithText("さがす").performClick()
        val field = compose.onNode(hasSetTextAction())
        field.performClick().performTextInput("旅")
        field.performImeAction()
        field.assertIsNotFocused()
        compose.onNodeWithContentDescription("消去").performClick()
        compose.onNodeWithText("カート").performClick()
        compose.onNodeWithText("さがす").performClick()
        field.assertIsNotFocused()
    }

    private fun keyboardVisible(): Boolean {
        val window = compose.activity.window
        return compose.runOnUiThread {
            ViewCompat.getRootWindowInsets(window.decorView)?.isVisible(WindowInsetsCompat.Type.ime()) == true
        }
    }
}
