@file:OptIn(ExperimentalMaterial3Api::class)

package voice.features.bookOverview.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.VoiceTheme
import voice.features.bookOverview.search.searchBarSharedBounds

@Composable
internal fun LibraryTopBar(
  showSearch: Boolean,
  showFolderAccessBadge: Boolean,
  showFilter: Boolean,
  isLoading: Boolean,
  scrollBehavior: TopAppBarScrollBehavior?,
  onSearchClick: () -> Unit,
  onFilterClick: () -> Unit,
  onStatsClick: () -> Unit,
  onSettingsClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var showLoading by remember { mutableStateOf(false) }
  LaunchedEffect(isLoading) {
    if (isLoading) {
      delay(3.seconds)
    }
    showLoading = isLoading
  }
  Box(modifier) {
    TopAppBar(
      title = {
        Text(
          text = stringResource(UiR.string.app_name),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      actions = {
        AnimatedVisibility(
          visible = showSearch,
          enter = fadeIn(),
          exit = fadeOut(),
        ) {
          // the search bar grows out of the icon
          IconButton(
            onClick = onSearchClick,
            modifier = Modifier.searchBarSharedBounds(CircleShape).testTag("library_search"),
          ) {
            Icon(
              painter = painterResource(UiR.drawable.ic_search),
              contentDescription = stringResource(StringsR.string.library_search_hint),
            )
          }
        }
        if (showFilter) {
          IconButton(onClick = onFilterClick) {
            Icon(
              painter = painterResource(UiR.drawable.ic_sort),
              contentDescription = stringResource(StringsR.string.library_filter),
            )
          }
        }
        IconButton(onClick = onStatsClick) {
          Icon(
            painter = painterResource(UiR.drawable.ic_bar_chart),
            contentDescription = stringResource(StringsR.string.listening_stats_title),
          )
        }
        SettingsIcon(
          showFolderAccessBadge = showFolderAccessBadge,
          onSettingsClick = onSettingsClick,
        )
      },
      scrollBehavior = scrollBehavior,
    )
    // drawn over the bar's bottom edge so it doesn't push the library down
    AnimatedVisibility(
      visible = showLoading,
      modifier = Modifier.matchParentSize().wrapContentHeight(Alignment.Bottom),
      enter = fadeIn(),
      exit = fadeOut(),
    ) {
      LinearProgressIndicator(Modifier.fillMaxWidth())
    }
  }
}

@Preview
@Composable
private fun LibraryTopBarPreview() {
  VoiceTheme {
    LibraryTopBar(
      showSearch = true,
      showFolderAccessBadge = true,
      showFilter = true,
      isLoading = false,
      scrollBehavior = null,
      onSearchClick = {},
      onFilterClick = {},
      onStatsClick = {},
      onSettingsClick = {},
    )
  }
}
