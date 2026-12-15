package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releasePageUrl: String,
    val publishedAt: String = ""
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(
        val remoteVersionCode: Int? = null,
        val remoteVersionName: String? = null
    ) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateChecker {
    private const val DEFAULT_REPO = "rajeevr550/Labtrack-Pro"
    private const val RELEASE_TAG = "latest-apk"
    private const val MAX_REDIRECTS = 5

    private val bodyVersionCodeRegex = Regex("""versionCode=(\d+)""")
    private val jsonVersionCodeRegex = Regex(""""versionCode"\s*:\s*(\d+)""")
    private val bodyVersionNameRegex = Regex("""versionName=([A-Za-z0-9._-]+)""")
    private val jsonVersionNameRegex = Regex(""""versionName"\s*:\s*"([^"]+)"""")
    private val apkAssetUrlRegex = Regex(""""(?:browser_download_url|downloadUrl)"\s*:\s*"([^"]+\.apk)"""")
    private val htmlUrlRegex = Regex(""""(?:html_url|releasePageUrl)"\s*:\s*"(https://github\.com/[^"]+/releases/[^"]+)"""")
    private val publishedAtRegex = Regex(""""published(?:_at|At)"\s*:\s*"([^"]+)"""")

    fun releasePageUrl(repo: String = BuildConfig.GITHUB_REPO): String =
        "https://github.com/$repo/releases/tag/$RELEASE_TAG"

    fun directApkUrl(repo: String = BuildConfig.GITHUB_REPO): String =
        "https://github.com/$repo/releases/download/$RELEASE_TAG/LabTrack-Pro.apk"

    fun webAppUrl(repo: String = BuildConfig.GITHUB_REPO): String {
        val parts = repo.split("/")
        val owner = parts.getOrNull(0)?.lowercase().orEmpty()
        val name = parts.getOrNull(1).orEmpty()
        return if (owner.isNotBlank() && name.isNotBlank()) {
            "https://$owner.github.io/$name/"
        } else {
            "https://rajeevr550.github.io/Labtrack-Pro/"
        }
    }

    fun parseGitHubReleaseUpdate(
        jsonBody: String,
        currentVersionCode: Int,
        repo: String = DEFAULT_REPO
    ): UpdateCheckResult {
        if (jsonBody.isBlank()) return UpdateCheckResult.UpToDate()

        val remoteCode = jsonVersionCodeRegex.find(jsonBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: bodyVersionCodeRegex.find(jsonBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return UpdateCheckResult.UpToDate()

        val remoteName = jsonVersionNameRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: bodyVersionNameRegex.find(jsonBody)?.groupValues?.getOrNull(1)
                ?.takeIf { it.isNotBlank() }
            ?: "Build $remoteCode"

        if (remoteCode <= currentVersionCode) {
            return UpdateCheckResult.UpToDate(
                remoteVersionCode = remoteCode,
                remoteVersionName = remoteName
            )
        }

        val downloadUrl = apkAssetUrlRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("https://") }
            ?: directApkUrl(repo)

        val releasePage = htmlUrlRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("https://") }
            ?: releasePageUrl(repo)

        val publishedAt = publishedAtRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.take(10)
            .orEmpty()

        return UpdateCheckResult.UpdateAvailable(
            AppUpdateInfo(
                versionCode = remoteCode,
                versionName = remoteName,
                downloadUrl = downloadUrl,
                releasePageUrl = releasePage,
                publishedAt = publishedAt
            )
        )
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        repo: String = BuildConfig.GITHUB_REPO
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cacheBust = System.currentTimeMillis()
        // 1. Primary: direct version.json release asset (no GitHub REST API 60/hr IP rate limit)
        val versionJsonEndpoint =
            "https://github.com/$repo/releases/download/$RELEASE_TAG/version.json?t=$cacheBust"
        val assetAttempt = fetchUrlText(versionJsonEndpoint, acceptHeader = "application/json")
        if (assetAttempt.statusCode in 200..299 && assetAttempt.body.contains("versionCode")) {
            return@withContext parseGitHubReleaseUpdate(
                jsonBody = assetAttempt.body,
                currentVersionCode = currentVersionCode,
                repo = repo
            )
        }

        // 2. Fallback: GitHub Releases REST API (backwards-compatible with older releases)
        val tagEndpoint = "https://api.github.com/repos/$repo/releases/tags/$RELEASE_TAG"
        val latestEndpoint = "https://api.github.com/repos/$repo/releases/latest"

        val firstAttempt = fetchUrlText(tagEndpoint, acceptHeader = "application/vnd.github+json")
        val jsonResult = if (firstAttempt.statusCode == 404) {
            fetchUrlText(latestEndpoint, acceptHeader = "application/vnd.github+json")
        } else {
            firstAttempt
        }

        if (jsonResult.errorMessage != null) {
            return@withContext UpdateCheckResult.Error(jsonResult.errorMessage)
        }
        if (jsonResult.statusCode == 404) {
            return@withContext UpdateCheckResult.Error(
                "Release not found (404) on $repo. If your GitHub repo is Private, make it Public or tap 'Open Releases' to download in browser."
            )
        }
        if (jsonResult.statusCode == 403) {
            return@withContext UpdateCheckResult.Error(
                "GitHub rate limit reached (403). Please try again shortly or tap 'Open Releases'."
            )
        }
        if (jsonResult.statusCode !in 200..299) {
            return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${jsonResult.statusCode}")
        }

        val parsed = parseGitHubReleaseUpdate(
            jsonBody = jsonResult.body,
            currentVersionCode = currentVersionCode,
            repo = repo
        )
        if (parsed is UpdateCheckResult.UpToDate && parsed.remoteVersionCode == null) {
            return@withContext UpdateCheckResult.Error(
                "Latest GitHub release is missing version metadata. Push a new build or tap 'Open Releases'."
            )
        }
        parsed
    }

    fun openApkDownloadInBrowser(context: Context, url: String): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private data class HttpResponse(
        val statusCode: Int,
        val body: String = "",
        val errorMessage: String? = null
    )

    private fun fetchUrlText(endpoint: String, acceptHeader: String): HttpResponse {
        var currentUrl = endpoint
        for (redirectCount in 0..MAX_REDIRECTS) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(currentUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    useCaches = false
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", acceptHeader)
                    setRequestProperty("Cache-Control", "no-cache")
                    setRequestProperty("User-Agent", "LabTrackPro-Android")
                }
                val code = connection.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                    if (location.isNullOrBlank()) {
                        return HttpResponse(statusCode = code)
                    }
                    currentUrl = URL(url, location).toString()
                    continue
                }
                val body = if (code in 200..299) {
                    connection.inputStream.bufferedReader().use { it.readText() }
                } else {
                    ""
                }
                return HttpResponse(statusCode = code, body = body)
            } catch (e: Exception) {
                return HttpResponse(statusCode = -1, errorMessage = e.localizedMessage ?: "Network unavailable")
            } finally {
                connection?.disconnect()
            }
        }
        return HttpResponse(statusCode = -1, errorMessage = "Too many redirects")
    }
}
