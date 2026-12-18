package com.abutorab.routine.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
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
    private val cacheDir: File,
    private val installedVersionCode: () -> Long,
    private val isUnmetered: () -> Boolean,
    private val nowMillis: () -> Long = { System.currentTimeMillis() },
    private val client: OkHttpClient = defaultHttpsClient(),
    private val releaseUrl: String = LATEST_RELEASE_URL,
    private val logWarning: (String, Throwable?) -> Unit = { _, _ -> }
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        cacheDir = context.applicationContext.cacheDir,
        installedVersionCode = { getInstalledVersionCode(context.applicationContext) },
        isUnmetered = { isUnmeteredNetwork(context.applicationContext) },
        nowMillis = { System.currentTimeMillis() },
        client = defaultHttpsClient(),
        releaseUrl = LATEST_RELEASE_URL,
        logWarning = { msg, err ->
            if (err != null) Log.w(TAG, msg, err) else Log.w(TAG, msg)
        }
    )

    private val updatesDir: File
        get() = File(cacheDir, UPDATES_DIR_NAME)

    fun canCheckNow(): Boolean =
        shouldCheckForUpdate(prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L), nowMillis())

    fun isUnmeteredConnection(): Boolean = isUnmetered()

    fun installedVersion(): Long = installedVersionCode()

    fun getDownloadedApkIfValid(versionCode: Long, expectedSha256: String?): File? {
        if (versionCode <= installedVersionCode()) return null
        val file = File(updatesDir, "$versionCode.apk")
        if (!file.isFile || file.length() <= 0L) return null
        return if (verifyFileSha256(file, expectedSha256)) {
            file
        } else {
            file.delete()
            clearReadyMetadata()
            null
        }
    }

    suspend fun restoreReadyUpdate(): Pair<UpdateReleaseInfo, File>? = withContext(Dispatchers.IO) {
        val installed = installedVersionCode()
        cleanupStaleUpdates(installed)

        val readyVersion = prefs.getLong(KEY_READY_VERSION_CODE, -1L)
        if (readyVersion <= installed) {
            if (readyVersion > 0L) {
                clearReadyMetadata()
            }
            return@withContext null
        }

        val apkFile = File(updatesDir, "$readyVersion.apk")
        if (!apkFile.isFile || apkFile.length() <= 0L) {
            clearReadyMetadata()
            return@withContext null
        }

        val expectedSha = prefs.getString(KEY_READY_SHA256, null)
        if (!verifyFileSha256(apkFile, expectedSha)) {
            apkFile.delete()
            clearReadyMetadata()
            return@withContext null
        }

        val release = UpdateReleaseInfo(
            tagName = prefs.getString(KEY_READY_TAG_NAME, "").orEmpty(),
            versionCode = readyVersion,
            sha256 = expectedSha,
            notes = prefs.getString(KEY_READY_NOTES, "").orEmpty(),
            downloadUrl = prefs.getString(KEY_READY_DOWNLOAD_URL, "").orEmpty(),
            sizeBytes = prefs.getLong(KEY_READY_SIZE_BYTES, apkFile.length())
        )
        release to apkFile
    }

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

    suspend fun downloadUpdate(
        release: UpdateReleaseInfo,
        onProgress: (Float?) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        if (!isHttpsUrl(release.downloadUrl)) {
            return@withContext null
        }

        val dir = updatesDir
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext null
        }

        val partFile = File(dir, "${release.versionCode}.apk.part")
        val targetFile = File(dir, "${release.versionCode}.apk")
        if (partFile.exists()) {
            partFile.delete()
        }

        try {
            val response = executeHttpsGet(release.downloadUrl) ?: return@withContext null
            response.use { res ->
                if (!res.isSuccessful) {
                    return@withContext null
                }
                val body = res.body ?: return@withContext null
                val contentLength = body.contentLength().let { len ->
                    if (len > 0L) len else release.sizeBytes
                }

                var downloadedBytes = 0L
                var lastReportedPercent = -1
                onProgress(if (contentLength > 0L) 0f else null)

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            downloadedBytes += read
                            if (contentLength > 0L) {
                                val progress = (downloadedBytes.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                                val pct = (progress * 100f).toInt()
                                if (pct != lastReportedPercent) {
                                    lastReportedPercent = pct
                                    onProgress(progress)
                                }
                            }
                        }
                        output.fd.sync()
                    }
                }
            }

            if (!partFile.isFile || partFile.length() <= 0L) {
                partFile.delete()
                return@withContext null
            }

            if (!verifyFileSha256(partFile, release.sha256)) {
                partFile.delete()
                targetFile.delete()
                if (prefs.getLong(KEY_READY_VERSION_CODE, -1L) == release.versionCode) {
                    clearReadyMetadata()
                }
                return@withContext null
            }

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            dir.listFiles()?.forEach { file ->
                if (file.name != targetFile.name) {
                    file.deleteRecursively()
                }
            }

            saveReadyMetadata(release, targetFile.length())
            onProgress(1f)
            targetFile
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            logWarning("Silent update download failure", e)
            partFile.delete()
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

    private fun cleanupStaleUpdates(installedVersion: Long) {
        val dir = updatesDir
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".part")) {
                file.deleteRecursively()
            } else if (file.name.endsWith(".apk")) {
                val fileVersion = file.name.removeSuffix(".apk").toLongOrNull()
                if (fileVersion == null || fileVersion <= installedVersion) {
                    file.deleteRecursively()
                }
            } else {
                file.deleteRecursively()
            }
        }
    }

    private fun saveReadyMetadata(release: UpdateReleaseInfo, fileSize: Long) {
        val editor = prefs.edit()
            .putLong(KEY_READY_VERSION_CODE, release.versionCode)
            .putString(KEY_READY_TAG_NAME, release.tagName)
            .putString(KEY_READY_NOTES, release.notes)
            .putString(KEY_READY_DOWNLOAD_URL, release.downloadUrl)
            .putLong(KEY_READY_SIZE_BYTES, if (release.sizeBytes > 0L) release.sizeBytes else fileSize)
        if (release.sha256 != null) {
            editor.putString(KEY_READY_SHA256, release.sha256)
        } else {
            editor.remove(KEY_READY_SHA256)
        }
        editor.apply()
    }

    private fun clearReadyMetadata() {
        prefs.edit()
            .remove(KEY_READY_VERSION_CODE)
            .remove(KEY_READY_TAG_NAME)
            .remove(KEY_READY_SHA256)
            .remove(KEY_READY_NOTES)
            .remove(KEY_READY_DOWNLOAD_URL)
            .remove(KEY_READY_SIZE_BYTES)
            .apply()
    }

    companion object {
        private const val TAG = "UpdateChecker"
        private const val PREFS_NAME = "app_prefs"
        private const val UPDATES_DIR_NAME = "updates"
        private const val GITHUB_ACCEPT_HEADER = "application/vnd.github+json"
        private const val MAX_REDIRECTS = 5
        private val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)

        const val LATEST_RELEASE_URL = "https://api.github.com/repos/Sh-ADN/Abutorab-Routine/releases/latest"
        internal const val KEY_LAST_UPDATE_CHECK = "last_update_check"
        internal const val CHECK_INTERVAL_MILLIS = 6L * 60L * 60L * 1000L

        private const val KEY_READY_VERSION_CODE = "ready_update_version_code"
        private const val KEY_READY_TAG_NAME = "ready_update_tag_name"
        private const val KEY_READY_SHA256 = "ready_update_sha256"
        private const val KEY_READY_NOTES = "ready_update_notes"
        private const val KEY_READY_DOWNLOAD_URL = "ready_update_download_url"
        private const val KEY_READY_SIZE_BYTES = "ready_update_size_bytes"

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

        internal fun computeSha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            return digest.joinToString("") { "%02x".format(Locale.US, it) }
        }

        internal fun verifySha256Bytes(bytes: ByteArray, expectedSha256: String?): Boolean {
            if (expectedSha256 == null) return true
            val actual = computeSha256Hex(bytes)
            return actual.equals(expectedSha256.trim(), ignoreCase = true)
        }

        internal fun computeFileSha256(file: File): String? {
            if (!file.isFile) return null
            return try {
                val digest = MessageDigest.getInstance("SHA-256")
                file.inputStream().use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().joinToString("") { "%02x".format(Locale.US, it) }
            } catch (_: Exception) {
                null
            }
        }

        internal fun verifyFileSha256(file: File, expectedSha256: String?): Boolean {
            if (expectedSha256 == null) return file.isFile
            val actual = computeFileSha256(file) ?: return false
            return actual.equals(expectedSha256.trim(), ignoreCase = true)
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

        fun isUnmeteredNetwork(context: Context): Boolean {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) &&
                !cm.isActiveNetworkMetered
        }

        suspend fun installApk(context: Context, apkFile: File): Boolean = withContext(Dispatchers.IO) {
            if (!apkFile.isFile || apkFile.length() <= 0L) return@withContext false

            val appContext = context.applicationContext
            val installer = appContext.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setAppPackageName(appContext.packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                }
            }

            var session: PackageInstaller.Session? = null
            try {
                val sessionId = installer.createSession(params)
                session = installer.openSession(sessionId)
                apkFile.inputStream().use { input ->
                    session.openWrite("app_update.apk", 0L, apkFile.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                val receiverIntent = Intent(appContext, UpdateInstallReceiver::class.java).apply {
                    action = UpdateInstallReceiver.ACTION_INSTALL_RESULT
                }
                val pendingFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val callbackIntent = PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    receiverIntent,
                    pendingFlags
                )
                session.commit(callbackIntent.intentSender)
                true
            } catch (e: Exception) {
                Log.w(TAG, "PackageInstaller session failed", e)
                try {
                    session?.abandon()
                } catch (_: Exception) {
                }
                false
            } finally {
                try {
                    session?.close()
                } catch (_: Exception) {
                }
            }
        }
    }
}
