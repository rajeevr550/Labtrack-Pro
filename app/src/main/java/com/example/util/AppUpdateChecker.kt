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
    data object UpToDate : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

object AppUpdateChecker {
    private const val DEFAULT_REPO = "rajeevr550/Labtrack-Pro"
    private const val RELEASE_TAG = "latest-apk"

    private val versionCodeRegex = Regex("""versionCode=(\d+)""")
    private val versionNameRegex = Regex("""versionName=([A-Za-z0-9._-]+)""")
    private val apkAssetUrlRegex = Regex(""""browser_download_url"\s*:\s*"([^"]+\.apk)"""")
    private val htmlUrlRegex = Regex(""""html_url"\s*:\s*"(https://github\.com/[^"]+/releases/[^"]+)"""")
    private val publishedAtRegex = Regex(""""published_at"\s*:\s*"([^"]+)"""")

    fun parseGitHubReleaseUpdate(
        jsonBody: String,
        currentVersionCode: Int,
        repo: String = DEFAULT_REPO
    ): UpdateCheckResult {
        if (jsonBody.isBlank()) return UpdateCheckResult.UpToDate

        val remoteCode = versionCodeRegex.find(jsonBody)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: return UpdateCheckResult.UpToDate

        if (remoteCode <= currentVersionCode) {
            return UpdateCheckResult.UpToDate
        }

        val remoteName = versionNameRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.isNotBlank() }
            ?: "Build $remoteCode"

        val downloadUrl = apkAssetUrlRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("https://") }
            ?: "https://github.com/$repo/releases/latest/download/LabTrack-Pro.apk"

        val releasePageUrl = htmlUrlRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.takeIf { it.startsWith("https://") }
            ?: "https://github.com/$repo/releases/tag/$RELEASE_TAG"

        val publishedAt = publishedAtRegex.find(jsonBody)?.groupValues?.getOrNull(1)
            ?.take(10)
            .orEmpty()

        return UpdateCheckResult.UpdateAvailable(
            AppUpdateInfo(
                versionCode = remoteCode,
                versionName = remoteName,
                downloadUrl = downloadUrl,
                releasePageUrl = releasePageUrl,
                publishedAt = publishedAt
            )
        )
    }

    suspend fun checkForUpdate(
        currentVersionCode: Int = BuildConfig.VERSION_CODE,
        repo: String = BuildConfig.GITHUB_REPO
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val tagEndpoint = "https://api.github.com/repos/$repo/releases/tags/$RELEASE_TAG"
        val latestEndpoint = "https://api.github.com/repos/$repo/releases/latest"

        val firstAttempt = fetchReleaseJson(tagEndpoint)
        val jsonResult = if (firstAttempt.statusCode == 404) {
            fetchReleaseJson(latestEndpoint)
        } else {
            firstAttempt
        }

        if (jsonResult.errorMessage != null) {
            return@withContext UpdateCheckResult.Error(jsonResult.errorMessage)
        }
        if (jsonResult.statusCode == 404) {
            return@withContext UpdateCheckResult.UpToDate
        }
        if (jsonResult.statusCode !in 200..299) {
            return@withContext UpdateCheckResult.Error("GitHub returned HTTP ${jsonResult.statusCode}")
        }

        parseGitHubReleaseUpdate(
            jsonBody = jsonResult.body,
            currentVersionCode = currentVersionCode,
            repo = repo
        )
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

    private fun fetchReleaseJson(endpoint: String): HttpResponse {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL(endpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "LabTrackPro-Android")
            }
            val code = connection.responseCode
            val body = if (code in 200..299) {
                connection.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            HttpResponse(statusCode = code, body = body)
        } catch (e: Exception) {
            HttpResponse(statusCode = -1, errorMessage = e.localizedMessage ?: "Network unavailable")
        } finally {
            connection?.disconnect()
        }
    }
}
