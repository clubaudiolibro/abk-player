@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import voice.core.audiobookshelf.AudiobookshelfFeature
import voice.core.strings.R as StringsR
import voice.core.ui.AttentionBadge
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.VoiceTheme

@Composable
internal fun LibrarySection(
  folderNames: List<String>,
  foldersWithoutAccess: Boolean,
  audiobookshelfServer: String?,
  useGrid: Boolean,
  onFoldersClick: () -> Unit,
  onAudiobookshelfClick: () -> Unit,
  onUseGridChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  // the tertiary container is a light tone in the dark theme, which glares as a whole island
  val dark = colors.surface.luminance() < 0.5F
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_library_title),
    containerColor =
      if (dark) colors.tertiary.copy(alpha = 0.2F).compositeOver(colors.surfaceContainer)
      else colors.tertiaryContainer,
    contentColor = if (dark) colors.onSurface else colors.onTertiaryContainer,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.library_folders_title),
      onClick = onFoldersClick,
      leading = {
        BadgedBox(
          badge = {
            if (foldersWithoutAccess) {
              AttentionBadge(stringResource(StringsR.string.library_folders_no_access_badge))
            }
          },
        ) {
          ShapedIcon(
            icon = UiR.drawable.ic_folder,
            shape = MaterialShapes.Cookie6Sided,
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            size = IslandIconSize,
          )
        }
      },
      summary = { FolderNames(folderNames) },
    )
    if (AudiobookshelfFeature.enabled) {
      AudiobookshelfRow(audiobookshelfServer, onAudiobookshelfClick)
    }
    Spacer(Modifier.height(8.dp))
    IslandChoices(
      options =
        listOf(
          stringResource(StringsR.string.settings_library_layout_list),
          stringResource(StringsR.string.settings_library_layout_grid),
        ),
      selectedIndex = if (useGrid) 1 else 0,
      onSelect = { onUseGridChange(it == 1) },
      checkedContainerColor = colors.tertiary,
      checkedContentColor = colors.onTertiary,
    )
  }
}

@Composable
private fun FolderNames(folderNames: List<String>) {
  if (folderNames.isEmpty()) {
    Text(stringResource(StringsR.string.settings_library_folders_summary))
    return
  }
  FlowRow(
    modifier = Modifier.padding(top = 4.dp).animateContentSize(),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    folderNames.take(MAX_FOLDER_CHIPS).forEach { name ->
      FolderChip(name)
    }
    if (folderNames.size > MAX_FOLDER_CHIPS) {
      FolderChip("+${folderNames.size - MAX_FOLDER_CHIPS}")
    }
  }
}

@Composable
private fun FolderChip(text: String) {
  Surface(
    shape = CircleShape,
    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14F),
    contentColor = LocalContentColor.current,
  ) {
    Text(
      modifier = Modifier.widthIn(max = 160.dp).padding(horizontal = 10.dp, vertical = 4.dp),
      text = text,
      style = MaterialTheme.typography.labelMedium,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

private const val MAX_FOLDER_CHIPS = 3

@Composable
private fun AudiobookshelfRow(
  server: String?,
  onClick: () -> Unit,
) {
  IslandRow(
    title = stringResource(StringsR.string.audiobookshelf_title),
    onClick = onClick,
    leading = {
      ShapedIcon(
        icon = UiR.drawable.ic_dns,
        shape = MaterialShapes.Cookie9Sided,
        containerColor = MaterialTheme.colorScheme.tertiary,
        contentColor = MaterialTheme.colorScheme.onTertiary,
        size = IslandIconSize,
      )
    },
    summary = {
      if (server != null) {
        Text(
          text = server,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      } else {
        Text(stringResource(StringsR.string.settings_library_audiobookshelf_summary))
      }
    },
  )
}

@Preview
@Composable
private fun LibrarySectionFoldersWithoutAccessPreview() {
  VoiceTheme {
    LibrarySection(
      folderNames = listOf("Audiobooks"),
      foldersWithoutAccess = true,
      audiobookshelfServer = null,
      useGrid = false,
      onFoldersClick = {},
      onAudiobookshelfClick = {},
      onUseGridChange = {},
    )
  }
}
