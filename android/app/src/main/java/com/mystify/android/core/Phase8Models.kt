package com.mystify.android.core

import android.content.Context
import android.os.Build
import com.mystify.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ConnectDevice(
    val id: String,
    val name: String,
    val kind: String,
    val isActive: Boolean = false,
    val isRestricted: Boolean = false,
    val volumePercent: Int = 0,
) {
    companion object {
        fun fromJson(obj: JSONObject): ConnectDevice = ConnectDevice(
            id = obj.optString("id", ""),
            name = obj.optString("name", "Spotify device"),
            kind = obj.optString("kind", "Unknown"),
            isActive = obj.optBoolean("is_active", false),
            isRestricted = obj.optBoolean("is_restricted", false),
            volumePercent = obj.optInt("volume_percent", 0),
        )
    }
}

data class ConnectDevicesResult(
    val ok: Boolean,
    val devices: List<ConnectDevice> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): ConnectDevicesResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching ConnectDevicesResult(ok = false, error = obj.optString("error").takeIf { it.isNotEmpty() })
            }
            val arr = obj.optJSONArray("devices")
            val list = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        arr.optJSONObject(i)?.let { add(ConnectDevice.fromJson(it)) }
                    }
                }
            }
            ConnectDevicesResult(ok = true, devices = list)
        }.getOrElse { ConnectDevicesResult(ok = false, error = it.message ?: "Invalid connect response") }
    }
}

data class CastSpeaker(
    val id: String,
    val name: String,
    val model: String = "",
    val video: Boolean = false,
) {
    companion object {
        fun fromJson(obj: JSONObject): CastSpeaker = CastSpeaker(
            id = obj.optString("id", ""),
            name = obj.optString("name", ""),
            model = obj.optString("model", ""),
            video = obj.optBoolean("video", false),
        )
    }
}

data class UpnpDeviceInfo(
    val id: String,
    val name: String,
    val model: String = "",
    val host: String = "",
    val sonos: Boolean = false,
    val groupMembers: Int = 1,
) {
    companion object {
        fun fromJson(obj: JSONObject): UpnpDeviceInfo = UpnpDeviceInfo(
            id = obj.optString("id", ""),
            name = obj.optString("name", ""),
            model = obj.optString("model", ""),
            host = obj.optString("host", ""),
            sonos = obj.optBoolean("sonos", false),
            groupMembers = obj.optInt("group_members", 1),
        )
    }
}

data class LanDevicesResult(
    val ok: Boolean,
    val cast: List<CastSpeaker> = emptyList(),
    val upnp: List<UpnpDeviceInfo> = emptyList(),
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): LanDevicesResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching LanDevicesResult(ok = false, error = obj.optString("error").takeIf { it.isNotEmpty() })
            }
            val castArr = obj.optJSONArray("cast")
            val castList = buildList {
                if (castArr != null) {
                    for (i in 0 until castArr.length()) {
                        castArr.optJSONObject(i)?.let { add(CastSpeaker.fromJson(it)) }
                    }
                }
            }
            val upnpArr = obj.optJSONArray("upnp")
            val upnpList = buildList {
                if (upnpArr != null) {
                    for (i in 0 until upnpArr.length()) {
                        upnpArr.optJSONObject(i)?.let { add(UpnpDeviceInfo.fromJson(it)) }
                    }
                }
            }
            LanDevicesResult(ok = true, cast = castList, upnp = upnpList)
        }.getOrElse { LanDevicesResult(ok = false, error = it.message ?: "Invalid LAN scan response") }
    }
}

data class CastSessionStatus(
    val active: Boolean = false,
    val deviceId: String = "",
    val deviceName: String = "",
    val sonos: Boolean = false,
    val volumePercent: Int = 100,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): CastSessionStatus = runCatching {
            val obj = JSONObject(raw)
            if (obj.has("ok") && !obj.optBoolean("ok", true)) {
                return@runCatching CastSessionStatus(active = false, error = obj.optString("error").takeIf { it.isNotEmpty() })
            }
            CastSessionStatus(
                active = obj.optBoolean("active", false),
                deviceId = obj.optString("device_id", ""),
                deviceName = obj.optString("device_name", ""),
                sonos = obj.optBoolean("sonos", false),
                volumePercent = obj.optInt("volume_percent", 100).coerceIn(0, 100),
            )
        }.getOrDefault(CastSessionStatus())
    }
}

