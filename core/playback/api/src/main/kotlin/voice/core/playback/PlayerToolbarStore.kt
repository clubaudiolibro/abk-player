package voice.core.playback

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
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

/**
 * The order the listener dragged the toolbar actions into. An action that isn't in it, such as one
 * added later, goes at the end.
 */
@SingleIn(AppScope::class)
class ToolbarActionOrderStore(store: DataStore<List<PlayerToolbarAction>>) :
  DataStore<List<PlayerToolbarAction>> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = ListSerializer(PlayerToolbarAction.serializer()),
      fileName = "toolbarActionOrder",
      defaultValue = emptyList(),
    ),
  )
}

/** All toolbar actions, in [savedOrder] first and the rest in their default order. */
fun orderedToolbarActions(savedOrder: List<PlayerToolbarAction>): List<PlayerToolbarAction> =
  (savedOrder + PlayerToolbarAction.entries).distinct()

/** The most actions the toolbar under the player shows. */
const val MAX_TOOLBAR_ACTIONS = 6

/** The hidden actions plus any shown past [MAX_TOOLBAR_ACTIONS], such as one added later. */
fun effectiveHiddenToolbarActions(
  savedOrder: List<PlayerToolbarAction>,
  hidden: Set<PlayerToolbarAction>,
): Set<PlayerToolbarAction> =
  hidden + orderedToolbarActions(savedOrder).filter { it !in hidden }.drop(MAX_TOOLBAR_ACTIONS)
