package voice.features.settings.backup

import android.app.Application
import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import java.util.concurrent.TimeUnit
import voice.core.common.rootGraphAs
import voice.core.initializer.AppInitializer

class AutoBackupWorker(
  context: Context,
  params: WorkerParameters,
) : CoroutineWorker(context, params) {

  override suspend fun doWork(): Result {
    rootGraphAs<AutoBackupGraph>().autoBackups.backUpIfDue()
    return Result.success()
  }
}

class DriveBackupWorker(
  context: Context,
  params: WorkerParameters,
) : CoroutineWorker(context, params) {

  override suspend fun doWork(): Result {
    rootGraphAs<AutoBackupGraph>().driveBackups.backUpIfDue()
    return Result.success()
  }
}

@ContributesTo(AppScope::class)
interface AutoBackupGraph {
  val autoBackups: AutoBackups
  val driveBackups: DriveBackups
}

@ContributesIntoSet(AppScope::class)
@Inject
class ScheduleAutoBackup : AppInitializer {

  override fun onAppStart(application: Application) {
    WorkManager.getInstance(application)
      .enqueueUniquePeriodicWork(
        "autoBackup",
        ExistingPeriodicWorkPolicy.KEEP,
        PeriodicWorkRequestBuilder<AutoBackupWorker>(1, TimeUnit.DAYS).build(),
      )
  }
}
