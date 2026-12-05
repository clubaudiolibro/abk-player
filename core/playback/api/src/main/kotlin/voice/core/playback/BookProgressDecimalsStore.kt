package voice.core.playback

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import voice.core.datastore.VoiceDataStoreFactory

/** How many decimals the listened percentage on the playback screen shows, 0 to 2. */
@SingleIn(AppScope::class)
class BookProgressDecimalsStore(store: DataStore<Int>) : DataStore<Int> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.int("bookProgressDecimals", defaultValue = 0),
  )

  companion object {
    val RANGE = 0..2
  }
}
