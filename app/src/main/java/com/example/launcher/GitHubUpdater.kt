package com.example.launcher

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

sealed class FetchReleasesResult {
    data class Success(
        val repo: String,
        val releases: List<GitHubRelease>,
        val latestRelease: GitHubRelease?
    ) : FetchReleasesResult()
    data class Error(val message: String) : FetchReleasesResult()
}

sealed class DownloadApkResult {
    data class Success(val release: GitHubRelease, val apkFile: File) : DownloadApkResult()
    data class Error(val message: String) : DownloadApkResult()
}

/**
 * Multi-repo GitHub Releases HTTPS updater, SHA-256 verified APK downloader,
 * and Android Package Installer handoff via FileProvider.
 */
class GitHubUpdater(
    private val context: Context,
    private val binaryStore: LauncherBinaryStore
) {
    private val userAgent = "TiderelealmsLauncher-Android/${BuildConfig.VERSION_NAME}"

    suspend fun fetchReleases(
        repoInput: String,
        includePrereleases: Boolean,
        existingCache: List<GitHubRelease>
    ): FetchReleasesResult = withContext(Dispatchers.IO) {
        val repo = LauncherVersion.normalizeRepo(repoInput)
            ?: return@withContext FetchReleasesResult.Error("Enter a valid repo like owner/repo")

        val apiUrl = "https://api.github.com/repos/$repo/releases?per_page=30"
        if (!LauncherVersion.isAllowedHttpsUrl(apiUrl, allowAnyGitHubAssetHost = false)) {
            return@withContext FetchReleasesResult.Error("Invalid GitHub URL")
        }

        val existingByTag = existingCache.associateBy { it.tagName }
        var conn: HttpsURLConnection? = null
        try {
            conn = openHttpsGet(apiUrl, accept = "application/vnd.github+json")
            when (val code = conn.responseCode) {
                200 -> {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    val parsed = mutableListOf<GitHubRelease>()
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        if (o.optBoolean("draft", false)) continue
                        val prerelease = o.optBoolean("prerelease", false)
                        if (prerelease && !includePrereleases) continue

                        val tag = o.optString("tag_name", "").trim()
                        if (tag.isEmpty()) continue
                        val relName = o.optString("name", "").ifBlank { tag }
                        val notes = o.optString("body", "").trim()
                        val publishedAt = o.optString("published_at", "")
                        val htmlUrl = o.optString("html_url", "")

                        var apkName = ""
                        var apkUrl = ""
                        var apkSize = 0L
                        var expectedSha = ""
                        val assets = o.optJSONArray("assets")
                        if (assets != null) {
                            for (j in 0 until assets.length()) {
                                val a = assets.getJSONObject(j)
                                val name = a.optString("name", "")
                                if (name.endsWith(".apk", ignoreCase = true)) {
                                    val candidateUrl = a.optString("browser_download_url", "")
                                    if (LauncherVersion.isAllowedHttpsUrl(candidateUrl)) {
                                        apkName = name
                                        apkUrl = candidateUrl
                                        apkSize = a.optLong("size", 0L)
                                        val digest = a.optString("digest", "")
                                        if (digest.startsWith("sha256:", ignoreCase = true)) {
                                            expectedSha = digest.substringAfter(":").trim().lowercase()
                                        }
                                        if (name.contains("release", ignoreCase = true)) break
                                    }
                                }
                            }
                        }

                        val prev = existingByTag[tag]
                        val localPath = if (prev != null && prev.localApkPath.isNotBlank() && File(prev.localApkPath).exists()) {
                            prev.localApkPath
                        } else ""
                        val localSha = if (localPath.isNotBlank()) prev?.localSha256 ?: "" else ""

                        parsed += GitHubRelease(
                            tagName = tag,
                            name = relName,
                            body = notes,
                            publishedAt = publishedAt,
                            prerelease = prerelease,
                            htmlUrl = if (LauncherVersion.isAllowedHttpsUrl(htmlUrl, allowAnyGitHubAssetHost = false)) htmlUrl else "",
                            sourceRepo = repo,
                            apkName = apkName,
                            apkDownloadUrl = apkUrl,
                            apkSizeBytes = apkSize,
                            expectedSha256 = expectedSha,
                            localSha256 = localSha,
                            localApkPath = localPath
                        )
                    }

                    val latest = parsed
                        .filter { includePrereleases || !it.prerelease }
                        .maxWithOrNull { a, b -> LauncherVersion.compare(a.tagName, b.tagName) }

                    FetchReleasesResult.Success(repo, parsed, latest)
                }
                404 -> FetchReleasesResult.Error("Repo '$repo' not found (or private).")
                403 -> FetchReleasesResult.Error("GitHub rate limit reached. Try again later.")
                else -> FetchReleasesResult.Error("GitHub HTTP $code")
            }
        } catch (_: IOException) {
            FetchReleasesResult.Error("Offline — showing cached binary data.")
        } catch (e: Exception) {
            FetchReleasesResult.Error("Check failed: ${e.message ?: "unknown error"}")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadApk(
        profileId: String,
        release: GitHubRelease,
        onProgress: (DownloadProgress) -> Unit
    ): DownloadApkResult = withContext(Dispatchers.IO) {
        if (release.apkDownloadUrl.isBlank() || !LauncherVersion.isAllowedHttpsUrl(release.apkDownloadUrl)) {
            return@withContext DownloadApkResult.Error("No valid HTTPS APK asset found.")
        }
        val target = binaryStore.apkFileFor(profileId, release.tagName, release.apkName)
        val tmp = File(target.parentFile, "${target.name}.part")
        var conn: HttpsURLConnection? = null
        try {
            conn = openHttpsWithRedirects(release.apkDownloadUrl)
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext DownloadApkResult.Error("Download failed (HTTP $code)")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            val md = MessageDigest.getInstance("SHA-256")
            var downloaded = 0L
            var lastEmit = 0L

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(tmp).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buf)
                        if (read < 0) break
                        output.write(buf, 0, read)
                        md.update(buf, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L || read < buf.size) {
                            lastEmit = now
                            onProgress(DownloadProgress(profileId, release.tagName, downloaded, total))
                        }
                    }
                    output.flush()
                }
            }

            if (downloaded <= 0L) {
                tmp.delete()
                return@withContext DownloadApkResult.Error("Downloaded APK was empty.")
            }

            val actualSha = md.digest().joinToString("") { "%02x".format(it) }
            if (release.expectedSha256.isNotBlank() && !actualSha.equals(release.expectedSha256, ignoreCase = true)) {
                tmp.delete()
                return@withContext DownloadApkResult.Error("SHA-256 mismatch! Download discarded.")
            }

            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }

            val updatedRelease = release.copy(
                localApkPath = target.absolutePath,
                localSha256 = actualSha,
                apkSizeBytes = if (release.apkSizeBytes > 0L) release.apkSizeBytes else downloaded
            )
            onProgress(DownloadProgress(profileId, release.tagName, downloaded, downloaded))
            DownloadApkResult.Success(updatedRelease, target)
        } catch (e: kotlinx.coroutines.CancellationException) {
            tmp.delete()
            throw e
        } catch (e: Exception) {
            tmp.delete()
            DownloadApkResult.Error("Download error: ${e.message ?: "failed"}")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun verifySha256(file: File): String = withContext(Dispatchers.IO) {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun openInstallPermissionSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        return runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchApkInstaller(apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openReleaseInBrowser(url: String): Boolean {
        if (!LauncherVersion.isAllowedHttpsUrl(url, allowAnyGitHubAssetHost = false)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun openHttpsGet(urlStr: String, accept: String): HttpsURLConnection {
        val conn = URL(urlStr).openConnection() as HttpsURLConnection
        conn.requestMethod = "GET"
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.instanceFollowRedirects = false
        conn.setRequestProperty("Accept", accept)
        conn.setRequestProperty("User-Agent", userAgent)
        conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        return conn
    }

    private fun openHttpsWithRedirects(initialUrl: String): HttpsURLConnection {
        var currentUrl = initialUrl
        repeat(6) {
            if (!LauncherVersion.isAllowedHttpsUrl(currentUrl)) {
                throw SecurityException("Blocked non-GitHub redirect URL")
            }
            val conn = openHttpsGet(currentUrl, accept = "application/octet-stream")
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IOException("Redirect without Location header")
                currentUrl = loc
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects")
    }
}
