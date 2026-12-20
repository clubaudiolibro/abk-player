@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.bottomSheet

import android.text.format.Formatter
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.RoundedPolygon
import coil3.compose.AsyncImage
import java.text.NumberFormat
import voice.core.audiobookshelf.download.BookDownloadState
import voice.core.audiobookshelf.download.WaitingFor
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.bookText
import voice.core.ui.entrance
import voice.core.ui.rememberCoverThumbnailRequest
import voice.core.ui.rememberEntranceState
import voice.core.ui.segmentedShape
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.views.CoverShape

private val EditItems =
  listOf(
    BottomSheetItem.Download,
    BottomSheetItem.StopDownload,
    BottomSheetItem.RetryDownload,
    BottomSheetItem.RemoveDownload,
    BottomSheetItem.Select,
    BottomSheetItem.Edit,
    BottomSheetItem.InternetCover,
    BottomSheetItem.FileCover,
    BottomSheetItem.Show,
  )

@Composable
internal fun BookActionsContent(
  book: BookOverviewItemViewState,
  source: BookSource?,
  download: BookDownloadState?,
  bookSize: Long,
  items: List<BottomSheetItem>,
  onItemClick: (BottomSheetItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val entrance = rememberEntranceState()
  Column(
    modifier =
      modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
  ) {
    BookHeader(
      book = book,
      source = source,
      modifier = Modifier.entrance(entrance, 0).padding(horizontal = 8.dp),
    )
    val edits = EditItems.filter { it in items }
    if (edits.isNotEmpty()) {
      Spacer(Modifier.height(20.dp))
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        edits.forEachIndexed { index, item ->
          ActionRow(
            item = item,
            style = item.style(),
            shape = segmentedShape(index, edits.size),
            onClick = { onItemClick(item) },
            modifier = Modifier.entrance(entrance, 1 + index),
            supportingText = item.supportingText(download, bookSize),
            progress =
              (download as? BookDownloadState.Downloading)?.progress?.takeIf {
                item == BottomSheetItem.StopDownload
              },
          )
        }
      }
    }
    if (BottomSheetItem.DeleteBook in items) {
      Spacer(Modifier.height(12.dp))
      ActionRow(
        item = BottomSheetItem.DeleteBook,
        style = BottomSheetItem.DeleteBook.style(),
        shape = MaterialTheme.shapes.largeIncreased,
        onClick = { onItemClick(BottomSheetItem.DeleteBook) },
        modifier = Modifier.entrance(entrance, 1 + edits.size),
        titleColor = MaterialTheme.colorScheme.error,
      )
    }
  }
}

