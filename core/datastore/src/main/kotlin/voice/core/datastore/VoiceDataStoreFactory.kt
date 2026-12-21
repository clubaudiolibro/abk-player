package voice.core.datastore

import android.app.Application
import androidx.datastore.core.DataMigration
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import dev.zacsweers.metro.Inject
import java.io.File
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Inject
class VoiceDataStoreFactory(
  private val json: Json,
  private val context: Application,
) {

  /**
   * With [resetIfDamaged], a file that can't be read starts over from [defaultValue]. Without it,
   * reading fails and the file stays, so nothing the listener wrote is lost.
   */
  fun <T> create(
    serializer: KSerializer<T>,
    defaultValue: T,
    fileName: String,
    migrations: List<DataMigration<T>> = emptyList(),
    resetIfDamaged: Boolean = false,
  ): DataStore<T> {
    return DataStoreFactory.create(
      corruptionHandler =
        if (resetIfDamaged) ReplaceFileCorruptionHandler { defaultValue } else null,
      migrations = migrations,
      serializer =
        KotlinxDataStoreSerializer(
          defaultValue = defaultValue,
          json = json,
          serializer = serializer,
        ),
    ) {
      File(context.applicationContext.filesDir, "datastore/$fileName")
    }
  }

  fun int(
    fileName: String,
    defaultValue: Int,
    migrations: List<DataMigration<Int>> = emptyList(),
  ): DataStore<Int> {
    return create(
      serializer = Int.serializer(),
      defaultValue = defaultValue,
      fileName = fileName,
      migrations = migrations,
    )
  }

  fun boolean(
    fileName: String,
    defaultValue: Boolean,
  ): DataStore<Boolean> {
    return create(
      serializer = Boolean.serializer(),
      defaultValue = defaultValue,
      fileName = fileName,
    )
  }
}
