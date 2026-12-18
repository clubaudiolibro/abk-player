@file:Suppress("ComposeCompositionLocalUsage")

package voice.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** How the ambient screen looks. */
@Serializable
enum class AmbientStyle {
  /** The cover on top, animated waves below it. */
  @SerialName("wave") Wave,

  /** The cover as a slowly turning disc in a nebula, with a star for each chapter. */
  @SerialName("nebula") Nebula,
}

/** Provided by the activity from [AmbientStyleStore]. */
val LocalAmbientStyle = staticCompositionLocalOf { AmbientStyle.Wave }
