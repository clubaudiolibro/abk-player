package voice.core.playback

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import voice.core.datastore.DurationInSecondsSerializer
import voice.core.datastore.VoiceDataStoreFactory

@SingleIn(AppScope::class)
class LongSeekTimeStore(store: DataStore<Duration>) : DataStore<Duration> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = DurationInSecondsSerializer,
      fileName = "longSeekTime",
      defaultValue = 1.minutes,
    ),
  )
}
