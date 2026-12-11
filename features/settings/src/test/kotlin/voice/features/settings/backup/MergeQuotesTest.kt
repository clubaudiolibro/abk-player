package voice.features.settings.backup

import kotlin.test.Test
import kotlin.test.assertEquals
import voice.core.data.store.Quote
import voice.core.data.store.mergeQuotes

class MergeQuotesTest {

  @Test
  fun `a quote already there, import it again, it stays once with its mark`() {
    val current = listOf(Quote(id = 1, text = "Il diario continua", marked = true))
    val imported =
      listOf(Quote(id = 1, text = "Il diario continua"), Quote(id = 2, text = "A malincuore"))

    assertEquals(
      expected = current + Quote(id = 2, text = "A malincuore"),
      actual = mergeQuotes(current, imported),
    )
  }
}
