package voice.features.playbackScreen.view

import java.util.Locale
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ListenedPercentTest {

  private val defaultLocale = Locale.getDefault()

  @BeforeTest
  fun italian() {
    Locale.setDefault(Locale.ITALIAN)
  }

  @AfterTest
  fun restore() {
    Locale.setDefault(defaultLocale)
  }

  @Test
  fun `17,239 percent listened, in Italian, shows 17, 17,2 or 17,23 percent`() {
    assertEquals(expected = "17%", actual = listenedPercent(0.17239, decimals = 0))
    assertEquals(expected = "17,2%", actual = listenedPercent(0.17239, decimals = 1))
    assertEquals(expected = "17,23%", actual = listenedPercent(0.17239, decimals = 2))
  }

  @Test
  fun `a few seconds before the end, it is not yet 100 percent`() {
    assertEquals(expected = "99%", actual = listenedPercent(0.9999, decimals = 0))
    assertEquals(expected = "99,99%", actual = listenedPercent(0.99996, decimals = 2))
    assertEquals(expected = "100%", actual = listenedPercent(1.0, decimals = 0))
  }

  @Test
  fun `29 percent stays 29 percent, and whole numbers keep their decimals`() {
    assertEquals(expected = "29%", actual = listenedPercent(0.29, decimals = 0))
    assertEquals(expected = "29,00%", actual = listenedPercent(29.0 / 100, decimals = 2))
  }
}
