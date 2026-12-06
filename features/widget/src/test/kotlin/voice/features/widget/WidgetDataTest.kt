package voice.features.widget

import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.store.CurrentBookStore
import voice.core.playback.LastPlaybackSpeedStore
import voice.core.playback.playstate.PlayStateManager
import voice.core.sleeptimer.SleepTimerState
import voice.core.ui.CoverColorsStore
import voice.core.ui.ThemeColorScheme
import voice.core.ui.ThemeColorSchemeStore

class WidgetDataTest {

  private val scope = TestScope()
  private val bookId = BookId("book")
  private val chapter = chapter(duration = 600_000)
  private val currentBook = MutableStateFlow<Book?>(null)
  private val playStateManager = PlayStateManager()
  private val clock = TestClock()

  // the end and 10 seconds before it are in the same minute, which is all the widget shows
  private val tenSecondsBeforeTheEnd = 589_999L
  private val theEnd = 599_999L

  @Test
  fun `paused, the position moves to the end, the widget shows finished`() = scope.runTest {
    currentBook.value = book(positionInChapter = tenSecondsBeforeTheEnd)

    widgetData().nowPlaying.test {
      assertFalse(awaitItem().book!!.finished)

      currentBook.value = book(positionInChapter = theEnd)

      assertTrue(awaitItem().book!!.finished)
    }
  }

  @Test
  fun `at the end, skip back, the widget no longer shows finished`() = scope.runTest {
    currentBook.value = book(positionInChapter = theEnd)

    widgetData().nowPlaying.test {
      assertTrue(awaitItem().book!!.finished)

      currentBook.value = book(positionInChapter = tenSecondsBeforeTheEnd)

      assertFalse(awaitItem().book!!.finished)
    }
  }

  @Test
  fun `playing to the end, the widget shows finished only once playback stops`() = scope.runTest {
    currentBook.value = book(positionInChapter = tenSecondsBeforeTheEnd)
    playStateManager.playState = PlayStateManager.PlayState.Playing(bookId)

    widgetData().nowPlaying.test {
      assertFalse(awaitItem().book!!.finished)

      clock.now += 10.seconds
      currentBook.value = book(positionInChapter = theEnd)
      runCurrent()
      expectNoEvents()

      playStateManager.playState = PlayStateManager.PlayState.Paused
      assertTrue(awaitItem().book!!.finished)
    }
  }

  @Test
  fun `playing, a skip back moves the countdown`() = scope.runTest {
    currentBook.value = book(positionInChapter = theEnd)
    playStateManager.playState = PlayStateManager.PlayState.Playing(bookId)

    widgetData().nowPlaying.test {
      val before = assertIs<TimeLeft.Counting>(awaitItem().book!!.timeLeft)

      currentBook.value = book(positionInChapter = tenSecondsBeforeTheEnd)

      val after = assertIs<TimeLeft.Counting>(awaitItem().book!!.timeLeft)
      assertEquals(before.endsAt + 10.seconds, after.endsAt)
    }
  }

  @Test
  fun `paused, a skip within the same minute changes the time left`() = scope.runTest {
    currentBook.value = book(positionInChapter = 0)

    widgetData().nowPlaying.test {
      assertEquals(TimeLeft.Paused(600.seconds), awaitItem().book!!.timeLeft)

      currentBook.value = book(positionInChapter = 30_000)

      assertEquals(TimeLeft.Paused(570.seconds), awaitItem().book!!.timeLeft)
    }
  }

  private fun book(positionInChapter: Long): Book =
    book(chapters = listOf(chapter), positionInChapter = positionInChapter, id = bookId)

  private fun TestScope.widgetData() =
    WidgetData(
      bookRepository = mockk { every { flow(bookId) } returns currentBook },
      // only the shelf reads them
      bookContentRepo = mockk(relaxed = true),
      customMetadataRepo = mockk(relaxed = true),
      currentBookResolver = lazy { mockk { coEvery { book(bookId) } returns null } },
      currentBookStore = CurrentBookStore(MemoryDataStore(bookId)),
      lastPlaybackSpeedStore = LastPlaybackSpeedStore(MemoryDataStore(1F)),
      playStateManager = playStateManager,
      sleepTimer = mockk { every { state } returns MutableStateFlow(SleepTimerState.Disabled) },
      themeColorSchemeStore =
        ThemeColorSchemeStore(MemoryDataStore(ThemeColorScheme.entries.first())),
      coverColorsStore = CoverColorsStore(MemoryDataStore(false)),
      coverSeedColors = mockk(),
      images = mockk(),
      clock = clock,
      scope = backgroundScope,
    )
}

private class TestClock : Clock {
  var now: Instant = Instant.parse("2026-12-06T10:00:00Z")

  override fun now(): Instant = now
}
