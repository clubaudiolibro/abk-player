package voice.core.audiobookshelf.noop

import androidx.media3.datasource.DataSource
import androidx.media3.datasource.FileDataSource
import coil3.Uri
import coil3.fetch.Fetcher
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.Multibinds
import dev.zacsweers.metro.Provides
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import voice.core.audiobookshelf.AudiobookshelfConnection
import voice.core.audiobookshelf.AudiobookshelfServer
import voice.core.audiobookshelf.FindServerResult
import voice.core.audiobookshelf.LibrariesPreview
import voice.core.audiobookshelf.LoginResult
import voice.core.audiobookshelf.PendingLogin
import voice.core.audiobookshelf.PickedLibrary
import voice.core.audiobookshelf.ServerAccount
import voice.core.audiobookshelf.ServerBookEdit
import voice.core.audiobookshelf.ServerDownloads
import voice.core.audiobookshelf.ServerEdit
import voice.core.audiobookshelf.ServerLibrary
import voice.core.audiobookshelf.ServerLogin
import voice.core.audiobookshelf.ServerReachability
import voice.core.audiobookshelf.download.BookDownload
import voice.core.audiobookshelf.download.BookDownloadState
import voice.core.data.BookId
import voice.core.playback.di.RemoteMediaDataSource

// ABK Player builds without Audiobookshelf: there is never a server, see
// docs/REINTEGRARE-AUDIOBOOKSHELF.md

@ContributesBinding(AppScope::class)
@Inject
class NoServerAccount : ServerAccount {

  override val connection: Flow<AudiobookshelfConnection?> = flowOf(null)

  override val serverName: Flow<String?> = flowOf(null)

  override suspend fun isConnected(): Boolean = false

  override suspend fun libraries(): LibrariesPreview? = null

  override suspend fun setLibraries(libraryIds: List<String>) {}

  override suspend fun signOut() {}
}

@ContributesBinding(AppScope::class)
@Inject
class NoServerLibrary : ServerLibrary {

  override val syncing: StateFlow<Boolean> = MutableStateFlow(false)

  override val reachability: StateFlow<ServerReachability> =
    MutableStateFlow(ServerReachability.Unknown)

  override val unavailableBooks: Flow<Set<BookId>> = flowOf(emptySet())

  override val libraries: Flow<List<PickedLibrary>> = flowOf(emptyList())

  override fun sync(force: Boolean) {}

  override suspend fun updateBook(
    bookId: BookId,
    edit: ServerBookEdit,
  ): ServerEdit = ServerEdit.Failed
}

@ContributesBinding(AppScope::class)
@Inject
class NoServerDownloads : ServerDownloads {

  override val states: Flow<Map<BookId, BookDownloadState>> = flowOf(emptyMap())

  override val books: Flow<List<BookDownload>> = flowOf(emptyList())

  override val usedBytes: Flow<Long> = flowOf(0L)

  override val downloadOverMobileData: Flow<Boolean> = flowOf(false)

  override suspend fun setDownloadOverMobileData(enabled: Boolean) {}

  override suspend fun download(bookId: BookId) {}

  override suspend fun remove(bookId: BookId) {}

  override suspend fun removeAll() {}

  override suspend fun shouldAskForNotifications(): Boolean = false

  override suspend fun onAskedForNotifications() {}
}

@ContributesBinding(AppScope::class)
@Inject
class NoServerLogin : ServerLogin {

  override suspend fun findServer(address: String): FindServerResult = FindServerResult.NotFound

  override suspend fun login(
    server: AudiobookshelfServer,
    username: String,
    password: String,
  ): LoginResult = LoginResult.Failed

  override suspend fun preview(login: PendingLogin): LibrariesPreview? = null

  override suspend fun connect(
    login: PendingLogin,
    libraryIds: List<String>,
  ) {}

  override suspend fun renewLogin(login: PendingLogin): Boolean = false
}

@BindingContainer
@ContributesTo(AppScope::class)
object NoServerModule {

  // only server books play from here, and there are none
  @Provides
  @RemoteMediaDataSource
  private fun remoteMediaDataSourceFactory(): DataSource.Factory = FileDataSource.Factory()
}

@ContributesTo(AppScope::class)
interface NoServerCoversGraph {

  // the server covers were the only extra cover fetchers
  @Multibinds(allowEmpty = true) fun coverFetchers(): Set<Fetcher.Factory<Uri>>
}
