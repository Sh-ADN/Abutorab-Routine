package com.abutorab.routine

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashReporter {
    private const val CRASH_FILE_NAME = "last_crash.txt"
    private const val NON_FATAL_FILE_NAME = "non_fatal.txt"
    private const val MAX_NON_FATAL_BYTES = 20 * 1024

    @Volatile
    private var installed = false

    private val fileLock = Any()

    fun install(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val appContext = context.applicationContext ?: context
            val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                try {
                    writeCrashReport(appContext, thread, throwable)
                } catch (_: Throwable) {
                    // Never interfere with the original crash handling path.
                } finally {
                    previousHandler?.uncaughtException(thread, throwable)
                }
            }
            installed = true
        }
    }

    fun hasPendingReport(context: Context): Boolean {
        return try {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            file.exists() && file.length() > 0L
        } catch (_: Throwable) {
            false
        }
    }

    fun readReport(context: Context): String {
        return try {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            if (file.exists()) file.readText(Charsets.UTF_8) else ""
        } catch (_: Throwable) {
            ""
        }
    }

    fun readNonFatalLog(context: Context): String {
        return try {
            synchronized(fileLock) {
                val file = File(context.filesDir, NON_FATAL_FILE_NAME)
                if (file.exists()) file.readText(Charsets.UTF_8) else ""
            }
        } catch (_: Throwable) {
            ""
        }
    }

    fun clear(context: Context) {
        try {
            synchronized(fileLock) {
                val file = File(context.filesDir, CRASH_FILE_NAME)
                if (file.exists()) {
                    file.delete()
                }
            }
        } catch (_: Throwable) {
            // Ignore cleanup errors.
        }
    }

    fun recordNonFatal(context: Context?, tag: String, throwable: Throwable) {
        if (context == null) return
        try {
            val appContext = context.applicationContext ?: context
            val entry = buildString {
                append("=== Non-Fatal: ").append(tag).append(" ===\n")
                append("Time: ").append(formatBangladeshTime()).append('\n')
                append(fullStackTrace(throwable)).append("\n\n")
            }
            synchronized(fileLock) {
                val file = File(appContext.filesDir, NON_FATAL_FILE_NAME)
                file.parentFile?.mkdirs()
                val existing = if (file.exists()) file.readBytes() else ByteArray(0)
                val combined = existing + entry.toByteArray(Charsets.UTF_8)
                val trimmed = trimToTailBytes(combined, MAX_NON_FATAL_BYTES)
                file.writeBytes(trimmed)
            }
        } catch (_: Throwable) {
            // Never let non-fatal logging crash the app.
        }
    }

    private fun writeCrashReport(context: Context, thread: Thread, throwable: Throwable) {
        val report = formatCrashReport(
            timeText = formatBangladeshTime(),
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            androidVersion = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            deviceModel = buildDeviceModel(),
            threadName = thread.name,
            throwable = throwable
        )
        synchronized(fileLock) {
            val file = File(context.filesDir, CRASH_FILE_NAME)
            file.parentFile?.mkdirs()
            file.writeText(report, Charsets.UTF_8)
        }
    }

    internal fun formatCrashReport(
        timeText: String,
        versionName: String,
        versionCode: Int,
        androidVersion: String,
        deviceModel: String,
        threadName: String,
        throwable: Throwable
    ): String {
        return buildString {
            append("Abutorab Routine Crash Report\n")
            append("=============================\n")
            append("Time: ").append(timeText).append('\n')
            append("App Version: ").append(versionName).append(" (").append(versionCode).append(")\n")
            append("Android: ").append(androidVersion).append('\n')
            append("Device: ").append(deviceModel).append('\n')
            append("Thread: ").append(threadName).append('\n')
            append('\n')
            append(fullStackTrace(throwable))
        }
    }

    internal fun trimToTailBytes(bytes: ByteArray, maxBytes: Int): ByteArray {
        if (bytes.size <= maxBytes) return bytes
        val start = bytes.size - maxBytes
        // Advance past any UTF-8 continuation bytes so we don't split a character.
        var cleanStart = start
        while (cleanStart < bytes.size && (bytes[cleanStart].toInt() and 0xC0) == 0x80) {
            cleanStart++
        }
        return bytes.copyOfRange(cleanStart, bytes.size)
    }

    private fun buildDeviceModel(): String {
        val manufacturer = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        return when {
            manufacturer.isEmpty() -> model.ifEmpty { "Unknown" }
            model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }
    }

    private fun formatBangladeshTime(millis: Long = System.currentTimeMillis()): String {
        return try {
            val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).apply {
                timeZone = SchoolClock.DHAKA_TIME_ZONE
            }
            formatter.format(Date(millis))
        } catch (_: Throwable) {
            millis.toString()
        }
    }

    private fun fullStackTrace(throwable: Throwable): String {
        val sw = StringWriter()
        val pw = PrintWriter(sw)
        throwable.printStackTrace(pw)
        pw.flush()
        return sw.toString()
    }
}
