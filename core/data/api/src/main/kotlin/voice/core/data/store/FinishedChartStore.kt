package voice.core.data.store

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.serialization.Serializable
import voice.core.datastore.VoiceDataStoreFactory

@Serializable public data class FinishedChart(val seenUntilMillis: Long? = null)

@SingleIn(AppScope::class)
public class FinishedChartStore(store: DataStore<FinishedChart>) :
  DataStore<FinishedChart> by store {

  @Inject
  public constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      serializer = FinishedChart.serializer(),
      fileName = "finishedChart",
      defaultValue = FinishedChart(),
    ),
  )
}
