package com.example.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val LATEST_RELEASE_API_URL =
    "https://api.github.com/repos/paoh50311/KhamVoice/releases/latest"
const val RELEASES_PAGE_URL =
    "https://github.com/paoh50311/KhamVoice/releases/latest"

sealed interface UpdateCheckState {
    data object Checking : UpdateCheckState
    data class Result(
        val latestTag: String,
        val releaseName: String,
        val downloadUrl: String,
        val releasePageUrl: String,
        val hasDirectApk: Boolean,
        val isNewerThanInstalled: Boolean
    ) : UpdateCheckState

    data class Error(val message: String) : UpdateCheckState
}

object AppUpdateChecker {

    suspend fun checkLatestRelease(installedVersionName: String): UpdateCheckState =
        withContext(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val url = URL(LATEST_RELEASE_API_URL)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("User-Agent", "KhamVoice-Android")
                }

                val statusCode = connection.responseCode
                if (statusCode == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@withContext UpdateCheckState.Error(
                        "လက်ရှိတွင် ထုတ်ဝေထားသော Release မရှိသေးပါ။"
                    )
                }
                if (statusCode !in 200..299) {
                    return@withContext UpdateCheckState.Error(
                        "အပ်ဒိတ်စစ်ဆေး၍ မရပါ (HTTP $statusCode)။"
                    )
                }

                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val tagName = json.optString("tag_name").trim()
                val releaseName = json.optString("name", tagName).trim().ifBlank { tagName }
                val htmlUrl = json.optString("html_url", RELEASES_PAGE_URL)
                    .trim()
                    .ifBlank { RELEASES_PAGE_URL }

                var apkUrl: String? = null
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").lowercase()
                        val download = asset.optString("browser_download_url").trim()
                        if (name.endsWith(".apk") && download.isNotBlank()) {
                            apkUrl = download
                            break
                        }
                    }
                }

                UpdateCheckState.Result(
                    latestTag = tagName.ifBlank { "latest" },
                    releaseName = releaseName,
                    downloadUrl = apkUrl ?: htmlUrl,
                    releasePageUrl = htmlUrl,
                    hasDirectApk = apkUrl != null,
                    isNewerThanInstalled = isVersionNewer(tagName, installedVersionName)
                )
            } catch (e: Exception) {
                UpdateCheckState.Error(
                    "အင်တာနက်ချိတ်ဆက်မှုကို စစ်ဆေးပြီး ထပ်မံကြိုးစားပါ။"
                )
            } finally {
                connection?.disconnect()
            }
        }

    private fun isVersionNewer(remoteTag: String, installedVersion: String): Boolean {
        val remoteParts = parseNumericParts(remoteTag)
        val localParts = parseNumericParts(installedVersion)
        if (remoteParts.isEmpty()) return true
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        return Regex("\\d+")
            .findAll(version)
            .mapNotNull { it.value.toIntOrNull() }
            .toList()
    }
}
