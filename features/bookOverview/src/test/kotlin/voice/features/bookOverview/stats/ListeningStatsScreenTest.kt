package voice.features.bookOverview.stats

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.junit.Rule
import org.junit.runner.RunWith
import voice.core.data.BookId
import voice.core.data.supporter.SupporterBadge
import voice.core.ui.VoiceTheme

@RunWith(AndroidJUnit4::class)
class ListeningStatsScreenTest {

  private val animationsOff =
    object : MotionDurationScale {
      override val scaleFactor = 0F
    }

  @get:Rule val compose = createComposeRule(ComposeUiTestConfig(effectContext = animationsOff))

  private val friday = LocalDate.of(2026, 11, 20)
  private val dune = StatsBookViewState(BookId("dune"), "Dune", cover = null, inLibrary = true)
  private val week =
    ListeningStatsViewState(
      period = PeriodKind.Week.period(friday, back = 0, DayOfWeek.MONDAY),
      current = true,
      canGoBack = false,
      canGoForward = false,
      listened = 3.hours,
      days = 2,
      bars = List(7) { if (it == 0) 2.hours else if (it == 4) 1.hours else Duration.ZERO },
      countsSince = null,
      wideFacts = emptyList(),
      smallFacts = emptyList(),
      pace = null,
      finished = listOf(FinishedBookViewState(dune, friday)),
      supporterBadge = null,
    )

  private val pace: PaceViewState
    get() {
      val day = 86_400_000L
      val start = friday.minusDays(3).toEpochDay() * day
      val books =
        listOf(
          BookPaceViewState(
            dune.copy(id = BookId("emma"), name = "Emma"),
            List(4) { PacePoint(start + it * day, 0.1F * (it + 1)) },
          ),
          BookPaceViewState(dune, List(2) { PacePoint(start + (it + 2) * day, 0.1F * it) }),
        )
      val days = List(4) { friday.minusDays(3L - it) }
      return PaceViewState(books, PaceAxis(start, start + 3 * day, hours = false, days = days))
    }

  @Test
  fun `animations off in Android's settings, open the screen, the time shows at once`() {
    compose.mainClock.autoAdvance = false
    setContent(week)

    compose.onNodeWithText("3h").assertIsDisplayed()
    compose.onNodeWithText("on 2 of 7 days").assertIsDisplayed()
  }

  @Test
  fun `a week, swipe from left to right, the week stays`() {
    var earlier = 0
    setContent(week.copy(canGoBack = true), onEarlierClick = { earlier++ })

    compose.onRoot().performTouchInput { swipeRight() }

    assertEquals(expected = 0, actual = earlier)
  }

  @Test
  fun `a selected day with a book, open the screen, the day, its time and the book, tap it, the book opens`() {
    var opened: BookId? = null
    setContent(
      week.copy(
        finished = emptyList(),
        selectedBar = 0,
        selection =
          BarSelectionViewState(
            start = friday.minusDays(4),
            wholeMonth = false,
            listened = 2.hours,
            books = listOf(DayBookViewState(dune, 2.hours)),
          ),
      ),
      onBookClick = { opened = it },
    )

    compose.onNodeWithText("Monday, November 16").performScrollTo().assertIsDisplayed()
    compose.onNodeWithText("Dune").performScrollTo().performClick()

    assertEquals(expected = dune.id, actual = opened)
  }

