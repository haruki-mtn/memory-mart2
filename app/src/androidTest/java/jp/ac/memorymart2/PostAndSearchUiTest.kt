package jp.ac.memorymart2

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import jp.ac.memorymart2.ui.PostHeader
import jp.ac.memorymart2.ui.RecentSearches
import jp.ac.memorymart2.ui.SearchField
import jp.ac.memorymart2.ui.theme.MemoryMartTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PostAndSearchUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun mediaRequiresConfirmationAndContinueKeepsEditing() {
        var exits = 0
        compose.setContent {
            MemoryMartTheme { PostHeader(hasMedia = true, busy = false) { exits++ } }
        }
        compose.onNodeWithContentDescription("閉じる").performClick()
        compose.onNodeWithText("続ける").performClick()
        compose.runOnIdle { assertEquals(0, exits) }
        compose.onNodeWithContentDescription("閉じる").performClick()
        compose.onNodeWithText("閉じる").performClick()
        compose.runOnIdle { assertEquals(1, exits) }
    }

    @Test
    fun homeSearchFocusIsOnlyRequestedOnce() {
        compose.setContent {
            MemoryMartTheme { SearchField("", autoFocus = true) {} }
        }
        val field = compose.onNode(hasSetTextAction())
        field.assertIsFocused()
        field.performImeAction()
        field.assertIsNotFocused()
    }

    @Test
    fun deletingOneHistoryRowDoesNotRunSearch() {
        var query = ""
        compose.setContent {
            var terms by remember { mutableStateOf(listOf("海", "空")) }
            MemoryMartTheme {
                RecentSearches(terms, { query = it }, { terms = terms - it }, { terms = emptyList() })
            }
        }
        compose.onNodeWithContentDescription("「海」を履歴から削除").performClick()
        compose.onNodeWithText("海").assertDoesNotExist()
        compose.runOnIdle { assertEquals("", query) }
        compose.onNodeWithText("空").performClick()
        compose.runOnIdle { assertEquals("空", query) }
        compose.onNodeWithText("すべて削除").performClick()
        compose.onNodeWithText("最近の検索").assertDoesNotExist()
    }
}
