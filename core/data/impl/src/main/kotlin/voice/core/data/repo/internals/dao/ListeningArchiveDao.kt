package voice.core.data.repo.internals.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.ListeningTally
import voice.core.data.StatsBook

@Dao
public abstract class ListeningArchiveDao {

  @Query("SELECT * FROM stats_book") public abstract fun books(): Flow<List<StatsBook>>

  @Upsert public abstract suspend fun save(book: StatsBook)

  @Query("SELECT * FROM stats_book") public abstract suspend fun allBooks(): List<StatsBook>

  @Query("SELECT DISTINCT bookId FROM listening_session")
  public abstract suspend fun listenedBookIds(): List<BookId>

  @Query("SELECT * FROM listening_tally")
  public abstract suspend fun tallies(): List<ListeningTally>

  @Query(
    "SELECT EXISTS(SELECT 1 FROM listening_session WHERE bookId = :bookId AND startedAtMillis = :startedAtMillis)",
  )
  internal abstract suspend fun hasSession(
    bookId: BookId,
    startedAtMillis: Long,
  ): Boolean

  @Insert internal abstract suspend fun insert(session: ListeningSession): Long

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  internal abstract suspend fun insertTallies(tallies: List<ListeningTally>)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  internal abstract suspend fun insertBooks(books: List<StatsBook>)

  @Query("UPDATE stats_book SET cover = :cover WHERE bookId = :bookId AND cover IS NULL")
  internal abstract suspend fun addCover(
    bookId: BookId,
    cover: ByteArray,
  )

  @Query(
    "UPDATE stats_book SET durationMillis = :durationMillis WHERE bookId = :bookId AND durationMillis IS NULL",
  )
  internal abstract suspend fun addDuration(
    bookId: BookId,
    durationMillis: Long,
  )

  @Transaction
  public open suspend fun merge(
    sessions: List<ListeningSession>,
    tallies: List<ListeningTally>,
    books: List<StatsBook>,
  ): Int {
    var added = 0
    sessions.forEach { session ->
      if (!hasSession(session.bookId, session.startedAtMillis)) {
        val _ = insert(session.copy(id = 0))
        added++
      }
    }
    insertTallies(tallies)
    insertBooks(books)
    books.forEach { book ->
      book.cover?.let { addCover(book.bookId, it) }
      book.durationMillis?.let { addDuration(book.bookId, it) }
    }
    return added
  }
}
