@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.RoundedPolygon
import voice.core.data.BookId
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.bookText

// StepBased lets a word break. This shrinks until the text fits and no word breaks.
private data class ShrinkToFit(
  val min: TextUnit,
  val max: TextUnit,
) : TextAutoSize {
  override fun TextAutoSizeLayoutScope.getFontSize(
    constraints: Constraints,
    text: AnnotatedString,
  ): TextUnit {
    var size = max
    while (size > min) {
      val layout = performLayout(constraints, text, size)
      val wordBreaks =
        (0 until layout.lineCount - 1)
          .map { layout.getLineEnd(it) }
          .any { it in 1 until text.length && text[it - 1].inWord() && text[it].inWord() }
      if (!layout.hasVisualOverflow && !wordBreaks) break
      size = (size.value - 1).sp
    }
    return size
  }
}

// these scripts have no spaces, so a line can break between any two letters
private val scriptsWithoutSpaces =
  setOf(
    Character.UnicodeScript.HAN,
    Character.UnicodeScript.HIRAGANA,
    Character.UnicodeScript.KATAKANA,
    Character.UnicodeScript.THAI,
  )

private fun Char.inWord(): Boolean =
  isLetter() && Character.UnicodeScript.of(code) !in scriptsWithoutSpaces

// a line height in sp stays as it is when the text shrinks
private fun TextStyle.shrinkable(): TextStyle =
  copy(lineHeight = (lineHeight.value / fontSize.value).em)

@Composable
internal fun WideFactTile(
  fact: WideFact,
  onBookClick: (BookId) -> Unit,
) {
  when (fact) {
    is WideFact.WhenYouListen -> WhenYouListenTile(fact)
    is WideFact.MostListened ->
      BookTile(
        book = fact.book,
        label = stringResource(StringsR.string.listening_stats_most_listened),
        line = listenedText(fact.listened),
        onBookClick = onBookClick,
      )
    is WideFact.Forecast ->
      BookTile(
        book = fact.book,
        label =
          stringResource(StringsR.string.listening_stats_forecast_left, listenedText(fact.left)),
        line = fact.dayText(),
        onBookClick = onBookClick,
      )
  }
}

private const val FIRST_HOUR = 5
private val PartGap = 8.dp
private val PartPadding = 4.dp
private val PartLabelMinSize = 11.sp

