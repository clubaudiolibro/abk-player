package voice.core.ui

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import voice.core.datastore.VoiceDataStoreFactory

@SingleIn(AppScope::class)
class ThemeColorSchemeStore(store: DataStore<ThemeColorScheme>) :
  DataStore<ThemeColorScheme> by store {

  // the other palettes are gone: who picked one gets the ABK Player colors
  override val data: Flow<ThemeColorScheme> =
    store.data.map { if (it == ThemeColorScheme.Dynamic) it else ThemeColorScheme.VoiceBlue }

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = ThemeColorScheme.serializer(),
      fileName = "themeColorScheme",
      defaultValue = ThemeColorScheme.VoiceBlue,
    ),
  )
}
