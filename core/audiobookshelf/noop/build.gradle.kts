plugins {
  id("voice.library")
  id("voice.compose")
}

dependencies {
  api(projects.core.audiobookshelf.api)
  implementation(projects.core.data.api)
  implementation(projects.core.playback.api)
  implementation(projects.navigation)

  implementation(libs.coil.core)
  implementation(libs.media3.exoplayer)
}