@Composable
private fun WhenYouListenTile(fact: WideFact.WhenYouListen) {
  val hours = List(24) { (it + FIRST_HOUR) % 24 }
  val top = fact.top
  Surface(
    shape = MaterialTheme.shapes.extraLargeIncreased,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
      Text(
        text = stringResource(StringsR.string.listening_stats_when),
        style = MaterialTheme.typography.titleMediumEmphasized,
        modifier = Modifier.semantics { heading() },
      )
      Spacer(Modifier.height(12.dp))
      Bars(
        bars = hours.map { fact.hours[it] },
        labels = hourLabels(hours),
        color = {
          if (hours[it] in top.hours) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3F)
          }
        },
        modifier = Modifier.height(64.dp),
      )
      Spacer(Modifier.height(12.dp))
      BoxWithConstraints {
        val measurer = rememberTextMeasurer()
        val style = MaterialTheme.typography.labelMedium.copy(fontSize = PartLabelMinSize)
        val widest =
          with(LocalDensity.current) {
            DayPart.entries.maxOf { measurer.measure(it.label(), style).size.width }.toDp()
          }
        // as many in a row as leave room for the longest label, like "Nachmittag"
        val inRow =
          listOf(4, 2).firstOrNull {
            widest <= (maxWidth - PartGap * (it - 1)) / it - PartPadding * 2
          } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(PartGap)) {
          DayPart.entries.chunked(inRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(PartGap)) {
              row.forEach { part ->
                DayPartShare(part, fact.percent(part), top = part == top, Modifier.weight(1F))
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DayPartShare(
  part: DayPart,
  percent: Int,
  top: Boolean,
  modifier: Modifier = Modifier,
) {
  val color =
    if (top) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceContainerHighest
  Column(
    modifier
      .background(color, MaterialTheme.shapes.large)
      .padding(horizontal = PartPadding, vertical = 6.dp)
      .semantics(mergeDescendants = true) {},
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    val content =
      if (top) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Text(
      text = percentText(percent),
      style = MaterialTheme.typography.titleMediumEmphasized,
      color = content,
    )
    Text(
      text = part.label(),
      style = MaterialTheme.typography.labelMedium,
      color = content,
      maxLines = 1,
      autoSize =
        TextAutoSize.StepBased(
          minFontSize = PartLabelMinSize,
          maxFontSize = MaterialTheme.typography.labelMedium.fontSize,
        ),
    )
  }
}

@Composable
private fun BookTile(
  book: StatsBookViewState,
  label: String,
  line: String,
  onBookClick: (BookId) -> Unit,
) {
  val shape = MaterialTheme.shapes.extraLargeIncreased
  Surface(
    shape = shape,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier =
      Modifier.fillMaxWidth()
        .clip(shape)
        .then(
          if (book.inLibrary) {
            Modifier.clickable(role = Role.Button) { onBookClick(book.id) }
          } else {
            Modifier
          },
        ),
  ) {
    Row(
      Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      BookCover(book, Modifier.size(56.dp))
      Spacer(Modifier.width(16.dp))
      Column(Modifier.weight(1F)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = book.name,
          style = MaterialTheme.typography.titleMedium.bookText(),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = line,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
internal fun SmallFactTiles(
  facts: List<SmallFact>,
  kind: PeriodKind,
  current: Boolean,
) {
  if (facts.isEmpty()) return
  val inRow = if (LocalDensity.current.fontScale >= 1.5F) 1 else 2
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    facts.chunked(inRow).forEachIndexed { row, rowFacts ->
      Row(
        Modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        rowFacts.forEachIndexed { column, fact ->
          SmallFactTile(fact, kind, current, row + column, Modifier.weight(1F).fillMaxHeight())
        }
      }
    }
  }
}

@Composable
private fun SmallFactTile(
  fact: SmallFact,
  kind: PeriodKind,
  current: Boolean,
  index: Int,
  modifier: Modifier = Modifier,
) {
  val (icon, shape) = fact.sticker()
  val color: Color
  val contentColor: Color
  if (index % 2 == 0) {
    color = MaterialTheme.colorScheme.secondaryContainer
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
  } else {
    color = MaterialTheme.colorScheme.primaryContainer
    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
  }
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.extraLarge,
    color = color,
    contentColor = contentColor,
  ) {
    Row(
      Modifier.padding(horizontal = 12.dp, vertical = 12.dp).semantics(mergeDescendants = true) {},
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ShapedIcon(
        icon = icon,
        shape = shape,
        containerColor = contentColor,
        contentColor = color,
        size = 32.dp,
      )
      Spacer(Modifier.width(10.dp))
      Column {
        val style = MaterialTheme.typography.titleLargeEmphasized
        Text(
          text = fact.value(),
          style = style.shrinkable().copy(fontFamily = FontFamily.Default),
          autoSize = ShrinkToFit(min = 12.sp, max = style.fontSize),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = fact.label(kind, current),
          style = MaterialTheme.typography.bodySmall,
        )
      }
    }
  }
}

private fun SmallFact.sticker(): Pair<Int, RoundedPolygon> =
  when (this) {
    is SmallFact.Change -> UiR.drawable.ic_analytics to MaterialShapes.Cookie6Sided
    is SmallFact.LongestDay,
    is SmallFact.LongestMonth -> UiR.drawable.ic_star to MaterialShapes.Cookie9Sided
    is SmallFact.Saved -> UiR.drawable.ic_speed to MaterialShapes.Sunny
    is SmallFact.LongestStretch -> UiR.drawable.ic_hourglass_empty to MaterialShapes.Clover4Leaf
    is SmallFact.Streak -> UiR.drawable.ic_auto_awesome to MaterialShapes.SoftBurst
  }
