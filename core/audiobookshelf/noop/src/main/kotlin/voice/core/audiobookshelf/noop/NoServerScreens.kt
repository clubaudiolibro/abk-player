package voice.core.audiobookshelf.noop

import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

// every destination needs an entry, but nothing in the app leads to these screens without a server
@BindingContainer
@ContributesTo(AppScope::class)
object NoServerScreens {

  @Provides
  @IntoSet
  fun audiobookshelfLoginNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.AudiobookshelfLogin> { key -> NavEntry(key) {} }

  @Provides
  @IntoSet
  fun audiobookshelfSettingsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.AudiobookshelfSettings> { key -> NavEntry(key) {} }
}
