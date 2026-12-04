package voice.features.settings.backup

import kotlin.test.Test
import kotlin.test.assertEquals

class MergeNotesTest {

  @Test
  fun importIntoEmptyNotes() {
    assertEquals("Solome", mergeNotes(current = "", imported = "Solome"))
  }

  @Test
  fun importAddsBelowTheCurrentNotes() {
    assertEquals("William\n\nSolome", mergeNotes(current = "William\n", imported = "Solome"))
  }

  @Test
  fun importOfNotesAlreadyThereChangesNothing() {
    assertEquals(
      "William\n\nSolome",
      mergeNotes(current = "William\n\nSolome", imported = "Solome"),
    )
  }
}
