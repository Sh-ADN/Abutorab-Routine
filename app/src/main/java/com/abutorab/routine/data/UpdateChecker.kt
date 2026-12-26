package com.abutorab.routine.data

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.squareup.moshi.JsonClass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.util.Locale
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class GitHubAsset(
    val name: String? = null,
    val browser_download_url: String? = null,
    val size: Long = 0L
)

@JsonClass(generateAdapter = true)
data class GitHubRelease(
    val tag_name: String? = null,
    val name: String? = null,
    val body: String? = null,
    val assets: List<GitHubAsset>? = null
)

data class ParsedReleaseMetadata(
    val versionCode: Long,
    val sha256: String?,
    val notes: String
)

data class UpdateReleaseInfo(
    val tagName: String,
    val versionCode: Long,
    val sha256: String?,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

class UpdateChecker internal constructor(
    private val prefs: SharedPreferences,
    private val installedVersionCode: () -> Long,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val client: OkHttpClient = defaultHttpsClient(),
    private val releaseUrl: String = LATEST_RELEASE_URL,
    private val logWarning: (String, Throwable?) -> Unit = { _, _ -> }
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        installedVersionCode = { getInstalledVersionCode(context.applicationContext) },
        nowMillis = { System.currentTimeMillis() },
        client = defaultHttpsClient(),
        releaseUrl = LATEST_RELEASE_URL,
        logWarning = { msg, err ->
            if (err != null) Log.w(TAG, msg, err) else Log.w(TAG, msg)
        }
    )

    fun canCheckNow(): Boolean =
        shouldCheckForUpdate(prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L), nowMillis())

    fun installedVersion(): Long = installedVersionCode()

    suspend fun checkForUpdate(respectCadence: Boolean = true): UpdateReleaseInfo? = withContext(Dispatchers.IO) {
        val now = nowMillis()
        if (respectCadence && !shouldCheckForUpdate(prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L), now)) {
            return@withContext null
        }

        try {
            executeHttpsGet(
                url = releaseUrl,
                headers = mapOf("Accept" to GITHUB_ACCEPT_HEADER)
            )?.use { response ->
                if (!response.isSuccessful) {
                    return@withContext null
                }
                val json = response.body?.string() ?: return@withContext null
                prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, nowMillis()).apply()
                parseGitHubRelease(json, installedVersionCode())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logWarning("Silent update check failure", e)
            null
        }
    }

    private fun executeHttpsGet(
        url: String,
        headers: Map<String, String> = emptyMap()
    ): Response? {
        var currentUrl = url.trim().toHttpUrlOrNull() ?: return null
        if (!currentUrl.isHttps || currentUrl.host.isBlank()) return null

        for (hop in 0..MAX_REDIRECTS) {
            val requestBuilder = Request.Builder().url(currentUrl).get()
            headers.forEach { (k, v) -> requestBuilder.header(k, v) }
            val response = client.newCall(requestBuilder.build()).execute()

            if (response.code in REDIRECT_CODES) {
                val location = response.header("Location")
                response.close()
                if (location.isNullOrBlank()) return null
                val nextUrl = currentUrl.resolve(location) ?: return null
                if (!nextUrl.isHttps || nextUrl.host.isBlank()) {
                    return null
                }
                currentUrl = nextUrl
                continue
            }

            return response
        }

        return null
    }

    companion object {
        private const val TAG = "UpdateChecker"
        private const val PREFS_NAME = "app_prefs"
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        const val LATEST_RELEASE_URL = "https://api.github.com/repos/Sh-ADN/Abutorab-Routine/releases/latest"
        internal const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        internal const val CHECK_INTERVAL_MILLIS = 6L * 60L * 60L * 1000L

        private val VERSION_CODE_REGEX = Regex("""^\s*versionCode=(\d+)\s*$""")
        private val SHA256_REGEX = Regex("""^\s*sha256=([0-9a-fA-F]{64})\s*$""")

        fun defaultHttpsClient(): OkHttpClient = OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request()
                if (!request.url.isHttps) {
                    throw SecurityException("Non-HTTPS request blocked: ${request.url}")
                }
                chain.proceed(request)
            }
            .build()

        internal fun isHttpsUrl(url: String?): Boolean {
            val parsed = url?.trim()?.toHttpUrlOrNull() ?: return false
            return parsed.isHttps && parsed.host.isNotBlank()
        }

        internal fun shouldCheckForUpdate(lastCheckMillis: Long, nowMillis: Long): Boolean {
            if (lastCheckMillis <= 0L) return true
            val elapsed = nowMillis - lastCheckMillis
            return elapsed >= CHECK_INTERVAL_MILLIS || elapsed < 0L
        }

        internal fun isUpdateAvailable(remoteVersionCode: Long, installedVersionCode: Long): Boolean =
            remoteVersionCode > 0L && remoteVersionCode > installedVersionCode

        internal fun parseReleaseBody(body: String?): ParsedReleaseMetadata? {
            if (body.isNullOrBlank()) return null

            val lines = body.replace("\r\n", "\n").replace('\r', '\n').lines()
            var versionCode: Long? = null
            var sha256: String? = null
            var notesStartIndex = -1

            for ((index, line) in lines.withIndex()) {
                if (notesStartIndex < 0 && line.trim().equals("notes:", ignoreCase = true)) {
                    notesStartIndex = index + 1
                    continue
                }
                if (notesStartIndex >= 0) continue

                if (versionCode == null) {
                    val vMatch = VERSION_CODE_REGEX.matchEntire(line)
                    if (vMatch != null) {
                        versionCode = vMatch.groupValues[1].toLongOrNull()?.takeIf { it > 0L }
                    }
                }
                if (sha256 == null) {
                    val sMatch = SHA256_REGEX.matchEntire(line)
                    if (sMatch != null) {
                        sha256 = sMatch.groupValues[1].lowercase(Locale.US)
                    }
                }
            }

            val parsedVersion = versionCode ?: return null
            val notes = if (notesStartIndex in 0..lines.size) {
                lines.subList(notesStartIndex, lines.size).joinToString("\n").trim()
            } else {
                ""
            }
            return ParsedReleaseMetadata(
                versionCode = parsedVersion,
                sha256 = sha256,
                notes = notes
            )
        }

        internal fun parseGitHubRelease(json: String, installedVersionCode: Long): UpdateReleaseInfo? {
            val release = try {
                RetrofitClient.moshi.adapter(GitHubRelease::class.java).fromJson(json)
            } catch (_: Exception) {
                return null
            } ?: return null

            val metadata = parseReleaseBody(release.body) ?: return null
            if (!isUpdateAvailable(metadata.versionCode, installedVersionCode)) {
                return null
            }

            val asset = release.assets?.firstOrNull() ?: return null
            val downloadUrl = asset.browser_download_url?.takeIf { isHttpsUrl(it) } ?: return null

            return UpdateReleaseInfo(
                tagName = release.tag_name?.trim().orEmpty(),
                versionCode = metadata.versionCode,
                sha256 = metadata.sha256,
                notes = metadata.notes,
                downloadUrl = downloadUrl,
                sizeBytes = asset.size.coerceAtLeast(0L)
            )
        }

        fun getInstalledVersionCode(context: Context): Long {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
        }
    }
}
