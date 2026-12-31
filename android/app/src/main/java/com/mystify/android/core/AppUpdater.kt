package com.mystify.android.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.mystify.android.BuildConfig
import com.mystify.android.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

/**
 * Channel-locked Beta Binary Delta Updater inspired by upstream `crates/mystify/src/updater.rs`.
 *
 * Security invariants:
 * - Beta Channel Lock: only considers `-beta.*` pre-releases (never promotes to Stable `1.0.0`).
 * - Strict HTTPS-only + GitHub official host allowlist enforced on every request and redirect.
 * - Triple integrity verification: installed `baseSha256` → `patchSha256` → reconstructed `targetSha256`.
 * - Hard size caps on manifest, delta patch, and APK downloads.
 * - Canonical filename validation (blocks path traversal) and automatic temp-file cleanup.
 * - Automatic safe fallback to full APK download if delta patch is unavailable or fails verification.
 */
object UpdatePolicy {
    const val REPO_OWNER = "ABDO-TECK"
    const val REPO_NAME = "Mystify-Android"
    const val RELEASES_API = "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=20"
    const val MANIFEST_ASSET_NAME = "update-manifest.json"
    const val SUMS_ASSET_NAME = "SHA256SUMS.txt"

    const val MAX_MANIFEST_BYTES = 2L * 1024L * 1024L
    const val MAX_SUMS_BYTES = 512L * 1024L
    const val MAX_PATCH_BYTES = 200L * 1024L * 1024L
    const val MAX_APK_BYTES = 300L * 1024L * 1024L
    const val MAX_REDIRECTS = 5

    val ALLOWED_HOSTS: Set<String> = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun validateAllowedHttpsUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return null
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return null
        if (!"https".equals(uri.scheme, ignoreCase = true)) return null
        if (uri.userInfo != null) return null
        val host = uri.host?.lowercase(Locale.US) ?: return null
        if (host !in ALLOWED_HOSTS) return null
        val port = uri.port
        if (port != -1 && port != 443) return null
        return uri.toASCIIString()
    }

    fun isSafeAssetFileName(name: String): Boolean {
        if (name.isEmpty() || name.length > 180) return false
        if (name.contains('/') || name.contains('\\') || name.contains("..") || name.contains('\u0000')) {
            return false
        }
        return name.all { it.isLetterOrDigit() || it in setOf('.', '-', '_') }
    }

    fun isValidSha256Hex(raw: String): Boolean {
        val s = raw.trim()
        return s.length == 64 && s.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun constantTimeEqualsHex(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].lowercaseChar().code xor b[i].lowercaseChar().code)
        }
        return diff == 0
    }

    /**
     * Pure certificate-digest matcher used before launching Android's package installer so
     * signing-key mismatches are explained clearly instead of failing cryptically.
     */
    fun certificatesMatch(installedDigests: Set<String>, candidateDigests: Set<String>): Boolean {
        if (installedDigests.isEmpty() || candidateDigests.isEmpty()) return false
        val normInstalled = installedDigests.map { it.trim().lowercase(Locale.US) }.toSet()
        val normCandidate = candidateDigests.map { it.trim().lowercase(Locale.US) }.toSet()
        return normInstalled.intersect(normCandidate).isNotEmpty()
    }

    /**
     * Parses semantic versions like `v0.9.0-beta.2` or `0.8.0-alpha.1`.
     */
    data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val preLabel: String,
        val preNum: Int,
    ) : Comparable<SemVer> {
        val isBeta: Boolean
            get() = preLabel.equals("beta", ignoreCase = true)

        val isStable: Boolean
            get() = preLabel.isEmpty()

        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            if (preLabel.isEmpty() && other.preLabel.isEmpty()) return 0
            if (preLabel.isEmpty()) return 1
            if (other.preLabel.isEmpty()) return -1
            val rankA = preRank(preLabel)
            val rankB = preRank(other.preLabel)
            if (rankA != rankB) return rankA.compareTo(rankB)
            return preNum.compareTo(other.preNum)
        }

        private fun preRank(label: String): Int = when (label.lowercase(Locale.US)) {
            "alpha" -> 1
            "beta" -> 2
            "rc" -> 3
            else -> 0
        }
    }

    fun parseSemVer(raw: String): SemVer? {
        val clean = raw.trim().removePrefix("v").removePrefix("V")
        val noBuild = clean.substringBefore('+')
        val dashIdx = noBuild.indexOf('-')
        val core = if (dashIdx >= 0) noBuild.substring(0, dashIdx) else noBuild
        val pre = if (dashIdx >= 0) noBuild.substring(dashIdx + 1) else ""
        val parts = core.split('.')
        if (parts.size < 3) return null
        val major = parts[0].toIntOrNull() ?: return null
        val minor = parts[1].toIntOrNull() ?: return null
        val patch = parts[2].toIntOrNull() ?: return null
        if (major < 0 || minor < 0 || patch < 0) return null

        val (preLabel, preNum) = if (pre.isEmpty()) {
            "" to 0
        } else {
            val preParts = pre.split('.')
            preParts[0].lowercase(Locale.US) to (preParts.getOrNull(1)?.toIntOrNull() ?: 0)
        }
        return SemVer(major, minor, patch, preLabel, preNum)
    }

    /**
     * Beta Channel Lock: only considers `-beta.*` releases strictly newer than [currentVersion].
     */
    fun isEligibleBetaUpdate(candidateTag: String, currentVersion: String): Boolean {
        val cand = parseSemVer(candidateTag) ?: return false
        val curr = parseSemVer(currentVersion) ?: return false
        return cand.isBeta && cand > curr
    }

    fun savingsPercent(deltaBytes: Long, fullBytes: Long): Double {
        if (deltaBytes <= 0L || fullBytes <= 0L || deltaBytes >= fullBytes) return 0.0
        val pct = ((fullBytes - deltaBytes).toDouble() / fullBytes.toDouble()) * 100.0
        return kotlin.math.round(pct * 10.0) / 10.0
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KiB", bytes / 1024.0)
        else -> String.format(Locale.US, "%.1f MiB", bytes / (1024.0 * 1024.0))
    }

    fun checksumFromSums(text: String, assetName: String): String? {
        for (line in text.lineSequence()) {
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size < 2) continue
            val hash = parts[0]
            val file = parts[1].removePrefix("*")
            if (file == assetName && isValidSha256Hex(hash)) {
                return hash.lowercase(Locale.US)
            }
        }
        return null
    }
}

