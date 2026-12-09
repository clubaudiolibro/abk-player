package voice.core.data.repo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.scale
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import voice.core.data.ListeningSession
import voice.core.data.ListeningTally
import voice.core.data.StatsBook
import voice.core.data.repo.internals.dao.ListeningArchiveDao

private const val THUMBNAIL_SIZE = 128

@ContributesBinding(AppScope::class)
public class ListeningArchiveImpl
internal constructor(
  private val dao: ListeningArchiveDao,
  private val bookRepo: BookRepository,
  private val contentRepo: BookContentRepo,
) : ListeningArchive {

  override fun books(): Flow<List<StatsBook>> = dao.books()

  override suspend fun keepBooks() {
    val kept = dao.allBooks().associateBy { it.bookId }
    val books = bookRepo.all().associateBy { it.id }
    dao.listenedBookIds().forEach { id ->
      val known = kept[id]
      val book = books[id]
      val duration = known?.durationMillis ?: book?.duration?.takeIf { it > 0 }
      if (known?.cover != null && known.durationMillis == duration) return@forEach
      val content = if (book == null) contentRepo.get(id) else null
      val name = book?.name ?: content?.metadata?.name ?: known?.name ?: return@forEach
      val thumbnail =
        known?.cover
          ?: (book?.cover ?: content?.metadata?.cover)?.let {
            withContext(Dispatchers.IO) { thumbnail(it) }
          }
      if (known == null || thumbnail !== known.cover || duration != known.durationMillis) {
        dao.save(StatsBook(id, name, thumbnail, duration))
      }
    }
  }

  override suspend fun tallies(): List<ListeningTally> = dao.tallies()

  override suspend fun merge(
    sessions: List<ListeningSession>,
    tallies: List<ListeningTally>,
    books: List<StatsBook>,
  ): Int = dao.merge(sessions, tallies, books)
}

private fun thumbnail(file: File): ByteArray? {
  if (!file.exists()) return null
  val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
  BitmapFactory.decodeFile(file.path, bounds)
  val longest = max(bounds.outWidth, bounds.outHeight)
  if (longest <= 0) return null
  var sampleSize = 1
  while (longest / (sampleSize * 2) >= THUMBNAIL_SIZE) {
    sampleSize *= 2
  }
  val bitmap =
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sampleSize })
      ?: return null
  val scale = THUMBNAIL_SIZE.toFloat() / max(bitmap.width, bitmap.height)
  val scaled =
    if (scale < 1F) {
      bitmap.scale(
        (bitmap.width * scale).roundToInt().coerceAtLeast(1),
        (bitmap.height * scale).roundToInt().coerceAtLeast(1),
      )
    } else {
      bitmap
    }
  val format =
    if (Build.VERSION.SDK_INT >= 30) {
      Bitmap.CompressFormat.WEBP_LOSSY
    } else {
      @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
    }
  return ByteArrayOutputStream().use { out ->
    if (scaled.compress(format, 80, out)) out.toByteArray() else null
  }
}
