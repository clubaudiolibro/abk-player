package voice.core.datastore

import android.app.Application
import androidx.datastore.core.CorruptionException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceDataStoreFactoryTest {

  private val application = ApplicationProvider.getApplicationContext<Application>()
  private val factory = VoiceDataStoreFactory(Json, application)

  private fun damagedFile(name: String): File =
    File(application.filesDir, "datastore/$name").apply {
      val _ = parentFile!!.mkdirs()
      writeText("\"cut of")
    }

  @Test
  fun `a damaged file starts over when it may reset`() = runBlocking {
    val _ = damagedFile("resets")
    val store = factory.create(String.serializer(), "default", "resets", resetIfDamaged = true)

    assertEquals(expected = "default", actual = store.data.first())
  }

  @Test
  fun `a damaged file stays as it is otherwise`() {
    val file = damagedFile("stays")
    val store = factory.create(String.serializer(), "default", "stays")

    val _ = assertFailsWith<CorruptionException> { runBlocking { store.data.first() } }

    assertEquals(expected = "\"cut of", actual = file.readText())
  }
}
