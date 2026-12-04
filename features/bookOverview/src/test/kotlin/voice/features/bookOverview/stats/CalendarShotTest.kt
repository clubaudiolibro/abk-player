package voice.features.bookOverview.stats

import android.graphics.Bitmap
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import voice.core.data.BookId
import voice.core.ui.VoiceTheme

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalendarShotTest {

  private val animationsOff =
    object : MotionDurationScale {
      override val scaleFactor = 0F
    }

  @get:Rule val compose = createComposeRule(ComposeUiTestConfig(effectContext = animationsOff))

  private val today = LocalDate.of(2026, 11, 20)

  private val minutesPerDay =
    listOf(45, 0, 80, 120, 35, 0, 0, 150, 95, 60, 0, 40, 210, 75, 30, 0, 110, 65, 140, 105)

  private val state =
    ListeningStatsViewState(
      period = PeriodKind.Month.period(today, back = 0, DayOfWeek.MONDAY),
      current = true,
      canGoBack = true,
      canGoForward = false,
      listened = minutesPerDay.sum().minutes,
      days = minutesPerDay.count { it > 0 },
      bars = List(30) { (minutesPerDay.getOrNull(it) ?: 0).minutes },
      countsSince = null,
      name = null,
      wideFact = null,
      smallFacts = emptyList(),
      finished = emptyList(),
      supporterBadge = null,
      calendar =
        CalendarViewState(
          month = LocalDate.of(2026, 11, 1),
          days = List(30) { (minutesPerDay.getOrNull(it) ?: 0).minutes },
          weekStart = DayOfWeek.MONDAY,
          today = today,
          selected = LocalDate.of(2026, 11, 13),
          books =
            listOf(
              DayBookViewState(
                StatsBookViewState(BookId("1"), "I promessi sposi", null, inLibrary = true),
                2.hours + 5.minutes,
              ),
              DayBookViewState(
                StatsBookViewState(BookId("2"), "Il nome della rosa", null, inLibrary = true),
                1.hours,
              ),
              DayBookViewState(
                StatsBookViewState(BookId("3"), "Le città invisibili", null, inLibrary = true),
                25.minutes,
              ),
            ),
        ),
    )

  @Test @Config(qualifiers = "it-rIT-w400dp-h1200dp-xhdpi") fun light() = shot("calendario-chiaro")

  @Test
  @Config(qualifiers = "it-rIT-w400dp-h1200dp-xhdpi-night")
  fun dark() = shot("calendario-scuro")

  private fun shot(name: String) {
    compose.setContent {
      VoiceTheme {
        ListeningStatsScreen(
          viewState = state,
          onCloseClick = {},
          onKindClick = {},
          onEarlierClick = {},
          onLaterClick = {},
          onBookClick = {},
          onSupportClick = {},
          onDayClick = {},
        )
      }
    }
    compose.waitForIdle()
    val dir = File(System.getProperty("user.dir"), "../../shots").apply { mkdirs() }
    File(dir, "$name.png").outputStream().use {
      compose
        .onRoot()
        .captureToImage()
        .asAndroidBitmap()
        .compress(Bitmap.CompressFormat.PNG, 100, it)
    }
  }
}
