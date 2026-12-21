package voice.core.data.store

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import voice.core.datastore.VoiceDataStoreFactory

@Serializable
public data class AutoBackup(
  val folder: String? = null,
  val lastFile: String? = null,
  val lastBackupMillis: Long? = null,
  val showNotice: Boolean = false,
  val drive: Boolean = false,
  val driveFolderId: String? = null,
  val lastDriveBackupMillis: Long? = null,
  val showDriveNotice: Boolean = false,
)

@SingleIn(AppScope::class)
public class AutoBackupStore(store: DataStore<AutoBackup>) : DataStore<AutoBackup> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = AutoBackup.serializer(),
      fileName = "autoBackup",
      defaultValue = AutoBackup(),
      resetIfDamaged = true,
    ),
  )
}
