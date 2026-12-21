package voice.features.bookOverview.stats

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import java.time.LocalDate
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.toJavaInstant
import kotlinx.coroutines.launch
import voice.core.common.rootGraphAs
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ListeningArchive
import voice.core.data.repo.ListeningStatsRepo
import voice.core.data.store.FinishedChartStore
import voice.core.strings.R as StringsR

@Inject
class FinishedBookChart(
  private val statsRepo: ListeningStatsRepo,
  private val bookRepo: BookRepository,
  private val contentRepo: BookContentRepo,
  private val store: FinishedChartStore,
  private val clock: Clock,
  private val zone: () -> ZoneId,
  private val archive: ListeningArchive,
) {

  @Composable
  internal fun viewState(): FinishedChartViewState? {
    val seen = remember { store.data }.collectAsState(initial = null).value ?: return null
    val seenUntil = seen.seenUntilMillis
    // finishes from before this feature came are not news
    LaunchedEffect(seenUntil) {
      if (seenUntil == null) markSeen(clock.now().toEpochMilliseconds())
    }
    if (seenUntil == null) return null
    val finished =
      remember(seenUntil) { statsRepo.finishedSessions(seenUntil) }
        .collectAsState(initial = null)
        .value
    val contents = remember { contentRepo.flow() }.collectAsState(initial = null).value
    if (finished == null || contents == null) return null
    val finish =
      remember(finished, contents, seenUntil) {
        latestFinish(finished, contents, zone(), after = seenUntil)
      } ?: return null
    // every listening save changes the sessions, so they only load once there is a chart to show
    val sessions = remember { statsRepo.sessions() }.collectAsState(initial = null).value
    val books = remember { bookRepo.flow() }.collectAsState(initial = null).value
    val kept = remember { archive.books() }.collectAsState(initial = null).value
    if (sessions == null || books == null || kept == null) return null
    // keeps the length of the book, so its chart stays after its files are gone
    LaunchedEffect(finish) { archive.keepBooks() }
    val pace =
      remember(finish, books, kept, sessions) {
        val book = books.find { it.id == finish.bookId }
        val stored = kept.find { it.bookId == finish.bookId }
        val duration = book?.duration ?: stored?.durationMillis
        val statsBook =
          book?.toStatsBook()
            ?: stored?.let {
              StatsBookViewState(it.bookId, it.name, null, inLibrary = false, thumbnail = it.cover)
            }
        if (statsBook == null || duration == null) {
          null
        } else {
          finishedPace(statsBook, duration, sessions, finish.day)
        }
      }
    if (pace == null) {
      LaunchedEffect(finish) { markSeen(finish.atMillis) }
      return null
    }
    return FinishedChartViewState(pace, finish.atMillis)
  }

  internal suspend fun markSeen(untilMillis: Long) {
    val _ = store.updateData { it.copy(seenUntilMillis = untilMillis) }
  }

  @ContributesTo(AppScope::class)
  interface Provider {
    val finishedBookChart: FinishedBookChart
  }
}

internal data class FinishEvent(
  val bookId: BookId,
  val atMillis: Long,
  val day: LocalDate,
)

internal fun latestFinish(
  sessions: List<ListeningSession>,
  contents: List<BookContent>,
  zone: ZoneId,
  after: Long,
): FinishEvent? {
  val played =
    sessions.filter { it.reachedEnd }.map { FinishEvent(it.bookId, it.endedAtMillis, it.day()) }
  val marked =
    contents
      .filter { it.isActive && it.startedBeforeMark }
      .mapNotNull { content ->
        content.markedCompletedAt?.let {
          FinishEvent(
            content.id,
            it.toEpochMilliseconds(),
            it.toJavaInstant().atZone(zone).toLocalDate(),
          )
        }
      }
  return (played + marked).filter { it.atMillis > after }.maxByOrNull { it.atMillis }
}

@Immutable
internal data class FinishedChartViewState(
  val pace: PaceViewState,
  val finishedAtMillis: Long,
)

@Composable
fun FinishedBookChartPrompt() {
  val chart = retain { rootGraphAs<FinishedBookChart.Provider>().finishedBookChart }
  val state = chart.viewState() ?: return
  val scope = rememberCoroutineScope()
  val done: () -> Unit = {
    val _ = scope.launch { chart.markSeen(state.finishedAtMillis) }
  }
  FinishedChartDialog(
    pace = state.pace,
    title = stringResource(StringsR.string.finished_chart_title),
    message = stringResource(StringsR.string.finished_chart_message),
    dismissText = stringResource(StringsR.string.review_prompt_action_later),
    onDismiss = done,
    onSaved = done,
  )
}

@Composable
internal fun FinishedChartDialog(
  pace: PaceViewState,
  title: String?,
  message: String?,
  dismissText: String,
  onDismiss: () -> Unit,
  onSaved: () -> Unit = {},
  onBookClick: ((BookId) -> Unit)? = null,
) {
  val layer = rememberGraphicsLayer()
  val save = rememberChartSaver(onDone = onSaved)
  val book = pace.books.single().book
  AlertDialog(
    onDismissRequest = onDismiss,
    title = title?.let { { Text(it) } },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        if (message != null) {
          Text(message)
          Spacer(Modifier.height(16.dp))
        }
        PaceCard(
          pace = pace,
          title = book.name,
          onBookClick = onBookClick,
          modifier = Modifier.recordInto(layer),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { save(layer, "abk-player-${book.name.fileName()}") }) {
        Text(stringResource(StringsR.string.common_action_save))
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(dismissText) } },
  )
}

private fun String.fileName(): String =
  lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(40).ifEmpty { "libro" }
