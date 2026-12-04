package voice.core.playback

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import voice.core.datastore.VoiceDataStoreFactory

/** Whether the time left in the chapter on the playback screen counts in the playback speed. */
@SingleIn(AppScope::class)
class ChapterRemainingAtSpeedStore(store: DataStore<Boolean>) : DataStore<Boolean> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.boolean("chapterRemainingAtSpeed", defaultValue = true),
  )
}
