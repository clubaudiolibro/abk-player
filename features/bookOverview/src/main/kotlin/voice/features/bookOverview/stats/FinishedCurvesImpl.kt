package voice.features.bookOverview.stats

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import voice.core.data.BookId
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.FinishedCurve
import voice.core.data.repo.FinishedCurves
import voice.core.data.repo.ListeningArchive
import voice.core.data.repo.ListeningStatsRepo

@ContributesBinding(AppScope::class)
class FinishedCurvesImpl
internal constructor(
  private val statsRepo: ListeningStatsRepo,
  private val bookRepo: BookRepository,
  private val contentRepo: BookContentRepo,
  private val archive: ListeningArchive,
  private val zone: () -> ZoneId,
) : FinishedCurves {

  override suspend fun all(): List<FinishedCurve> {
    archive.keepBooks()
    val sessions = statsRepo.sessions().first()
    val books = bookRepo.flow().first().associateBy { it.id }
    val kept = archive.books().first().associateBy { it.bookId }
    return finishes(sessions, contentRepo.flow().first(), zone())
      .groupBy { it.bookId }
      .mapNotNull { (id, finishes) ->
        val name = books[id]?.name ?: kept[id]?.name ?: return@mapNotNull null
        val duration =
          books[id]?.duration?.takeIf { it > 0 }
            ?: kept[id]?.durationMillis
            ?: return@mapNotNull null
        val finishDay = finishes.maxOf { it.day }
        val book = StatsBookViewState(id, name, cover = null, inLibrary = false)
        finishedPace(book, duration, sessions, finishDay)?.toCurve(id, name, duration, finishDay)
      }
  }
}

private fun PaceViewState.toCurve(
  id: BookId,
  name: String,
  durationMillis: Long,
  finishDay: LocalDate,
) =
  FinishedCurve(
    bookId = id,
    name = name,
    durationMillis = durationMillis,
    finishDay = finishDay,
    hours = axis.hours,
    points =
      books.single().points.map { FinishedCurve.Point(it.atMillis.localDateTime(), it.progress) },
  )
