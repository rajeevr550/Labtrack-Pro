package com.example

import com.example.util.AppUpdateChecker
import com.example.util.UpdateCheckResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun parseGitHubReleaseUpdate_returnsUpdateAvailable_whenRemoteVersionIsHigher() {
    val sampleJson = """
      {
        "html_url": "https://github.com/rajeevr550/Labtrack-Pro/releases/tag/latest-apk",
        "published_at": "2026-12-15T10:30:00Z",
        "body": "versionCode=108\nversionName=1.8\ncommit=abc123",
        "assets": [
          {
            "name": "LabTrack-Pro.apk",
            "browser_download_url": "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk"
          }
        ]
      }
    """.trimIndent()

    val result = AppUpdateChecker.parseGitHubReleaseUpdate(
      jsonBody = sampleJson,
      currentVersionCode = 107
    )
    assertTrue(result is UpdateCheckResult.UpdateAvailable)
    val info = (result as UpdateCheckResult.UpdateAvailable).info
    assertEquals(108, info.versionCode)
    assertEquals("1.8", info.versionName)
    assertEquals(
      "https://github.com/rajeevr550/Labtrack-Pro/releases/download/latest-apk/LabTrack-Pro.apk",
      info.downloadUrl
    )
    assertEquals("2026-12-15", info.publishedAt)
  }

  @Test
  fun parseGitHubReleaseUpdate_returnsUpToDate_whenVersionIsEqualOrOlder() {
    val sampleJson = """{"body": "versionCode=108\nversionName=1.8"}"""

    assertEquals(
      UpdateCheckResult.UpToDate,
      AppUpdateChecker.parseGitHubReleaseUpdate(sampleJson, currentVersionCode = 108)
    )
    assertEquals(
      UpdateCheckResult.UpToDate,
      AppUpdateChecker.parseGitHubReleaseUpdate(sampleJson, currentVersionCode = 109)
    )
  }

  @Test
  fun parseGitHubReleaseUpdate_returnsUpToDate_whenMetadataMissing() {
    val legacyJson = """{"name": "LabTrack Pro Debug APK", "body": ""}"""
    assertEquals(
      UpdateCheckResult.UpToDate,
      AppUpdateChecker.parseGitHubReleaseUpdate(legacyJson, currentVersionCode = 6)
    )
  }
}
