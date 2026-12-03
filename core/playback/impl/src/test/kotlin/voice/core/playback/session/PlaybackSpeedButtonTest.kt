package voice.core.playback.session

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackSpeedButtonTest {

  @Test
  fun `the button steps through the speeds and starts again at normal speed`() {
    val speeds = generateSequence(1F) { PlaybackSpeedButton.next(it) }.take(7).toList()
    assertEquals(expected = listOf(1F, 1.1F, 1.25F, 1.5F, 1.75F, 2F, 1F), actual = speeds)
  }

  @Test
  fun `a speed between two steps goes to the next step`() {
    assertEquals(expected = 1.5F, actual = PlaybackSpeedButton.next(1.3F))
  }

  @Test
  fun `a speed above the last step goes back to normal speed`() {
    assertEquals(expected = 1F, actual = PlaybackSpeedButton.next(2.5F))
  }
}
