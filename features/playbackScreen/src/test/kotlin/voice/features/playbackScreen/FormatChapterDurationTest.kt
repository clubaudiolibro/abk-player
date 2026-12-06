package voice.features.playbackScreen

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class FormatChapterDurationTest {

  @Test
  fun `under an hour shows minutes and seconds`() {
    assertEquals("05:07", formatChapterDuration((5.minutes + 7.seconds).inWholeMilliseconds))
  }

  @Test
  fun `an hour or more shows hours, minutes and seconds`() {
    assertEquals(
      "1:02:03",
      formatChapterDuration((1.hours + 2.minutes + 3.seconds).inWholeMilliseconds),
    )
  }
}
