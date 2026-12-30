package voice.core.data.repo

import java.time.LocalDate
import java.time.LocalDateTime
import voice.core.data.BookId

public interface FinishedCurves {

  /** The reading chart of each finished book, also of books whose files are gone. */
  public suspend fun all(): List<FinishedCurve>
}

public data class FinishedCurve(
  val bookId: BookId,
  val name: String,
  val durationMillis: Long,
  val finishDay: LocalDate,
  /** Whether the points show the hours of one day, else there is a point for each day. */
  val hours: Boolean,
  val points: List<Point>,
) {
  public data class Point(
    val at: LocalDateTime,
    /** From 0 to 1. */
    val progress: Float,
  )
}
