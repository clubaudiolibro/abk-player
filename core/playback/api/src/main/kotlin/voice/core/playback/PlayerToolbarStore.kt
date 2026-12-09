package voice.core.playback

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.SetSerializer
import voice.core.datastore.VoiceDataStoreFactory

@Serializable
enum class PlayerToolbarAction {
  SleepTimer,
  Speed,
  Bookmarks,
  SkipSilence,
  VolumeBoost,
  Notes,
  KeepScreenOn,
}

/** The toolbar actions the listener hid, so that an action added later shows up by default. */
@SingleIn(AppScope::class)
class HiddenToolbarActionsStore(store: DataStore<Set<PlayerToolbarAction>>) :
  DataStore<Set<PlayerToolbarAction>> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = SetSerializer(PlayerToolbarAction.serializer()),
      fileName = "hiddenToolbarActions",
      defaultValue = emptySet(),
    ),
  )
}
