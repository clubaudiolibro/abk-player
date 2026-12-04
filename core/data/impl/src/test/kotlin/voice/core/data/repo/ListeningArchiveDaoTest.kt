package voice.core.data.repo

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.runner.RunWith
import voice.core.data.BookId
import voice.core.data.ListeningSession
import voice.core.data.ListeningTally
import voice.core.data.StatsBook
import voice.core.data.repo.internals.AppDb

@RunWith(AndroidJUnit4::class)
class ListeningArchiveDaoTest {

  private val db =
    Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDb::class.java)
      .allowMainThreadQueries()
      .build()
  private val dao = db.listeningArchiveDao()
  private val dune = BookId("dune")

  @After
  fun tearDown() {
    db.close()
  }

  private fun session(startedAtMillis: Long) =
    ListeningSession(
      bookId = dune,
      startedAtMillis = startedAtMillis,
      endedAtMillis = startedAtMillis + 60_000,
      listenedMillis = 60_000,
      audioMillis = 60_000,
      utcOffsetSeconds = 3600,
      reachedEnd = false,
      id = 7,
    )

  @Test
  fun `a backup, import it twice, the second import adds nothing`() = runTest {
    val sessions = listOf(session(1_000), session(2_000))
    val tallies = listOf(ListeningTally(LocalDate.parse("2026-12-01"), dune, "skip", 3))
    val books = listOf(StatsBook(dune, "Dune", byteArrayOf(1)))

    assertEquals(expected = 2, actual = dao.import(sessions, tallies, books))
    assertEquals(expected = 0, actual = dao.import(sessions, tallies, books))

    assertEquals(expected = 2, actual = db.listeningSessionDao().all().first().size)
    assertEquals(expected = 3, actual = dao.tallies().single().number)
    assertEquals(expected = "Dune", actual = dao.allBooks().single().name)
  }

  @Test
  fun `a kept book without a cover, import it with a cover, the cover is added and the name kept`() =
    runTest {
      dao.save(StatsBook(dune, "Dune", null))

      val _ = dao.import(emptyList(), emptyList(), listOf(StatsBook(dune, "Other", byteArrayOf(9))))

      val book = dao.allBooks().single()
      assertEquals(expected = "Dune", actual = book.name)
      assertTrue(byteArrayOf(9).contentEquals(book.cover))
    }

  @Test
  fun `sessions of two books, the listened book ids, each once`() = runTest {
    val _ = dao.import(listOf(session(1_000), session(2_000)), emptyList(), emptyList())

    assertEquals(expected = listOf(dune), actual = dao.listenedBookIds())
  }
}