  @Test
  fun `a selected day without listening, open the screen, no listening on this day`() {
    setContent(
      week.copy(
        selectedBar = 1,
        selection =
          BarSelectionViewState(
            start = friday.minusDays(3),
            wholeMonth = false,
            listened = Duration.ZERO,
            books = emptyList(),
          ),
      ),
    )

    compose.onNodeWithText("No listening on this day").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `a week without listening, open it, nothing here yet, with no name, no facts and no support line`() {
    setContent(week.copy(listened = Duration.ZERO, days = 0, finished = emptyList()))

    compose.onNodeWithText("Nothing here yet. Press play, and this fills up.").assertIsDisplayed()
    compose.onNodeWithText("Books finished").assertDoesNotExist()
    compose.onNodeWithText("Support development").assertDoesNotExist()
  }

  @Test
  fun `each small fact, open the screen, its number and its line`() {
    var state by mutableStateOf(week)
    setContent { state }
    val november = state.copy(period = PeriodKind.Month.period(friday, back = 0, DayOfWeek.MONDAY))
    val year = state.copy(period = PeriodKind.Year.period(friday, back = 0, DayOfWeek.MONDAY))

    listOf(
        Triple(week, SmallFact.Change(80.minutes), "+1h 20m" to "More than last week"),
        Triple(week, SmallFact.Change(-1.hours), "−1h" to "Less than last week"),
        Triple(
          week.copy(current = false),
          SmallFact.Change(-1.hours),
          "−1h" to "Less than the week before",
        ),
        Triple(november, SmallFact.Change(80.minutes), "+1h 20m" to "More than last month"),
        Triple(year, SmallFact.Change(80.minutes), "+1h 20m" to "More than last year"),
        Triple(week, SmallFact.LongestDay(2.hours, friday.minusDays(1)), "2h" to "on Thursday"),
        Triple(
          november,
          SmallFact.LongestDay(2.hours, friday.minusDays(1)),
          "2h" to "on Thu, Nov 19",
        ),
        Triple(year, SmallFact.LongestMonth(21.hours, Month.NOVEMBER), "21h" to "in November"),
        Triple(week, SmallFact.Saved(1.hours, speed = 1.5F), "1h" to "Saved at 1.5×"),
        Triple(week, SmallFact.LongestStretch(135.minutes), "2h 15m" to "In one go"),
        Triple(
          week,
          SmallFact.Streak(current = 4, longest = 4),
          "4 days" to "in a row, your longest streak",
        ),
        Triple(
          week,
          SmallFact.Streak(current = 4, longest = 9),
          "4 days" to "in a row. The longest: 9 days",
        ),
        Triple(
          week,
          SmallFact.Streak(current = 0, longest = 9),
          "9 days" to "is your longest streak",
        ),
      )
      .forEach { (period, fact, texts) ->
        state = period.copy(smallFacts = listOf(fact))

        compose.onNodeWithText(texts.first).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(texts.second).assertIsDisplayed()
      }
  }

  @Test
  fun `a week with 4 true small facts, open the week, all 4 show`() {
    setContent(
      week.copy(
        smallFacts =
          listOf(
            SmallFact.Change(80.minutes),
            SmallFact.LongestDay(2.hours, friday.minusDays(1)),
            SmallFact.LongestStretch(135.minutes),
            SmallFact.Streak(current = 4, longest = 4),
          ),
      ),
    )

    listOf("+1h 20m", "on Thursday", "2h 15m", "4 days").forEach {
      compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
    }
  }

  @Test
  fun `2 books in progress, open the screen, a line and a legend entry for each book, with its progress`() {
    setContent(week.copy(pace = pace))

    compose.onNodeWithText("Reading progress").performScrollTo().assertIsDisplayed()
    compose.onNodeWithContentDescription("Save as image").assertIsDisplayed()
    compose.onNode(hasText("Emma") and hasText("40%")).performScrollTo().assertIsDisplayed()
    compose.onNode(hasText("Dune") and hasText("10%")).performScrollTo().assertIsDisplayed()
  }

  @Test
  fun `books in progress, tap a book's cover in the legend, the book opens`() {
    var opened: BookId? = null
    setContent(week.copy(pace = pace, finished = emptyList()), onBookClick = { opened = it })

    compose.onNodeWithContentDescription("Emma").performScrollTo().performClick()

    assertEquals(expected = BookId("emma"), actual = opened)
  }

  @Test
  fun `2 books in progress, tap one in the legend, it hides, the last one shown stays`() {
    var opened: BookId? = null
    setContent(week.copy(pace = pace, finished = emptyList()), onBookClick = { opened = it })
    val emma = hasText("Emma") and isToggleable()
    val dune = hasText("Dune") and isToggleable()

    compose.onNode(emma).performScrollTo().assertIsOn().performClick()
    compose.onNode(emma).assertIsOff()
    compose.onNode(dune).performClick()
    compose.onNode(dune).assertIsOn()

    assertEquals(expected = null, actual = opened)
  }

  @Test
  fun `a week with 3 h in the evening and 1 h in the morning, When you listen shows, evening 75 percent, morning 25 percent`() {
    val hours = List(24) { if (it in 18..20) 1.hours else if (it == 8) 1.hours else Duration.ZERO }
    setContent(week.copy(wideFacts = listOf(WideFact.WhenYouListen(hours))))

    compose.onNodeWithText("When you listen").performScrollTo().assertIsDisplayed()
    compose.onNode(hasText("75%") and hasText("Evening")).performScrollTo().assertIsDisplayed()
    compose.onNode(hasText("25%") and hasText("Morning")).assertIsDisplayed()
    compose.onNode(hasText("0%") and hasText("Night")).assertIsDisplayed()
  }

  @Test
  fun `a week with 3 h of book A and 1 h of book B, Most listened shows, book A with 3h`() {
    setContent(
      week.copy(listened = 4.hours, wideFacts = listOf(WideFact.MostListened(dune, 3.hours))),
    )

    compose
      .onNode(hasText("Most listened") and hasText("Dune") and hasText("3h"))
      .performScrollTo()
      .assertIsDisplayed()
  }

  @Test
  fun `Most listened, tap it, the book opens`() {
    var opened: BookId? = null
    setContent(
      week.copy(wideFacts = listOf(WideFact.MostListened(dune, 2.hours)), finished = emptyList()),
      onBookClick = { opened = it },
    )

    compose.onNodeWithText("Most listened").performScrollTo().performClick()

    assertEquals(expected = dune.id, actual = opened)
  }

  @Test
  fun `the most listened book, later removed with its files, Most listened shows, its name without a cover, and no tap`() {
    setContent(
      week.copy(
        wideFacts = listOf(WideFact.MostListened(dune.copy(inLibrary = false), 2.hours)),
        finished = emptyList(),
      ),
    )

    compose.onNodeWithText("Dune").performScrollTo().assertIsDisplayed().assertHasNoClickAction()
    compose.onNodeWithText("Most listened").assertHasNoClickAction()
  }

  @Test
  fun `the forecast, open the screen, the time left and the day`() {
    var state by mutableStateOf(week.copy(finished = emptyList()))
    setContent { state }

    mapOf(
        0L to "At your pace, you finish it today",
        1L to "At your pace, you finish it tomorrow",
        4L to "At your pace, you finish it on Tuesday",
        13L to "At your pace, you finish it on Dec 3",
      )
      .forEach { (days, text) ->
        state =
          state.copy(
            wideFacts = listOf(WideFact.Forecast(dune, 9.hours, friday.plusDays(days), friday)),
          )

        compose
          .onNode(hasText("9h left") and hasText("Dune") and hasText(text))
          .performScrollTo()
          .assertIsDisplayed()
      }
  }

  @Test
  fun `a week with 3 finished books, open the week, the number 3, tap it, the 3 books`() {
    setContent(
      week.copy(
        finished =
          listOf("Dune", "Emma", "Ulysses").map {
            FinishedBookViewState(dune.copy(id = BookId(it), name = it), friday)
          },
      ),
    )

    scrollToEnd()
    compose.onNodeWithText("Books finished").assertIsDisplayed()
    compose.onNodeWithText("3").assertIsDisplayed()
    listOf("Dune", "Emma", "Ulysses").forEach { compose.onNodeWithText(it).assertDoesNotExist() }

    compose.onNodeWithText("Books finished").performClick()

    listOf("Dune", "Emma", "Ulysses").forEach {
      compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
    }
  }

  @Test
  fun `a week with listening, scroll to the end, no support line`() {
    setContent(week.copy(supporterBadge = SupporterBadge.ThreeMonths))

    scrollToEnd()
    compose.onNodeWithText("Books finished").assertIsDisplayed()
    compose.onNodeWithText("Support development").assertDoesNotExist()
    compose.onNodeWithText("Thanks for supporting ABK Player").assertDoesNotExist()
  }

  private fun scrollToEnd() {
    compose
      .onAllNodes(hasScrollAction() and hasAnyDescendant(hasText("Books finished")))
      .onFirst()
      .performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
        assertTrue(scrollBy(0F, 100_000F))
      }
  }

  private fun setContent(
    viewState: ListeningStatsViewState,
    onEarlierClick: () -> Unit = {},
    onLaterClick: () -> Unit = {},
    onBookClick: (BookId) -> Unit = {},
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
  ) {
    setContent(onEarlierClick, onLaterClick, onBookClick, layoutDirection) { viewState }
  }

  private fun setContent(
    onEarlierClick: () -> Unit = {},
    onLaterClick: () -> Unit = {},
    onBookClick: (BookId) -> Unit = {},
    layoutDirection: LayoutDirection = LayoutDirection.Ltr,
    viewState: () -> ListeningStatsViewState,
  ) {
    compose.setContent {
      CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        VoiceTheme {
          ListeningStatsScreen(
            viewState = viewState(),
            onCloseClick = {},
            onKindClick = {},
            onEarlierClick = onEarlierClick,
            onLaterClick = onLaterClick,
            onBookClick = onBookClick,
            onSupportClick = {},
            onDayClick = {},
            onBarClick = {},
          )
        }
      }
    }
  }
}
