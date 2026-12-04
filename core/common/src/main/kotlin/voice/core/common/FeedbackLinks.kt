package voice.core.common

import android.os.Build
import androidx.core.net.toUri

/** Where listeners can get help and tell about their ideas and problems. */
object FeedbackLinks {

  const val HOME = "https://github.com/clubaudiolibro/abk-player"
  const val QUESTIONS = "$HOME/issues"
  const val IDEAS = "$HOME/issues"
  const val FAQ = "$HOME#readme"
  const val PRIVACY_POLICY = "$HOME/blob/main/PRIVACY.md"
  const val EMAIL = "audiobook@posteo.de"

  /** ABK Player asks for no donations: the support screen is for Voice's developer. */
  val showSupport: Boolean = false

  /** ABK Player has a single listener for now, so the help and feedback links lead nowhere. */
  val showHelp: Boolean = false

  /** A new bug report, filled in with the app version and the device. */
  fun bugReport(versionName: String): String {
    return "$HOME/issues/new"
      .toUri()
      .buildUpon()
      .appendQueryParameter("template", "bug.yml")
      .appendQueryParameter("version", versionName)
      .appendQueryParameter("androidversion", Build.VERSION.SDK_INT.toString())
      .appendQueryParameter("device", Build.MODEL)
      .toString()
  }
}