// ---------------------------------------------------------------------------
// Plugin Sandbox (declarative CSS & time-aware theme hooks)

data class MystifyPlugin(
    val id: String,
    val name: String,
    val version: String,
    val author: String,
    val description: String,
    val enabled: Boolean = false,
    val builtIn: Boolean = false,
    val cssHook: String = "",
) {
    fun toJsonObject(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("version", version)
        .put("author", author)
        .put("description", description)
        .put("enabled", enabled)
        .put("built_in", builtIn)
        .put("css_hook", cssHook)

    companion object {
        fun fromJson(obj: JSONObject): MystifyPlugin = MystifyPlugin(
            id = obj.optString("id", ""),
            name = obj.optString("name", "Plugin"),
            version = obj.optString("version", "1.0.0"),
            author = obj.optString("author", "User"),
            description = obj.optString("description", ""),
            enabled = obj.optBoolean("enabled", false),
            builtIn = obj.optBoolean("built_in", false),
            cssHook = obj.optString("css_hook", ""),
        )
    }
}

val BUILT_IN_PLUGINS: List<MystifyPlugin> = listOf(
    MystifyPlugin(
        id = "amoled-pure",
        name = "AMOLED Pure Black",
        version = "1.1.0",
        author = "Mystify",
        description = "Replaces dark gradients with true #000000 black for OLED battery savings while keeping glass panels translucent.",
        enabled = true,
        builtIn = true,
        cssHook = "--bg-top: #000000; --bg-bottom: #000000; --panel: rgba(20, 20, 28, 0.36);",
    ),
    MystifyPlugin(
        id = "warm-night",
        name = "Warm Night Tint",
        version = "1.0.0",
        author = "Mystify",
        description = "Soft amber accent & glow for comfortable late-night listening.",
        enabled = false,
        builtIn = true,
        cssHook = "--accent: #FFC27A; --bg-glow: rgba(255, 178, 122, 0.28);",
    ),
    MystifyPlugin(
        id = "high-contrast-rim",
        name = "Glass Specular Boost",
        version = "1.0.0",
        author = "Mystify",
        description = "Crisper bright borders around cards and floating surfaces.",
        enabled = true,
        builtIn = true,
        cssHook = "--panel-border: rgba(255, 255, 255, 0.28);",
    ),
    MystifyPlugin(
        id = "daylight-sky",
        name = "Daylight Sky Shift",
        version = "1.0.0",
        author = "Mystify",
        description = "Automatically shifts backdrop glow from morning blue to sunset violet.",
        enabled = false,
        builtIn = true,
        cssHook = "/* dynamic-time-hook */",
    ),
)

fun mergeActivePluginCss(plugins: List<MystifyPlugin>, hourOfDay: Int): String {
    val sb = StringBuilder()
    for (p in plugins) {
        if (!p.enabled) continue
        if (p.id == "daylight-sky") {
            val sky = when (hourOfDay) {
                in 6..11 -> "--bg-top: #1B3B6F; --accent: #8ED1FC;"
                in 12..16 -> "--bg-top: #23395B; --accent: #FFD166;"
                in 17..20 -> "--bg-top: #5C2C4E; --accent: #FF9F6E;"
                else -> "--bg-top: #151226; --accent: #C0ADFF;"
            }
            sb.appendLine(sky)
        } else if (p.cssHook.isNotBlank()) {
            sb.appendLine(p.cssHook)
        }
    }
    return sb.toString().trim()
}

class PluginStore(private val file: File) {
    fun load(): List<MystifyPlugin> {
        val savedMap = try {
            if (!file.exists() || file.length() > 2 * 1024 * 1024L) {
                emptyMap<String, MystifyPlugin>()
            } else {
                val arr = JSONArray(file.readText())
                buildMap {
                    for (i in 0 until arr.length()) {
                        val p = arr.optJSONObject(i)?.let(MystifyPlugin::fromJson) ?: continue
                        if (p.id.isNotEmpty()) put(p.id, p)
                    }
                }
            }
        } catch (_: Throwable) {
            emptyMap()
        }

        val builtIns = BUILT_IN_PLUGINS.map { b ->
            // Always refresh built-in cssHook/name/description/version from code so
            // fixes like translucent AMOLED panels apply immediately on upgrade.
            savedMap[b.id]?.let { saved ->
                b.copy(enabled = saved.enabled)
            } ?: b
        }
        val builtInIds = BUILT_IN_PLUGINS.map { it.id }.toSet()
        val customs = savedMap.values.filter { !it.builtIn && it.id !in builtInIds }
        return builtIns + customs
    }

    fun save(plugins: List<MystifyPlugin>) {
        runCatching {
            val arr = JSONArray()
            plugins.forEach { arr.put(it.toJsonObject()) }
            file.parentFile?.mkdirs()
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(arr.toString())
            tmp.renameTo(file)
        }
    }
}

// ---------------------------------------------------------------------------
// 12+ Supported App Languages

data class AppLanguage(
    val tag: String,
    val nativeName: String,
    val englishName: String,
    val isRtl: Boolean = false,
)

val APP_LANGUAGES: List<AppLanguage> = listOf(
    AppLanguage("", "System default", "System default"),
    AppLanguage("en", "English", "English"),
    AppLanguage("ar", "العربية", "Arabic", isRtl = true),
    AppLanguage("es", "Español", "Spanish"),
    AppLanguage("fr", "Français", "French"),
    AppLanguage("de", "Deutsch", "German"),
    AppLanguage("pt", "Português", "Portuguese"),
    AppLanguage("it", "Italiano", "Italian"),
    AppLanguage("ru", "Русский", "Russian"),
    AppLanguage("ja", "日本語", "Japanese"),
    AppLanguage("ko", "한국어", "Korean"),
    AppLanguage("zh", "中文", "Chinese"),
    AppLanguage("tr", "Türkçe", "Turkish"),
)

// ---------------------------------------------------------------------------
// Crash Reporter (redacts tokens/secrets before persisting locally)

data class CrashReportEntry(
    val filename: String,
    val timestampLabel: String,
    val content: String,
)

private val secretRegex = Regex("""(?i)(bearer\s+[A-Za-z0-9._\-]+|access_token["']?\s*[:=]\s*["']?[A-Za-z0-9._\-]+|refresh_token["']?\s*[:=]\s*["']?[A-Za-z0-9._\-]+)""")

fun sanitizeCrashReport(raw: String): String = secretRegex.replace(raw, "[REDACTED]")

object CrashReporter {
    private const val MAX_REPORTS = 10
    @Volatile
    private var installed = false

    private fun reportsDir(context: Context): File = File(context.filesDir, "crash_reports")

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val dir = reportsDir(appCtx).apply { mkdirs() }
                val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
                val body = buildString {
                    appendLine("Mystify Android Crash Report")
                    appendLine("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                    appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})")
                    appendLine("Thread: ${thread.name}")
                    appendLine("Time: $stamp")
                    appendLine()
                    appendLine(throwable.stackTraceToString())
                }
                File(dir, "crash_$stamp.txt").writeText(sanitizeCrashReport(body))
                val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
                files.drop(MAX_REPORTS).forEach { it.delete() }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun listReports(context: Context): List<CrashReportEntry> = runCatching {
        val dir = reportsDir(context)
        if (!dir.exists()) return@runCatching emptyList()
        dir.listFiles()
            ?.filter { it.isFile && it.extension == "txt" }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                CrashReportEntry(
                    filename = f.name,
                    timestampLabel = f.name.removePrefix("crash_").removeSuffix(".txt").replace('_', ' '),
                    content = f.readText(),
                )
            }
            .orEmpty()
    }.getOrDefault(emptyList())

    fun clearReports(context: Context) {
        runCatching {
            reportsDir(context).listFiles()?.forEach { it.delete() }
        }
    }
}