data class DeltaPatchOffer(
    val assetName: String,
    val url: String,
    val baseVersion: String,
    val baseSha256: String,
    val patchSha256: String,
    val targetSha256: String,
    val patchSize: Long,
    val targetSize: Long,
)

data class UpdateOffer(
    val tag: String,
    val version: String,
    val channel: String,
    val releaseNotes: String,
    val fullAssetName: String,
    val fullUrl: String,
    val fullSize: Long,
    val targetSha256: String,
    val delta: DeltaPatchOffer? = null,
) {
    val usesDelta: Boolean
        get() = delta != null && delta.patchSize in 1 until fullSize

    val downloadSize: Long
        get() = if (usesDelta) delta!!.patchSize else fullSize

    val savingsPercent: Double
        get() = if (usesDelta) UpdatePolicy.savingsPercent(delta!!.patchSize, fullSize) else 0.0
}

data class UpdateCheckResult(
    val ok: Boolean,
    val offer: UpdateOffer? = null,
    val upToDate: Boolean = false,
    val error: String? = null,
)

data class UpdateProgress(
    val stageLabel: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val usingDelta: Boolean,
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Pure manifest parser used by both runtime updater and JVM unit tests.
 */
object UpdateManifestParser {
    fun parseOffer(
        manifestJson: String,
        installedBaseSha256: String,
        assetUrlLookup: Map<String, String>,
        isDebugVariant: Boolean,
    ): UpdateOffer? {
        val obj = runCatching { JSONObject(manifestJson) }.getOrNull() ?: return null
        val version = obj.optString("version", "").trim()
        val tag = obj.optString("tag", "v$version").trim()
        val channel = obj.optString("channel", "").trim().lowercase(Locale.US)
        if (channel != "beta") return null
        val notes = obj.optString("releaseNotes", "").trim()

        val apks = obj.optJSONObject("apks") ?: return null
        val apkObj = if (isDebugVariant) {
            apks.optJSONObject("debug")
        } else {
            apks.optJSONObject("release") ?: apks.optJSONObject("releaseUnsigned")
        } ?: return null
        val fullName = apkObj.optString("name", "")
        val fullSize = apkObj.optLong("size", 0L)
        val targetSha = apkObj.optString("sha256", "").lowercase(Locale.US)
        val rawFullUrl = apkObj.optString("url", "").ifEmpty { assetUrlLookup[fullName].orEmpty() }
        val safeFullUrl = UpdatePolicy.validateAllowedHttpsUrl(rawFullUrl) ?: return null
        if (!UpdatePolicy.isSafeAssetFileName(fullName)) return null
        if (!UpdatePolicy.isValidSha256Hex(targetSha)) return null
        if (fullSize <= 0L || fullSize > UpdatePolicy.MAX_APK_BYTES) return null

        val deltasArr = obj.optJSONArray("deltas")
        var matchingDelta: DeltaPatchOffer? = null
        if (deltasArr != null && UpdatePolicy.isValidSha256Hex(installedBaseSha256)) {
            for (i in 0 until deltasArr.length()) {
                val d = deltasArr.optJSONObject(i) ?: continue
                val dVariant = d.optString("variant", "")
                val variantMatches = if (isDebugVariant) {
                    dVariant.isEmpty() || dVariant == "debug"
                } else {
                    dVariant.isEmpty() || dVariant == "release" || dVariant == "releaseUnsigned"
                }
                if (!variantMatches) continue
                val baseSha = d.optString("baseSha256", "").lowercase(Locale.US)
                val patchSha = d.optString("patchSha256", "").lowercase(Locale.US)
                val dTargetSha = d.optString("targetSha256", "").lowercase(Locale.US)
                val patchSize = d.optLong("patchSize", 0L)
                val targetSize = d.optLong("targetSize", 0L)
                val dName = d.optString("name", "")
                val rawDUrl = d.optString("url", "").ifEmpty { assetUrlLookup[dName].orEmpty() }
                val safeDUrl = UpdatePolicy.validateAllowedHttpsUrl(rawDUrl) ?: continue

                if (!UpdatePolicy.isSafeAssetFileName(dName)) continue
                if (!UpdatePolicy.isValidSha256Hex(baseSha) || !UpdatePolicy.isValidSha256Hex(patchSha)) continue
                if (!UpdatePolicy.constantTimeEqualsHex(baseSha, installedBaseSha256)) continue
                if (!UpdatePolicy.constantTimeEqualsHex(dTargetSha, targetSha)) continue
                if (patchSize <= 0L || patchSize > UpdatePolicy.MAX_PATCH_BYTES || patchSize >= fullSize) continue
                if (targetSize != fullSize) continue

                matchingDelta = DeltaPatchOffer(
                    assetName = dName,
                    url = safeDUrl,
                    baseVersion = d.optString("baseVersion", ""),
                    baseSha256 = baseSha,
                    patchSha256 = patchSha,
                    targetSha256 = dTargetSha,
                    patchSize = patchSize,
                    targetSize = targetSize,
                )
                break
            }
        }

        return UpdateOffer(
            tag = tag,
            version = version,
            channel = channel,
            releaseNotes = notes,
            fullAssetName = fullName,
            fullUrl = safeFullUrl,
            fullSize = fullSize,
            targetSha256 = targetSha,
            delta = matchingDelta,
        )
    }
}

object AppUpdater {
    private fun updatesDir(context: Context): File = File(context.cacheDir, "updates").apply { mkdirs() }

    fun pruneTempFiles(context: Context) {
        runCatching {
            val dir = File(context.cacheDir, "updates")
            if (!dir.exists()) return
            dir.listFiles()?.forEach { f ->
                if (f.isFile && (f.name.endsWith(".part") || f.name.endsWith(".delta") || f.name.endsWith(".tmp"))) {
                    f.delete()
                }
            }
        }
    }

    suspend fun computeInstalledApkSha256(context: Context): String? = withContext(Dispatchers.IO) {
        val sourcePath = context.applicationInfo.sourceDir ?: return@withContext null
        val nativeHash = MystifyNative.sha256File(sourcePath)
        if (nativeHash != null && UpdatePolicy.isValidSha256Hex(nativeHash)) {
            return@withContext nativeHash.lowercase(Locale.US)
        }
        runCatching { sha256Java(File(sourcePath), UpdatePolicy.MAX_APK_BYTES) }.getOrNull()
    }

    suspend fun checkForBetaUpdate(
        context: Context,
        currentVersion: String = BuildConfig.VERSION_NAME,
        isDebug: Boolean = BuildConfig.DEBUG,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        runCatching {
            pruneTempFiles(context)
            val body = downloadBytesWithRedirectGuard(
                initialUrl = UpdatePolicy.RELEASES_API,
                maxBytes = UpdatePolicy.MAX_MANIFEST_BYTES,
                accept = "application/vnd.github+json",
            ).toString(Charsets.UTF_8)

            val releases = JSONArray(body)
            var bestRelease: JSONObject? = null
            var bestVer: UpdatePolicy.SemVer? = null

            for (i in 0 until releases.length()) {
                val rel = releases.optJSONObject(i) ?: continue
                if (rel.optBoolean("draft", false)) continue
                if (!rel.optBoolean("prerelease", false)) continue
                val tag = rel.optString("tag_name", "")
                if (!UpdatePolicy.isEligibleBetaUpdate(tag, currentVersion)) continue
                val ver = UpdatePolicy.parseSemVer(tag) ?: continue
                if (bestVer == null || ver > bestVer) {
                    bestVer = ver
                    bestRelease = rel
                }
            }

            if (bestRelease == null) {
                return@runCatching UpdateCheckResult(ok = true, upToDate = true)
            }

            val assets = bestRelease.optJSONArray("assets") ?: JSONArray()
            val urlLookup = HashMap<String, String>()
            val sizeLookup = HashMap<String, Long>()
            for (i in 0 until assets.length()) {
                val a = assets.optJSONObject(i) ?: continue
                val name = a.optString("name", "")
                val url = a.optString("browser_download_url", "")
                val sz = a.optLong("size", 0L)
                if (UpdatePolicy.isSafeAssetFileName(name) && UpdatePolicy.validateAllowedHttpsUrl(url) != null) {
                    urlLookup[name] = url
                    sizeLookup[name] = sz
                }
            }

            val baseSha = computeInstalledApkSha256(context).orEmpty()
            val manifestUrl = urlLookup[UpdatePolicy.MANIFEST_ASSET_NAME]
            val notesFallback = bestRelease.optString("body", "").trim()
            val tag = bestRelease.optString("tag_name", "")
            val version = tag.removePrefix("v").removePrefix("V")

            val offer = if (manifestUrl != null) {
                val manifestBytes = downloadBytesWithRedirectGuard(
                    initialUrl = manifestUrl,
                    maxBytes = UpdatePolicy.MAX_MANIFEST_BYTES,
                    accept = "application/json",
                )
                UpdateManifestParser.parseOffer(
                    manifestJson = manifestBytes.toString(Charsets.UTF_8),
                    installedBaseSha256 = baseSha,
                    assetUrlLookup = urlLookup,
                    isDebugVariant = isDebug,
                )?.let {
                    if (it.releaseNotes.isBlank()) it.copy(releaseNotes = notesFallback) else it
                }
            } else {
                null
            } ?: buildFallbackFullOffer(
                tag = tag,
                version = version,
                notes = notesFallback,
                urlLookup = urlLookup,
                sizeLookup = sizeLookup,
                isDebug = isDebug,
            )

            if (offer == null) {
                UpdateCheckResult(ok = false, error = "Compatible Beta APK asset not found in $tag")
            } else {
                UpdateCheckResult(ok = true, offer = offer)
            }
        }.getOrElse {
            UpdateCheckResult(ok = false, error = it.message ?: "Update check failed")
        }
    }

    private fun buildFallbackFullOffer(
        tag: String,
        version: String,
        notes: String,
        urlLookup: Map<String, String>,
        sizeLookup: Map<String, Long>,
        isDebug: Boolean,
    ): UpdateOffer? {
        val assetName = if (isDebug) {
            val dbg = "Mystify-Android-$version-debug.apk"
            if (urlLookup.containsKey(dbg)) dbg else urlLookup.keys.firstOrNull { it.endsWith(".apk") }
        } else {
            val signed = "Mystify-Android-$version-release.apk"
            val unsigned = "Mystify-Android-$version-release-unsigned.apk"
            when {
                urlLookup.containsKey(signed) -> signed
                urlLookup.containsKey(unsigned) -> unsigned
                else -> urlLookup.keys.firstOrNull { it.endsWith(".apk") }
            }
        } ?: return null
        val url = urlLookup[assetName] ?: return null
        val size = sizeLookup[assetName] ?: 0L
        val sumsUrl = urlLookup[UpdatePolicy.SUMS_ASSET_NAME] ?: return null
        val sumsText = runCatching {
            downloadBytesWithRedirectGuard(sumsUrl, UpdatePolicy.MAX_SUMS_BYTES).toString(Charsets.UTF_8)
        }.getOrNull() ?: return null
        val sha = UpdatePolicy.checksumFromSums(sumsText, assetName) ?: return null
        if (size <= 0L || size > UpdatePolicy.MAX_APK_BYTES) return null

        return UpdateOffer(
            tag = tag,
            version = version,
            channel = "beta",
            releaseNotes = notes,
            fullAssetName = assetName,
            fullUrl = url,
            fullSize = size,
            targetSha256 = sha,
            delta = null,
        )
    }

    /**
     * Downloads the Binary Delta (when matched), verifies `patchSha256`, reconstructs the target APK
     * with Rust `bipatch`, verifies `targetSha256` byte-for-byte, and falls back to full APK download
     * transparently if the delta patch fails.
     */
    suspend fun downloadAndVerifyUpdate(
        context: Context,
        offer: UpdateOffer,
        onProgress: (UpdateProgress) -> Unit,
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = updatesDir(context)
        val outApk = File(dir, sanitizeOrFail(offer.fullAssetName).getOrElse { return@withContext Result.failure(it) })
        val baseApkPath = context.applicationInfo.sourceDir

        val delta = offer.delta
        if (delta != null && offer.usesDelta && !baseApkPath.isNullOrEmpty()) {
            val deltaRes = runCatching {
                val deltaFile = File(dir, sanitizeOrFail(delta.assetName).getOrElse { throw it })
                try {
                    onProgress(UpdateProgress(context.getString(R.string.p9_update_stage_download), 0L, delta.patchSize, true))
                    val downloadedSha = downloadFileWithRedirectGuard(
                        initialUrl = delta.url,
                        destination = deltaFile,
                        expectedSize = delta.patchSize,
                        maxBytes = UpdatePolicy.MAX_PATCH_BYTES,
                    ) { done, total ->
                        onProgress(UpdateProgress(context.getString(R.string.p9_update_stage_download), done, total, true))
                    }
                    if (!UpdatePolicy.constantTimeEqualsHex(downloadedSha, delta.patchSha256)) {
                        error("Delta patch SHA-256 mismatch")
                    }
                    onProgress(UpdateProgress(context.getString(R.string.p9_update_stage_apply), delta.patchSize, delta.patchSize, true))
                    val applied = MystifyNative.applyDeltaPatch(
                        basePath = baseApkPath,
                        patchPath = deltaFile.absolutePath,
                        outPath = outApk.absolutePath,
                        expectedPatchSha256 = delta.patchSha256,
                        expectedTargetSha256 = offer.targetSha256,
                    )
                    if (!applied.ok) {
                        error(applied.error ?: "Delta patch application failed")
                    }
                    val verifiedSha = sha256Java(outApk, UpdatePolicy.MAX_APK_BYTES)
                    if (!UpdatePolicy.constantTimeEqualsHex(verifiedSha, offer.targetSha256)) {
                        outApk.delete()
                        error("Reconstructed APK SHA-256 mismatch")
                    }
                    outApk
                } finally {
                    deltaFile.delete()
                }
            }
            if (deltaRes.isSuccess) {
                return@withContext deltaRes
            }
            outApk.delete()
        }

        // Safe fallback: full APK download + byte-for-byte SHA-256 check.
        runCatching {
            val partFile = File(dir, "${outApk.name}.part")
            partFile.delete()
            try {
                onProgress(UpdateProgress(context.getString(R.string.p9_update_stage_full), 0L, offer.fullSize, false))
                val sha = downloadFileWithRedirectGuard(
                    initialUrl = offer.fullUrl,
                    destination = partFile,
                    expectedSize = offer.fullSize,
                    maxBytes = UpdatePolicy.MAX_APK_BYTES,
                ) { done, total ->
                    onProgress(UpdateProgress(context.getString(R.string.p9_update_stage_full), done, total, false))
                }
                if (!UpdatePolicy.constantTimeEqualsHex(sha, offer.targetSha256)) {
                    error("APK SHA-256 mismatch")
                }
                if (outApk.exists()) outApk.delete()
                if (!partFile.renameTo(outApk)) {
                    partFile.copyTo(outApk, overwrite = true)
                    partFile.delete()
                }
                outApk
            } catch (t: Throwable) {
                partFile.delete()
                outApk.delete()
                throw t
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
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
                Uri.parse("package:${context.packageName}"),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCertDigests(pkgInfo: android.content.pm.PackageInfo?): Set<String> {
        if (pkgInfo == null) return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pkgInfo.signingInfo ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            pkgInfo.signatures
        } ?: return emptySet()
        val md = MessageDigest.getInstance("SHA-256")
        return sigs.mapNotNull { sig ->
            val bytes = sig?.toByteArray() ?: return@mapNotNull null
            md.reset()
            md.digest(bytes).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    /**
     * Checks whether the downloaded APK is signed by the same certificate as the installed app.
     * Returns `true` when compatible, `false` when a one-time reinstall is required.
     */
    @Suppress("DEPRECATION")
    fun checkSigningCompatibility(context: Context, apkFile: File): Boolean = runCatching {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            android.content.pm.PackageManager.GET_SIGNATURES
        }
        val installed = pm.getPackageInfo(context.packageName, flags)
        val archive = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
        val installedDigests = extractCertDigests(installed)
        val candidateDigests = extractCertDigests(archive)
        if (installedDigests.isEmpty() || candidateDigests.isEmpty()) {
            true
        } else {
            UpdatePolicy.certificatesMatch(installedDigests, candidateDigests)
        }
    }.getOrDefault(true)

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val updatesRoot = updatesDir(context).canonicalFile
        val canonicalApk = apkFile.canonicalFile
        require(canonicalApk.parentFile == updatesRoot) { "APK path escapes updates cache directory" }
        require(canonicalApk.isFile && canonicalApk.extension.equals("apk", ignoreCase = true)) {
            "Invalid APK file"
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", canonicalApk)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun sanitizeOrFail(name: String): Result<String> {
        return if (UpdatePolicy.isSafeAssetFileName(name)) {
            Result.success(name)
        } else {
            Result.failure(SecurityException("Unsafe update asset filename"))
        }
    }

    private fun openValidatedConnection(
        initialUrl: String,
        accept: String? = null,
        readTimeoutMs: Int = 30_000,
    ): HttpURLConnection {
        var current = UpdatePolicy.validateAllowedHttpsUrl(initialUrl)
            ?: throw SecurityException("Blocked non-HTTPS or untrusted update host")

        repeat(UpdatePolicy.MAX_REDIRECTS + 1) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 10_000
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                setRequestProperty("User-Agent", "Mystify-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Cache-Control", "no-cache")
                if (accept != null) setRequestProperty("Accept", accept)
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                val next = runCatching { URI(current).resolve(loc).toASCIIString() }.getOrNull().orEmpty()
                current = UpdatePolicy.validateAllowedHttpsUrl(next)
                    ?: throw SecurityException("Blocked untrusted redirect target")
            } else {
                if (code !in 200..299) {
                    conn.disconnect()
                    error("HTTP $code while fetching update resource")
                }
                return conn
            }
        }
        error("Too many HTTP redirects while fetching update resource")
    }

    private fun downloadBytesWithRedirectGuard(
        initialUrl: String,
        maxBytes: Long,
        accept: String? = null,
    ): ByteArray {
        val conn = openValidatedConnection(initialUrl, accept = accept)
        try {
            val contentLength = conn.contentLengthLong
            if (contentLength > maxBytes) {
                error("Update metadata exceeded maximum allowed size")
            }
            return conn.inputStream.use { input ->
                val initialCap = if (contentLength in 1..1_048_576) contentLength.toInt() else 8192
                val out = java.io.ByteArrayOutputStream(initialCap)
                val buf = ByteArray(8192)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) error("Update metadata exceeded maximum allowed size")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadFileWithRedirectGuard(
        initialUrl: String,
        destination: File,
        expectedSize: Long,
        maxBytes: Long,
        onProgress: (Long, Long) -> Unit,
    ): String {
        val conn = openValidatedConnection(initialUrl, readTimeoutMs = 120_000)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            var total = 0L
            conn.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    while (true) {
                        val n = input.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > maxBytes || (expectedSize > 0L && total > expectedSize)) {
                            error("Update download exceeded expected size")
                        }
                        output.write(buf, 0, n)
                        digest.update(buf, 0, n)
                        onProgress(total, if (expectedSize > 0L) expectedSize else total)
                    }
                    output.fd.sync()
                }
            }
            if (expectedSize > 0L && total != expectedSize) {
                error("Update size mismatch ($total vs $expectedSize bytes)")
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        } finally {
            conn.disconnect()
        }
    }

    private fun sha256Java(file: File, maxBytes: Long): String {
        require(file.isFile && file.length() <= maxBytes) { "File missing or too large" }
        val digest = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/**
 * Pure policies governing automatic update prompting on launch and one-time post-update
 * "What's New" modal presentation.
 */
object UpdateExperiencePolicy {
    fun shouldAutoPromptUpdate(offerTag: String, lastDismissedTag: String?): Boolean =
        offerTag.trim().isNotEmpty() && offerTag.trim() != lastDismissedTag?.trim()

    fun shouldShowWhatsNew(currentVersionCode: Int, lastSeenVersionCode: Int): Boolean =
        currentVersionCode > 0 && currentVersionCode > lastSeenVersionCode
}

object UpdateExperiencePrefs {
    private const val PREFS_NAME = "mystify_update_ux"
    private const val KEY_DISMISSED_TAG = "last_dismissed_update_tag"
    private const val KEY_SEEN_VERSION_CODE = "last_seen_version_code"
    private const val KEY_PENDING_NOTES = "pending_installed_notes"
    private const val KEY_PENDING_VERSION = "pending_installed_version"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastDismissedTag(context: Context): String? =
        prefs(context).getString(KEY_DISMISSED_TAG, null)?.takeIf { it.isNotBlank() }

    fun markDismissedTag(context: Context, tag: String) {
        prefs(context).edit().putString(KEY_DISMISSED_TAG, tag.trim()).apply()
    }

    fun getLastSeenVersionCode(context: Context): Int =
        prefs(context).getInt(KEY_SEEN_VERSION_CODE, 0)

    fun markSeenVersionCode(context: Context, versionCode: Int) {
        prefs(context).edit()
            .putInt(KEY_SEEN_VERSION_CODE, versionCode)
            .remove(KEY_PENDING_NOTES)
            .remove(KEY_PENDING_VERSION)
            .apply()
    }

    fun savePendingReleaseNotes(context: Context, version: String, notes: String) {
        prefs(context).edit()
            .putString(KEY_PENDING_VERSION, version.trim())
            .putString(KEY_PENDING_NOTES, notes.trim().take(2000))
            .apply()
    }

    fun getPendingReleaseNotes(context: Context, currentVersion: String): String? {
        val savedVer = prefs(context).getString(KEY_PENDING_VERSION, null)?.trim()
        val notes = prefs(context).getString(KEY_PENDING_NOTES, null)?.trim()
        return if (!notes.isNullOrEmpty() && (savedVer.isNullOrEmpty() || savedVer == currentVersion.trim())) {
            notes
        } else {
            null
        }
    }
}
