package voice.features.bookOverview.stats

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import voice.core.analytics.api.Analytics
import voice.core.data.BookId
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ListeningArchive
import voice.core.data.repo.ListeningStatsRepo
import voice.core.data.store.DiarioRow
import voice.core.data.store.DiarioStore
import voice.core.data.supporter.SupporterBadge
import voice.core.data.supporter.SupporterStatusStore
import voice.features.bookOverview.stats.diario.DiarioStats
import voice.features.bookOverview.stats.diario.DiarioViewState
import voice.features.bookOverview.stats.diario.cachedDiarioStats
import voice.features.bookOverview.stats.diario.computeDiarioStats
import voice.navigation.Destination
import voice.navigation.Navigator

@Inject
class ListeningStatsViewModel(
  private val statsRepo: ListeningStatsRepo,
  private val bookRepo: BookRepository,
  private val contentRepo: BookContentRepo,
  private val supporterStatusStore: SupporterStatusStore,
  private val weekListening: WeekListening,
  private val zone: () -> ZoneId,
  private val navigator: Navigator,
  private val analytics: Analytics,
  private val archive: ListeningArchive,
  private val diarioStore: DiarioStore,
) {

  private var kind by mutableStateOf(PeriodKind.AllTime)
  private var back by mutableIntStateOf(0)
  private var selectedBar by mutableStateOf<Int?>(null)

  // null until the listener picks a tab: then Journal opens first when the Diario is connected
  private var journal by mutableStateOf<Boolean?>(null)

  init {
    reportPeriod()
  }

  @Composable
  internal fun viewState(): ListeningStatsViewState? {
    val sessions = remember { statsRepo.sessions() }.collectAsState(initial = null).value
    val contents = remember { contentRepo.flow() }.collectAsState(initial = null).value
    val books = remember { bookRepo.flow() }.collectAsState(initial = null).value
    val supporter = remember { supporterStatusStore.data }.collectAsState(initial = null).value
    val today = remember { weekListening.days() }.collectAsState(initial = null).value
    val kept = remember { archive.books() }.collectAsState(initial = null).value
    val diario = remember { diarioStore.data }.collectAsState(initial = null).value
    if (
      sessions == null ||
        contents == null ||
        books == null ||
        supporter == null ||
        today == null ||
        kept == null ||
        diario == null
    ) {
      return null
    }
    LaunchedEffect(sessions, books) { archive.keepBooks() }

    val zone = zone()
    val firstDay = remember(sessions) { sessions.minOfOrNull { it.day() } }
    val finishes = remember(sessions, contents, zone) { finishes(sessions, contents, zone) }
    val weekStart = weekListening.weekStart()
    val diarioStats = rememberDiarioStats(diario.rows, today)
    val period = kind.period(today, back, weekStart)
    val stats = remember(period, sessions, finishes) { period.stats(sessions, finishes) }
    val booksById = remember(books) { books.associateBy { it.id } }
    val contentsById = remember(contents) { contents.associateBy { it.id } }
    val keptById = remember(kept) { kept.associateBy { it.bookId } }
    val pace = remember(sessions, books, today) { readingPace(sessions, books, today) }
    fun book(id: BookId): StatsBookViewState? =
      booksById[id]?.toStatsBook()
        ?: contentsById[id]?.let {
          StatsBookViewState(
            it.id,
            it.metadata.name,
            cover = null,
            inLibrary = false,
            thumbnail = keptById[id]?.cover,
          )
        }
        ?: keptById[id]?.let {
          StatsBookViewState(id, it.name, cover = null, inLibrary = false, thumbnail = it.cover)
        }
    val listening = firstDay != null && stats.listened >= 1.minutes
    val current = back == 0
    return ListeningStatsViewState(
      period = period,
      current = current,
      canGoBack = kind != PeriodKind.AllTime && firstDay != null && firstDay < period.start,
      canGoForward = back > 0,
      listened = stats.listened,
      days = stats.days,
      bars = stats.bars,
      countsSince = firstDay.takeIf { kind == PeriodKind.AllTime },
      wideFacts =
        if (listening) {
          listOfNotNull(
            stats.mostListened(::book),
            if (current && kind != PeriodKind.AllTime) {
              forecast(sessions, books, firstDay, today)
            } else {
              null
            },
          )
        } else {
          emptyList()
        },
      smallFacts =
        if (listening) {
          listOfNotNull(
            period.change(
              listened = stats.listened,
              before = kind.period(today, back + 1, weekStart),
              sessions = sessions,
              firstDay = firstDay,
              today = today,
            ),
            period.longest(stats.bars),
            stats.saved(),
            stats.longestStretch(),
            if (current) streak(sessions, today) else null,
          )
        } else {
          emptyList()
        },
      pace = pace.takeIf { current },
      finished =
        remember(stats.finished, sessions, booksById, keptById, contentsById) {
          stats.finished.mapNotNull { finish ->
            book(finish.bookId)?.let { book ->
              val duration =
                booksById[book.id]?.duration?.takeIf { it > 0 } ?: keptById[book.id]?.durationMillis
              FinishedBookViewState(
                book = book,
                day = finish.day,
                chart = duration?.let { finishedPace(book, it, sessions, finish.day) },
              )
            }
          }
        },
      supporterBadge = supporter.badge,
      selectedBar = selectedBar,
      selection = selectedBar?.let { barSelection(period, it, stats.bars, sessions, ::book) },
      calendar =
        if (kind == PeriodKind.Month) {
          CalendarViewState(
            month = period.start,
            days = stats.bars,
            weekStart = weekStart,
            today = today,
            selected = selectedBar?.let { period.start.plusDays(it.toLong()) },
          )
        } else {
          null
        },
      diario =
        if (journal ?: diario.connected) {
          DiarioViewState(
            stats = diarioStats,
            loading = diarioStats == null && diario.rows.isNotEmpty(),
            copiedAt = diario.syncedAt,
          )
        } else {
          null
        },
    )
  }

  internal fun onJournalClick() {
    if (journal == true) return
    journal = true
    analytics.event("listening_stats_period", mapOf("period" to "journal"))
  }

  internal fun onKindClick(kind: PeriodKind) {
    journal = false
    if (kind == this.kind) return
    this.kind = kind
    back = 0
    selectedBar = null
    reportPeriod()
  }

  internal fun onEarlierClick() {
    back++
    selectedBar = null
  }

  internal fun onLaterClick() {
    back--
    selectedBar = null
  }

  internal fun onBarClick(index: Int?) {
    selectedBar = index
  }

  internal fun onDayClick(day: LocalDate) {
    selectedBar = (day.dayOfMonth - 1).takeIf { it != selectedBar }
  }

  internal fun onBookClick(id: BookId) {
    navigator.goTo(Destination.Playback(id))
  }

  internal fun onSupportClick() {
    analytics.event("support_open", mapOf("from" to "listening_stats"))
    navigator.goTo(Destination.SupportVoice)
  }

  internal fun onCloseClick() {
    navigator.goBack()
  }

  private fun reportPeriod() {
    analytics.event("listening_stats_period", mapOf("period" to kind.analyticsName))
  }

  @ContributesTo(AppScope::class)
  interface Provider {
    val listeningStatsViewModel: ListeningStatsViewModel
  }
}