// ---------------------------------------------------------------------------
// Phase 9.7 (Upstream v0.10.0): Extension Console & Safe HTTPS URL Installer

enum class ExtensionLogLevel { INFO, WARN, ERROR }

data class ExtensionLogEntry(
    val timestampMs: Long,
    val level: ExtensionLogLevel,
    val source: String,
    val message: String,
)

private const val MAX_REMOTE_CSS_BYTES = 512 * 1024 // 512 KiB
private const val REMOTE_CSS_TIMEOUT_MS = 10_000

/**
 * Validates that a remote theme/extension URL is strictly HTTPS without userInfo, localhost,
 * `.local`, or private/loopback IPv4/IPv6 literals.
 */
fun validateRemoteExtensionUrl(rawUrl: String): Result<URI> = runCatching {
    val trimmed = rawUrl.trim()
    require(trimmed.isNotEmpty()) { "Empty URL" }
    val uri = URI(trimmed)
    require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS links are allowed" }
    require(uri.rawUserInfo.isNullOrEmpty()) { "User info in URL is not allowed" }
    val host = uri.host?.lowercase(Locale.US)?.trim().orEmpty()
    require(host.isNotEmpty()) { "Missing host" }
    require(host != "localhost" && !host.endsWith(".localhost") && !host.endsWith(".local")) {
        "Local hosts are not allowed"
    }
    val clean = host.removePrefix("[").removeSuffix("]")
    val isLiteral = clean.all { it.isDigit() || it == '.' } || clean.contains(':')
    if (isLiteral) {
        val addr = InetAddress.getByName(clean)
        require(
            !addr.isLoopbackAddress &&
                !addr.isAnyLocalAddress &&
                !addr.isLinkLocalAddress &&
                !addr.isSiteLocalAddress &&
                !addr.isMulticastAddress
        ) { "Private or local IP addresses are not allowed" }
    }
    uri
}