@Composable
private fun BookHeader(
  book: BookOverviewItemViewState,
  source: BookSource?,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val percentFormat = remember { NumberFormat.getPercentInstance() }
  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    AsyncImage(
      modifier = Modifier.size(88.dp).clip(CoverShape),
      model = rememberCoverThumbnailRequest(book.cover),
      placeholder = ColorPainter(colors.surfaceContainerHighest),
      error = painterResource(id = UiR.drawable.album_art),
      contentScale = ContentScale.Crop,
      contentDescription = null,
    )
    Spacer(Modifier.width(16.dp))
    Column(Modifier.weight(1F)) {
      Text(
        text = book.name,
        style = MaterialTheme.typography.titleLargeEmphasized.bookText(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      if (book.author != null) {
        Text(
          text = book.author,
          style = MaterialTheme.typography.bodyMedium.bookText(),
          color = colors.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (source != null) {
        Spacer(Modifier.height(4.dp))
        SourceLine(source)
      }
      Spacer(Modifier.height(10.dp))
      LinearWavyProgressIndicator(
        progress = { book.progress },
        modifier = Modifier.fillMaxWidth(),
        color = colors.primary,
        trackColor = colors.primary.copy(alpha = 0.2F),
        amplitude = { 0F },
      )
      Spacer(Modifier.height(6.dp))
      Row {
        Text(
          modifier = Modifier.weight(1F),
          text =
            stringResource(
              StringsR.string.playback_book_progress_read,
              percentFormat.format(book.progress.toDouble()),
            ),
          style = MaterialTheme.typography.labelMediumEmphasized,
          color = colors.primary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text =
            stringResource(StringsR.string.playback_book_progress_remaining, book.remainingTime),
          style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
          color = colors.onSurfaceVariant,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun SourceLine(source: BookSource) {
  val (icon, text) =
    when (source) {
      BookSource.Device ->
        UiR.drawable.ic_smartphone to stringResource(StringsR.string.book_source_device)
      is BookSource.Server ->
        UiR.drawable.ic_dns to
          when (source.download) {
            BookSource.Download.None -> source.name
            BookSource.Download.Done ->
              stringResource(StringsR.string.book_source_server_downloaded, source.name)
          }
    }
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      painter = painterResource(icon),
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(16.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(
      text = text,
      style = MaterialTheme.typography.labelMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

internal class ActionStyle(
  val shape: RoundedPolygon,
  val container: Color,
  val content: Color,
)

@Composable
internal fun BottomSheetItem.style(): ActionStyle {
  val colors = MaterialTheme.colorScheme
  return when (this) {
    BottomSheetItem.Edit ->
      ActionStyle(MaterialShapes.Pentagon, colors.secondaryContainer, colors.onSecondaryContainer)
    BottomSheetItem.InternetCover ->
      ActionStyle(MaterialShapes.Clover4Leaf, colors.tertiaryContainer, colors.onTertiaryContainer)
    BottomSheetItem.FileCover ->
      ActionStyle(MaterialShapes.Cookie4Sided, colors.primaryContainer, colors.onPrimaryContainer)
    BottomSheetItem.Hide,
    BottomSheetItem.Show ->
      ActionStyle(MaterialShapes.Ghostish, colors.secondaryContainer, colors.onSecondaryContainer)
    BottomSheetItem.Select ->
      ActionStyle(MaterialShapes.Clover8Leaf, colors.primaryContainer, colors.onPrimaryContainer)
    BottomSheetItem.DeleteBook ->
      ActionStyle(MaterialShapes.Cookie9Sided, colors.errorContainer, colors.onErrorContainer)
    BottomSheetItem.Download,
    BottomSheetItem.StopDownload,
    BottomSheetItem.RetryDownload ->
      ActionStyle(MaterialShapes.Sunny, colors.primaryContainer, colors.onPrimaryContainer)
    BottomSheetItem.RemoveDownload ->
      ActionStyle(MaterialShapes.Sunny, colors.surfaceContainerHighest, colors.onSurfaceVariant)
    // the shapes and colors of the status picker
    BottomSheetItem.BookCategoryMarkAsNotStarted ->
      ActionStyle(
        MaterialShapes.Cookie6Sided,
        colors.secondaryContainer,
        colors.onSecondaryContainer,
      )
    BottomSheetItem.BookCategoryMarkAsCurrent ->
      ActionStyle(MaterialShapes.Sunny, colors.primaryContainer, colors.onPrimaryContainer)
    BottomSheetItem.BookCategoryMarkAsCompleted ->
      ActionStyle(MaterialShapes.SoftBurst, colors.tertiaryContainer, colors.onTertiaryContainer)
  }
}

@Composable
internal fun ActionRow(
  item: BottomSheetItem,
  style: ActionStyle,
  shape: Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  title: String = stringResource(item.titleRes),
  titleColor: Color = MaterialTheme.colorScheme.onSurface,
  supportingText: String? = null,
  progress: Float? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val rotation by
    animateFloatAsState(
      targetValue = if (pressed) 45F else 0F,
      animationSpec = spring(dampingRatio = 0.4F, stiffness = Spring.StiffnessMediumLow),
      label = "actionIconRotation",
    )
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    interactionSource = interactionSource,
  ) {
    Row(
      modifier = Modifier.heightIn(min = 68.dp).padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(contentAlignment = Alignment.Center) {
        ShapedIcon(
          icon = item.icon,
          shape = style.shape,
          containerColor = style.container,
          contentColor = style.content,
          size = if (progress != null) 36.dp else 44.dp,
          shapeRotation = rotation,
        )
        if (progress != null) {
          val animatedProgress by animateFloatAsState(progress, label = "downloadProgress")
          CircularProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.size(48.dp),
            strokeWidth = 3.dp,
          )
        }
      }
      Spacer(Modifier.width(16.dp))
      Column(Modifier.weight(1F)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(hyphens = Hyphens.Auto),
          color = titleColor,
        )
        if (supportingText != null) {
          Text(
            text = supportingText,
            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.width(8.dp))
      Icon(
        painter = painterResource(UiR.drawable.ic_chevron_right),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun BottomSheetItem.supportingText(
  download: BookDownloadState?,
  bookSize: Long,
): String? {
  val context = LocalContext.current
  return when (this) {
    BottomSheetItem.Download ->
      bookSize.takeIf { it > 0 }?.let { Formatter.formatShortFileSize(context, it) }
    BottomSheetItem.StopDownload -> {
      val downloading = download as? BookDownloadState.Downloading ?: return null
      when (downloading.waitingFor) {
        WaitingFor.Wifi -> stringResource(StringsR.string.book_download_waiting_for_wifi)
        WaitingFor.Connection ->
          stringResource(StringsR.string.book_download_waiting_for_connection)
        null ->
          if (downloading.totalBytes > 0) {
            stringResource(
              StringsR.string.book_download_progress,
              Formatter.formatShortFileSize(context, downloading.downloadedBytes),
              Formatter.formatShortFileSize(context, downloading.totalBytes),
            )
          } else {
            NumberFormat.getPercentInstance().format(downloading.progress)
          }
      }
    }
    BottomSheetItem.RetryDownload -> stringResource(StringsR.string.book_download_failed)
    BottomSheetItem.RemoveDownload ->
      (download as? BookDownloadState.Downloaded)?.let {
        stringResource(
          StringsR.string.audiobookshelf_settings_downloads_used,
          Formatter.formatShortFileSize(context, it.bytes),
        )
      }
    else -> null
  }
}
