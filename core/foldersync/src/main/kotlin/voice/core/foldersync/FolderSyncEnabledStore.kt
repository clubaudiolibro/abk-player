package voice.core.foldersync

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import voice.core.datastore.VoiceDataStoreFactory

// off by default: on one phone the backup moves places and bookmarks to a new phone instead
@SingleIn(AppScope::class)
public class FolderSyncEnabledStore(store: DataStore<Boolean>) : DataStore<Boolean> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.boolean("folderSyncEnabled", defaultValue = false),
  )
}