private val metaTagRegex = Regex("""@(name|author|about|description)\s+([^\r\n*]+)""", RegexOption.IGNORE_CASE)

/** Extracts `(name, author, description)` from CSS header comments (`@name`, `@author`, `@about`). */
fun parseRemoteCssMetadata(css: String, fallbackName: String): Triple<String, String, String> {
    var name = fallbackName.ifBlank { "Custom Style" }
    var author = "Community"
    var desc = ""
    for (m in metaTagRegex.findAll(css.take(2048))) {
        val value = m.groupValues[2].trim()
        if (value.isEmpty()) continue
        when (m.groupValues[1].lowercase(Locale.US)) {
            "name" -> name = value.take(60)
            "author" -> author = value.take(40)
            "about", "description" -> desc = value.take(140)
        }
    }
    return Triple(name, author, desc)
}

/**
 * Fetches a remote CSS theme/extension with strict HTTPS validation, post-redirect re-validation,
 * 10s timeout, hard 512 KiB size cap, and HTML rejection.
 */
suspend fun fetchRemoteStyleFromUrl(
    rawUrl: String,
    maxBytes: Int = MAX_REMOTE_CSS_BYTES,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val uri = validateRemoteExtensionUrl(rawUrl).getOrThrow()
        val conn = (uri.toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = REMOTE_CSS_TIMEOUT_MS
            readTimeout = REMOTE_CSS_TIMEOUT_MS
            requestMethod = "GET"
            setRequestProperty("Accept", "text/css,text/plain;q=0.9,*/*;q=0.1")
        }
        try {
            conn.connect()
            val code = conn.responseCode
            check(code in 200..299) { "HTTP $code" }
            val finalUrl = conn.url?.toString().orEmpty()
            if (finalUrl.isNotEmpty()) {
                validateRemoteExtensionUrl(finalUrl).getOrThrow()
            }
            val length = conn.contentLengthLong
            check(length <= maxBytes.toLong()) { "File exceeds 512 KB limit" }
            val bytes = conn.inputStream.use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    check(total <= maxBytes) { "File exceeds 512 KB limit" }
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            val text = bytes.toString(Charsets.UTF_8).trim()
            check(text.isNotEmpty()) { "Empty style file" }
            val head = text.take(64).lowercase(Locale.US)
            check(!head.startsWith("<!doctype") && !head.startsWith("<html")) {
                "URL returned a web page instead of a style file"
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
