package com.autoflow.moneymanager.engine.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class GitHubReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val publishedAt: String,
    val apkUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long
)

data class ParsedReleaseNotes(
    val highlights: List<String>,
    val completeLogLines: List<Pair<String, Boolean>> // text to isHeading
)

sealed class UpdateCheckResult {
    data class UpdateAvailable(val release: GitHubReleaseInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val release: GitHubReleaseInfo?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

/**
 * Strictly on-demand GitHub Releases updater.
 * Makes ZERO background requests — network is only touched when the user taps Check or Download.
 */
object AppUpdater {

    const val GITHUB_OWNER = "naman29nd"
    const val GITHUB_REPO = "Money-Manager"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val REPO_HTML_URL = "https://github.com/$GITHUB_OWNER/$GITHUB_REPO"

    fun getCurrentVersionName(context: Context): String {
        return runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    suspend fun checkForUpdate(currentVersion: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(LATEST_RELEASE_API)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "MoneyManager-Android")
            }

            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext UpdateCheckResult.UpToDate(currentVersion, null)
            }
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error("GitHub returned HTTP $code")
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val release = parseReleaseJson(body)
            if (isNewerVersion(release.versionName, currentVersion)) {
                UpdateCheckResult.UpdateAvailable(release)
            } else {
                UpdateCheckResult.UpToDate(currentVersion, release)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            UpdateCheckResult.Error(e.message ?: "Unable to reach GitHub. Check your internet connection.")
        } finally {
            conn?.disconnect()
        }
    }

    @Suppress("UNCHECKED_CAST")
    internal fun parseReleaseJson(jsonBody: String): GitHubReleaseInfo {
        val obj = (MiniJson.parse(jsonBody) as? Map<String, Any?>).orEmpty()
        val tag = (obj["tag_name"] as? String).orEmpty().trim()
        val releaseName = (obj["name"] as? String).orEmpty().trim()
        val cleanVer = normalizeVersion(tag.ifBlank { releaseName.ifBlank { "0.0.0" } })
        val title = releaseName.ifBlank { tag.ifBlank { "v$cleanVer" } }
        val notes = (obj["body"] as? String).orEmpty().trim()
        val htmlUrl = (obj["html_url"] as? String).orEmpty().ifBlank { REPO_HTML_URL }
        val publishedAt = (obj["published_at"] as? String).orEmpty()

        var apkUrl: String? = null
        var apkName: String? = null
        var apkSize = 0L

        val assets = (obj["assets"] as? List<Any?>).orEmpty()
        for (item in assets) {
            val asset = item as? Map<String, Any?> ?: continue
            val name = (asset["name"] as? String).orEmpty()
            if (name.endsWith(".apk", ignoreCase = true)) {
                apkUrl = (asset["browser_download_url"] as? String)?.takeIf { it.isNotBlank() }
                apkName = name
                apkSize = (asset["size"] as? Number)?.toLong() ?: 0L
                break
            }
        }

        return GitHubReleaseInfo(
            tagName = tag.ifBlank { "v$cleanVer" },
            versionName = cleanVer,
            releaseTitle = title,
            releaseNotes = notes,
            htmlUrl = htmlUrl,
            publishedAt = publishedAt,
            apkUrl = apkUrl,
            apkFileName = apkName,
            apkSizeBytes = apkSize
        )
    }

    /** Minimal dependency-free JSON parser so release parsing works identically on Android & JVM unit tests. */
    private class MiniJson private constructor(private val src: String) {
        private var pos = 0

