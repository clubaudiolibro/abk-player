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
import kotlin.time.Clock
import kotlinx.coroutines.launch
import voice.core.common.rootGraphAs
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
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
) {

  @Composable
  internal fun viewState(): FinishedChartViewState? {
    val seen = remember { store.data }.collectAsState(initial = null).value ?: return null
    val sessions = remember { statsRepo.sessions() }.collectAsState(initial = null).value
    val contents = remember { contentRepo.flow() }.collectAsState(initial = null).value
    val books = remember { bookRepo.flow() }.collectAsState(initial = null).value
    if (sessions == null || contents == null || books == null) return null
    val seenUntil = seen.seenUntilMillis
    // finishes from before this feature came are not news
    LaunchedEffect(seenUntil) {
      if (seenUntil == null) markSeen(clock.now().toEpochMilliseconds())
    }
    if (seenUntil == null) return null
    val finish =
      remember(sessions, contents, seenUntil) {
        latestFinish(sessions, contents, after = seenUntil)
      } ?: return null
    val pace =
      remember(finish, books, sessions) {
        books.find { it.id == finish.first }?.let { finishedPace(it, sessions, finish.second) }
      }
    if (pace == null) {
      LaunchedEffect(finish) { markSeen(finish.second) }
      return null
    }
    return FinishedChartViewState(pace, finish.second)
  }

  internal suspend fun markSeen(untilMillis: Long) {
    val _ = store.updateData { it.copy(seenUntilMillis = untilMillis) }
  }

  @ContributesTo(AppScope::class)
  interface Provider {
    val finishedBookChart: FinishedBookChart
  }
}

internal fun latestFinish(
  sessions: List<ListeningSession>,
  contents: List<BookContent>,
  after: Long,
): Pair<BookId, Long>? {
  val played = sessions.filter { it.reachedEnd }.map { it.bookId to it.endedAtMillis }
  val marked =
    contents
      .filter { it.isActive && it.startedBeforeMark }
      .mapNotNull { content ->
        content.markedCompletedAt?.let { content.id to it.toEpochMilliseconds() }
      }
  return (played + marked).filter { it.second > after }.maxByOrNull { it.second }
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
  val layer = rememberGraphicsLayer()
  val frame = rememberExportFrame()
  val save = rememberChartSaver(onDone = done)
  val book = state.pace.books.single().book
  AlertDialog(
    onDismissRequest = done,
    title = { Text(stringResource(StringsR.string.finished_chart_title)) },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(stringResource(StringsR.string.finished_chart_message))
        Spacer(Modifier.height(16.dp))
        PaceCard(
          pace = state.pace,
          title = book.name,
          onBookClick = null,
          modifier = Modifier.recordInto(layer, frame),
        )
      }
    },
    confirmButton = {
      TextButton(onClick = { save(layer, "abk-player-${book.name.fileName()}") }) {
        Text(stringResource(StringsR.string.common_action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = done) {
        Text(stringResource(StringsR.string.review_prompt_action_later))
      }
    },
  )
}

private fun String.fileName(): String =
  lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), "-").trim('-').take(40).ifEmpty { "libro" }
