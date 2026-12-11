package voice.core.data.store

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import voice.core.datastore.VoiceDataStoreFactory

/**
 * The start of a passage heard in a book, kept to find and mark it in the printed book later. [id]
 * is when it was written down.
 */
@Serializable
public data class Quote(
  val id: Long,
  val text: String,
  val bookName: String? = null,
  val chapter: Int? = null,
  val marked: Boolean = false,
)

@SingleIn(AppScope::class)
public class QuotesStore(store: DataStore<List<Quote>>) : DataStore<List<Quote>> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = ListSerializer(Quote.serializer()),
      fileName = "quotes",
      defaultValue = emptyList(),
    ),
  )
}

/** Adds the imported quotes that aren't there yet, so that importing never loses one. */
public fun mergeQuotes(
  current: List<Quote>,
  imported: List<Quote>,
): List<Quote> {
  val ids = current.mapTo(mutableSetOf()) { it.id }
  return current + imported.filter { it.id !in ids }
}
