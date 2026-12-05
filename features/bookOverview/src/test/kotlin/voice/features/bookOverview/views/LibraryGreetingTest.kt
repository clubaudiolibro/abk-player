package voice.features.bookOverview.views

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.test.Test
import org.junit.Rule
import org.junit.runner.RunWith
import voice.core.ui.VoiceTheme

@RunWith(AndroidJUnit4::class)
class LibraryGreetingTest {

  @get:Rule val compose = createComposeRule()

  @Test
  fun `library, 2 books in progress, open the library, the line only counts the books`() {
    setContent(inProgressCount = 2)

    compose.onNodeWithText("2 books in progress").assertHasNoClickAction()
    compose.onNodeWithText("this week", substring = true).assertDoesNotExist()
  }

  @Test
  fun `library, no book in progress, open the library, no line`() {
    setContent(inProgressCount = 0)

    compose.onNodeWithText("in progress", substring = true).assertDoesNotExist()
  }

  private fun setContent(inProgressCount: Int) {
    compose.setContent {
      VoiceTheme {
        LibraryGreeting(inProgressCount = inProgressCount)
      }
    }
  }
}
