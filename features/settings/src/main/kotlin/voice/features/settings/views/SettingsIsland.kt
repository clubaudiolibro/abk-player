@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.settings.views

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import voice.core.ui.R as UiR

/** A section of rows under a small title, straight on the screen's background. */
@Composable
internal fun SettingsIsland(
  title: String,
  modifier: Modifier = Modifier,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(modifier.fillMaxWidth()) {
    IslandTitle(title)
    Spacer(Modifier.height(2.dp))
    content()
  }
}

internal val IslandContentPadding = 24.dp

/** The icons at the start of the rows of the hidden help section. */
internal val IslandIconSize = 36.dp

@Composable
internal fun IslandTitle(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    modifier =
      modifier.padding(horizontal = IslandContentPadding, vertical = 4.dp).semantics {
        heading()
      },
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
  )
}

/**
 * Its ripple keeps a little distance to the screen's edges, while the text still lines up with the
 * section's title.
 */
@Composable
internal fun IslandRow(
  title: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null,
  summary: (@Composable () -> Unit)? = null,
  trailing: @Composable () -> Unit = { Chevron() },
) {
  IslandRowLayout(
    modifier =
      modifier
        .padding(horizontal = 12.dp)
        .clip(MaterialTheme.shapes.large)
        .clickable(onClick = onClick),
    title = title,
    leading = leading,
    summary = summary,
    trailing = trailing,
  )
}

/** The whole row is the switch for accessibility services. */
@Composable
internal fun IslandSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null,
  summary: (@Composable () -> Unit)? = null,
) {
  IslandRowLayout(
    modifier =
      modifier
        .padding(horizontal = 12.dp)
        .clip(MaterialTheme.shapes.large)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    title = title,
    leading = leading,
    summary = summary,
    trailing = {
      Switch(
        checked = checked,
        onCheckedChange = null,
        modifier = Modifier.scale(0.8F),
        thumbContent = {
          AnimatedVisibility(
            visible = checked,
            enter =
              scaleIn(spring(dampingRatio = 0.4F, stiffness = Spring.StiffnessMedium)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
          ) {
            Icon(
              modifier = Modifier.size(16.dp),
              painter = painterResource(UiR.drawable.ic_check),
              contentDescription = null,
            )
          }
        },
      )
    },
  )
}

@Composable
internal fun IslandCheckboxRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
  leading: (@Composable () -> Unit)? = null,
  enabled: Boolean = true,
) {
  IslandRowLayout(
    modifier =
      modifier
        .padding(horizontal = 12.dp)
        .clip(MaterialTheme.shapes.large)
        .toggleable(
          value = checked,
          enabled = enabled,
          role = Role.Checkbox,
          onValueChange = onCheckedChange,
        )
        .alpha(if (enabled) 1F else 0.38F),
    title = title,
    leading = leading,
    summary = null,
    trailing = { Checkbox(checked = checked, onCheckedChange = null) },
  )
}

/** A row that shows the chosen value and opens a menu with all of them. */
@Composable
internal fun IslandDropdownRow(
  title: String,
  options: List<String>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  summary: (@Composable () -> Unit)? = null,
) {
  var expanded by remember { mutableStateOf(false) }
  Box(modifier) {
    IslandRowLayout(
      modifier =
        Modifier.padding(horizontal = 12.dp).clip(MaterialTheme.shapes.large).clickable(
          role = Role.DropdownList,
        ) {
          expanded = true
        },
      title = title,
      leading = null,
      summary = summary,
      trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = options.getOrElse(selectedIndex) { "" },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
          )
          Icon(
            painter = painterResource(UiR.drawable.ic_arrow_drop_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      },
    )
    Box(Modifier.align(Alignment.BottomEnd).padding(end = 24.dp)) {
      DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        options.forEachIndexed { index, option ->
          val selected = index == selectedIndex
          DropdownMenuItem(
            text = {
              Text(
                text = option,
                color =
                  if (selected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSurface,
              )
            },
            onClick = {
              expanded = false
              onSelect(index)
            },
            trailingIcon =
              if (selected) {
                {
                  Icon(
                    painter = painterResource(UiR.drawable.ic_check),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                  )
                }
              } else {
                null
              },
            modifier = Modifier.semantics { this.selected = selected },
          )
        }
      }
    }
  }
}

/** A row with a value in the accent color on its right. */
@Composable
internal fun IslandValueRow(
  title: String,
  value: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  enabled: Boolean = true,
) {
  IslandRowLayout(
    modifier =
      modifier
        .padding(horizontal = 12.dp)
        .clip(MaterialTheme.shapes.large)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .alpha(if (enabled) 1F else 0.5F),
    title = title,
    leading = null,
    summary = null,
    trailing = {
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
      )
    },
  )
}

@Composable
private fun IslandRowLayout(
  title: String,
  leading: (@Composable () -> Unit)?,
  summary: (@Composable () -> Unit)?,
  trailing: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    leading?.invoke()
    Column(modifier = Modifier.weight(1F)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      if (summary != null) {
        ProvideTextStyle(MaterialTheme.typography.bodySmall) {
          CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
            content = summary,
          )
        }
      }
    }
    trailing()
  }
}

@Composable
internal fun Chevron(modifier: Modifier = Modifier) {
  Icon(
    modifier = modifier,
    painter = painterResource(UiR.drawable.ic_chevron_right),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
