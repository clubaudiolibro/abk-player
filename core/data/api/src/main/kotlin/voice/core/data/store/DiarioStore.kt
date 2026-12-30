package voice.core.data.store

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import voice.core.datastore.VoiceDataStoreFactory

@Serializable
public data class Diario(
  val email: String? = null,
  val refreshToken: String? = null,
  val signedOut: Boolean = false,
  val rows: List<DiarioRow> = emptyList(),
  val syncedAt: String? = null,
  val fetchedAtMillis: Long? = null,
  val checkedAtMillis: Long? = null,
  // what the Toolbox already has: the hash of the last chart sent, by book
  val sentCurves: Map<String, Int> = emptyMap(),
) {
  val connected: Boolean
    get() = refreshToken != null
}

@Serializable
public data class DiarioRow(
  val pos: Int = 0,
  val titolo: String = "",
  @SerialName("anno_ascolto") val annoAscolto: String = "",
  val autore: String = "",
  @SerialName("consigliato_da") val consigliatoDa: String = "",
  val durata: String = "",
  @SerialName("fine_ascolto") val fineAscolto: String = "",
  val fisico: String = "",
  val genere: String = "",
  val narratore: String = "",
  val stato: String = "",
  val voto: String = "",
)

@SingleIn(AppScope::class)
public class DiarioStore(store: DataStore<Diario>) : DataStore<Diario> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = Diario.serializer(),
      fileName = "diario",
      defaultValue = Diario(),
      resetIfDamaged = true,
    ),
  )
}