        fun readValue(): Any? {
            skipWs()
            if (pos >= src.length) throw IllegalArgumentException("Unexpected end of JSON")
            return when (src[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> {
                    if (!src.startsWith("null", pos)) throw IllegalArgumentException("Invalid token at $pos")
                    pos += 4
                    null
                }
                else -> readNumber()
            }
        }

        private fun readObject(): Map<String, Any?> {
            val map = linkedMapOf<String, Any?>()
            pos++ // skip '{'
            while (true) {
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON object")
                if (src[pos] == '}') { pos++; break }
                val key = readString()
                skipWs()
                if (pos >= src.length || src[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
                pos++
                map[key] = readValue()
                skipWs()
                when {
                    pos >= src.length -> throw IllegalArgumentException("Unterminated JSON object")
                    src[pos] == ',' -> pos++
                    src[pos] == '}' -> { pos++; break }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
            return map
        }

        private fun readArray(): List<Any?> {
            val list = mutableListOf<Any?>()
            pos++ // skip '['
            while (true) {
                skipWs()
                if (pos >= src.length) throw IllegalArgumentException("Unterminated JSON array")
                if (src[pos] == ']') { pos++; break }
                list.add(readValue())
                skipWs()
                when {
                    pos >= src.length -> throw IllegalArgumentException("Unterminated JSON array")
                    src[pos] == ',' -> pos++
                    src[pos] == ']' -> { pos++; break }
                    else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                }
            }
            return list
        }

        private fun readString(): String {
            if (pos >= src.length || src[pos] != '"') throw IllegalArgumentException("Expected '\"' at $pos")
            pos++ // skip '"'
            val sb = StringBuilder()
            while (pos < src.length) {
                val c = src[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> if (pos < src.length) {
                        when (val esc = src[pos++]) {
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> if (pos + 4 <= src.length) {
                                sb.append((src.substring(pos, pos + 4).toIntOrNull(16) ?: 32).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("Unterminated JSON string")
        }

        private fun readBoolean(): Boolean {
            return when {
                src.startsWith("true", pos) -> { pos += 4; true }
                src.startsWith("false", pos) -> { pos += 5; false }
                else -> throw IllegalArgumentException("Invalid boolean at $pos")
            }
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < src.length && (src[pos].isDigit() || src[pos] in "-+.eE")) pos++
            if (pos == start) throw IllegalArgumentException("Unexpected character '${src[pos]}' at $pos")
            val token = src.substring(start, pos)
            return token.toLongOrNull() ?: token.toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number '$token' at $start")
        }

        private fun skipWs() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        companion object {
            fun parse(input: String): Any? = MiniJson(input).readValue()
        }
    }

    internal fun normalizeVersion(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
            .substringBefore("+")
            .trim()
    }

    internal fun parseSemverParts(version: String): List<Int> {
        return normalizeVersion(version)
            .split(".")
            .map { part -> part.filter { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    fun isNewerVersion(remoteVersion: String, currentVersion: String): Boolean {
        val remote = parseSemverParts(remoteVersion)
        val current = parseSemverParts(currentVersion)
        val maxLen = maxOf(remote.size, current.size)
        for (i in 0 until maxLen) {
            val r = remote.getOrElse(i) { 0 }
            val c = current.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        fileName: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var outFile: File? = null
        try {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                .ifBlank { "MoneyManager-update.apk" }
            val targetFile = File(updatesDir, safeName)
            outFile = targetFile

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "MoneyManager-Android")
            }

            try {
                val status = conn.responseCode
                if (status !in 200..299) {
                    error("Download failed (HTTP $status)")
                }
                val total = conn.contentLengthLong.coerceAtLeast(0L)
                var downloaded = 0L
                conn.inputStream.use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                if (total > 0L && downloaded != total) {
                    error("Downloaded file is incomplete ($downloaded of $total bytes)")
                }
                if (targetFile.length() < 100_000L) {
                    error("Downloaded file looks incomplete (${targetFile.length()} bytes)")
                }
                Result.success(targetFile)
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            runCatching { outFile?.delete() }
            throw e
        } catch (e: Exception) {
            runCatching { outFile?.delete() }
            Result.failure(e)
        }
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun installApk(context: Context, apkFile: File): Boolean {
        if (!canRequestPackageInstalls(context)) {
            openInstallPermissionSettings(context)
            return false
        }
        if (!apkFile.exists()) {
            Toast.makeText(context, "Downloaded update file is no longer available. Please download again.", Toast.LENGTH_LONG).show()
            return false
        }
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app installer found on this device.", Toast.LENGTH_LONG).show()
            false
        } catch (_: IllegalArgumentException) {
            Toast.makeText(context, "Unable to access the downloaded APK. Please download again.", Toast.LENGTH_LONG).show()
            false
        } catch (e: Exception) {
            Toast.makeText(context, e.message ?: "Unable to start update installer.", Toast.LENGTH_LONG).show()
            false
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return String.format(java.util.Locale.ENGLISH, "%.1f MB", mb)
    }

    /**
     * Parses raw GitHub Markdown release notes into:
     * 1) Short, plain-English bold bullet highlights for easy scanning.
     * 2) A cleaned complete update log preserving headings and technical details.
     */
    fun parseReleaseNotesDisplay(rawNotes: String): ParsedReleaseNotes {
        val normalized = rawNotes.replace("\r\n", "\n").trim()
        if (normalized.isBlank()) {
            return ParsedReleaseNotes(emptyList(), emptyList())
        }

        val techHeaderRegex = Regex("^(?:#{1,4}\\s*)?(?:technical\\s*(?:details|notes|log|changes)?|complete\\s*update\\s*log)\\s*:?\\s*$", RegexOption.IGNORE_CASE)
        val lines = normalized.lines()
        val techStartIdx = lines.indexOfFirst { techHeaderRegex.matches(it.trim()) }
        val summarySourceLines = if (techStartIdx > 0) lines.take(techStartIdx) else lines

        val boldPrefixRegex = Regex("^\\s*(?:[-*•]|\\d+\\.)\\s*\\*\\*(.+?)\\*\\*(?::\\s*|\\s+|$)")
        val bulletPrefixRegex = Regex("^\\s*(?:[-*•]|\\d+\\.)\\s+")

        fun stripMarkdown(text: String): String {
            return text
                .replace(Regex("^#{1,6}\\s*"), "")
                .replace("**", "")
                .replace("`", "")
                .trim()
        }

        val highlights = buildList {
            for (rawLine in summarySourceLines) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                if (!bulletPrefixRegex.containsMatchIn(trimmed)) continue

                val boldMatch = boldPrefixRegex.find(trimmed)
                val point = if (boldMatch != null) {
                    stripMarkdown(boldMatch.groupValues[1]).trimEnd(':')
                } else {
                    val plain = stripMarkdown(trimmed.replaceFirst(bulletPrefixRegex, ""))
                    val beforeColon = plain.substringBefore(": ").takeIf { it.length in 6..72 && plain.contains(": ") }
                    beforeColon ?: plain.substringBefore(". ").trimEnd('.')
                }
                if (point.isNotBlank() && point !in this) {
                    add(point)
                }
            }
            if (isEmpty()) {
                summarySourceLines
                    .map { stripMarkdown(it) }
                    .filter { it.isNotBlank() }
                    .take(5)
                    .forEach { add(it) }
            }
        }

        val completeLogLines = buildList {
            for (rawLine in lines) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) continue
                val isHeading = trimmed.startsWith("#")
                val cleaned = if (isHeading) {
                    stripMarkdown(trimmed)
                } else if (bulletPrefixRegex.containsMatchIn(trimmed)) {
                    "• " + stripMarkdown(trimmed.replaceFirst(bulletPrefixRegex, ""))
                } else {
                    stripMarkdown(trimmed)
                }
                if (cleaned.isNotBlank()) {
                    add(cleaned to isHeading)
                }
            }
        }

        return ParsedReleaseNotes(highlights = highlights, completeLogLines = completeLogLines)
    }
}