@Immutable
internal data class ListeningStatsViewState(
  val period: Period,
  val current: Boolean,
  val canGoBack: Boolean,
  val canGoForward: Boolean,
  val listened: Duration,
  val days: Int,
  val bars: List<Duration>,
  val countsSince: LocalDate?,
  val wideFacts: List<WideFact>,
  val smallFacts: List<SmallFact>,
  val pace: PaceViewState?,
  val finished: List<FinishedBookViewState>,
  val supporterBadge: SupporterBadge?,
  val selectedBar: Int? = null,
  val selection: BarSelectionViewState? = null,
  val calendar: CalendarViewState? = null,
  val diario: DiarioViewState? = null,
) {
  val empty: Boolean
    get() = listened.inWholeMinutes == 0L && finished.isEmpty()
}

@Immutable
internal data class FinishedBookViewState(
  val book: StatsBookViewState,
  val day: LocalDate,
  val chart: PaceViewState? = null,
)

// the archive can hold hundreds of rows: work it out off the main thread, once per copy and day
@Composable
private fun rememberDiarioStats(
  rows: List<DiarioRow>,
  today: LocalDate,
): DiarioStats? =
  produceState(cachedDiarioStats(rows, today), rows, today) {
      value =
        cachedDiarioStats(rows, today)
          ?: rows
            .takeIf { it.isNotEmpty() }
            ?.let { withContext(Dispatchers.Default) { computeDiarioStats(it, today) } }
    }
    .value
