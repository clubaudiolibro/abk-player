package voice.core.data.repo

import kotlinx.coroutines.flow.Flow
import voice.core.data.ListeningSession
import voice.core.data.ListeningTally
import voice.core.data.StatsBook

public interface ListeningArchive {

  public fun books(): Flow<List<StatsBook>>

  // the name and a small cover of each book with listening, while the app still has them
  public suspend fun keepBooks()

  public suspend fun tallies(): List<ListeningTally>

  // keeps what is there and adds the rest. Returns the number of new sessions.
  public suspend fun import(
    sessions: List<ListeningSession>,
    tallies: List<ListeningTally>,
    books: List<StatsBook>,
  ): Int
}
