plugins {
  id("voice.library")
}

dependencies {
  api(projects.core.audiobookshelf.api)
  implementation(projects.core.data.api)
  implementation(projects.core.playback.api)

  implementation(libs.coil.core)
  implementation(libs.media3.exoplayer)
}
