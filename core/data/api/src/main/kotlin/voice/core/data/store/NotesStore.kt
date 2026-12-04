package voice.core.data.store

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.builtins.serializer
import voice.core.datastore.VoiceDataStoreFactory

@SingleIn(AppScope::class)
public class NotesStore(store: DataStore<String>) : DataStore<String> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = String.serializer(),
      fileName = "notes",
      defaultValue = "",
    ),
  )
}
