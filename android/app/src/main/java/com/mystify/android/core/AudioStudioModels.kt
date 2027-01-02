package com.mystify.android.core

import com.mystify.android.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos

val PRO_FREQ_LABELS: List<String> = listOf(
    "30", "60", "95", "150", "250", "400", "630", "1k", "2.4k", "4.8k", "8k", "15k",
)

val BASIC_BAND_INDICES: List<Int> = listOf(1, 3, 5, 7, 8, 11)

data class EqPreset(
    val name: String,
    val basic6: List<Float>,
)

/**
 * All 22 exact built-in EQ presets extracted from upstream Mystify `crates/mystify/src/model.rs`.
 */
val EQ_PRESETS: List<EqPreset> = listOf(
    EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Acoustic", listOf(4f, 3f, 1f, 1.5f, 2.5f, 2f)),
    EqPreset("Bass Booster", listOf(5f, 4f, 3f, 1f, 0f, 0f)),
    EqPreset("Bass Reducer", listOf(-3f, -3f, -1f, 0f, 0f, 0f)),
    EqPreset("Classical", listOf(4f, 3f, 0f, 0f, 0f, 3f)),
    EqPreset("Dance", listOf(5f, 3f, 0f, 1f, 3f, 4f)),
    EqPreset("Deep", listOf(4f, 2f, 0f, 1f, 3f, 2f)),
    EqPreset("Electronic", listOf(4f, 2f, 0f, 0f, 3f, 5f)),
    EqPreset("Hip-Hop", listOf(5f, 3f, 0f, 1f, 2f, 1f)),
    EqPreset("Jazz", listOf(3f, 1f, 0f, 1f, 2f, 3f)),
    EqPreset("Latin", listOf(3f, 0f, 0f, 1f, 3f, 4f)),
    EqPreset("Loudness", listOf(5f, 3f, 0f, 0f, 3f, 4f)),
    EqPreset("Lounge", listOf(3f, 0f, 0f, 0f, 2f, 3f)),
    EqPreset("Piano", listOf(3f, 1f, 0f, 1f, 2f, 3f)),
    EqPreset("Pop", listOf(-1f, -1f, 2f, 3f, 2f, 0f)),
    EqPreset("R&B", listOf(4f, 2f, 0f, 1f, 2f, 1f)),
    EqPreset("Rock", listOf(4f, 2f, 0f, 1f, 3f, 4f)),
    EqPreset("Small Speakers", listOf(4f, 2f, 0f, -1f, -2f, -2f)),
    EqPreset("Spoken Word", listOf(-2f, -1f, 0f, 2f, 3f, 1f)),
    EqPreset("Treble Booster", listOf(0f, 0f, 0f, 1f, 3f, 5f)),
    EqPreset("Treble Reducer", listOf(0f, 0f, 0f, -2f, -3f, -3f)),
    EqPreset("Vocal Booster", listOf(-1f, -2f, 0f, 3f, 3f, 2f)),
)

/**
 * Expands 6 basic band gains into the full 12-band array matching upstream `BASIC` indices
 * `[1, 3, 5, 7, 8, 11]`.
 */
fun expandBasicTo12(basic: List<Float>): List<Float> {
    val out = MutableList(12) { 0f }
    BASIC_BAND_INDICES.forEachIndexed { idx, target ->
        out[target] = (basic.getOrNull(idx) ?: 0f).coerceIn(-6f, 6f)
    }
    return out
}

enum class AudioEffectOption(val index: Int, val label: String, val labelRes: Int) {
    NONE(0, "None", R.string.fx_none),
    UNDERWATER(1, "Underwater", R.string.fx_underwater),
    UNDERWATER_WAVE(2, "Underwater Wave", R.string.fx_underwater_wave),
    LOFI(3, "Lo-Fi", R.string.fx_lofi),
    TELEPHONE(4, "Telephone", R.string.fx_telephone),
    ECHO(5, "Echo", R.string.fx_echo),
    CHORUS(6, "Chorus", R.string.fx_chorus),
    REVERB(7, "Reverb", R.string.fx_reverb);

    companion object {
        fun fromIndex(index: Int): AudioEffectOption =
            entries.firstOrNull { it.index == index } ?: NONE
    }
}

data class EqSettings(
    val enabled: Boolean = false,
    val proMode: Boolean = false,
    val gains12: List<Float> = List(12) { 0f },
    val autoPreamp: Boolean = true,
    val preampDb: Float = 0f,
    val effectIndex: Int = 0,
    val pitchSemitones: Float = 0f,
    val pitchCurrentOnly: Boolean = false,
    val presetName: String = "Flat",
) {
    val effect: AudioEffectOption
        get() = AudioEffectOption.fromIndex(effectIndex)

    fun withBasicPreset(preset: EqPreset): EqSettings = copy(
        enabled = true,
        gains12 = expandBasicTo12(preset.basic6),
        presetName = preset.name,
    )

    fun withBandGain(bandIndex12: Int, db: Float): EqSettings {
        val next = gains12.toMutableList()
        if (next.size < 12) repeat(12 - next.size) { next.add(0f) }
        next[bandIndex12] = db.coerceIn(-6f, 6f)
        return copy(gains12 = next, presetName = "Custom")
    }

    fun toJson(): String {
        val arr = JSONArray()
        for (i in 0 until 12) {
            arr.put((gains12.getOrNull(i) ?: 0f).coerceIn(-6f, 6f).toDouble())
        }
        return JSONObject()
            .put("enabled", enabled)
            .put("pro_mode", proMode)
            .put("gains", arr)
            .put("auto_preamp", autoPreamp)
            .put("preamp_db", preampDb.coerceIn(-18f, 6f).toDouble())
            .put("effect_index", effectIndex.coerceIn(0, 7))
            .put("pitch_semitones", pitchSemitones.coerceIn(-12f, 12f).toDouble())
            .put("pitch_current_only", pitchCurrentOnly)
            .put("preset_name", presetName)
            .toString()
    }

    companion object {
        fun parse(raw: String?): EqSettings {
            if (raw.isNullOrBlank()) return EqSettings()
            return runCatching {
                val obj = JSONObject(raw)
                val arr = obj.optJSONArray("gains")
                val gains = List(12) { idx ->
                    val v = arr?.optDouble(idx, 0.0)?.toFloat() ?: 0f
                    if (v.isFinite()) v.coerceIn(-6f, 6f) else 0f
                }
                EqSettings(
                    enabled = obj.optBoolean("enabled", false),
                    proMode = obj.optBoolean("pro_mode", false),
                    gains12 = gains,
                    autoPreamp = obj.optBoolean("auto_preamp", true),
                    preampDb = obj.optDouble("preamp_db", 0.0).toFloat().coerceIn(-18f, 6f),
                    effectIndex = obj.optInt("effect_index", 0).coerceIn(0, 7),
                    pitchSemitones = obj.optDouble("pitch_semitones", 0.0).toFloat().coerceIn(-12f, 12f),
                    pitchCurrentOnly = obj.optBoolean("pitch_current_only", false),
                    presetName = obj.optString("preset_name", "Flat"),
                )
            }.getOrDefault(EqSettings())
        }
    }
}

data class EqApplyResult(
    val ok: Boolean,
    val appliedPreampDb: Float = 0f,
    val sampleRate: Int = 48_000,
    val curveDb: List<Float> = List(32) { 0f },
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): EqApplyResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching EqApplyResult(ok = false, error = obj.optString("error").takeIf { it.isNotEmpty() })
            }
            val arr = obj.optJSONArray("curve_db")
            val curve = buildList {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optDouble(i, 0.0).toFloat()
                        add(if (v.isFinite()) v else 0f)
                    }
                }
            }
            EqApplyResult(
                ok = true,
                appliedPreampDb = obj.optDouble("applied_preamp_db", 0.0).toFloat(),
                sampleRate = obj.optInt("sample_rate", 48_000),
                curveDb = if (curve.isEmpty()) List(32) { 0f } else curve,
            )
        }.getOrElse { EqApplyResult(ok = false, error = it.message ?: "Invalid EQ response") }
    }
}

data class SpectrumFrame(
    val bars: List<Float> = List(32) { 0f },
) {
    companion object {
        fun parse(raw: String): SpectrumFrame = runCatching {
            val obj = JSONObject(raw)
            val arr = obj.optJSONArray("bars") ?: return@runCatching SpectrumFrame()
            val bars = List(arr.length()) { i ->
                arr.optDouble(i, 0.0).toFloat().coerceIn(0f, 1f)
            }
            SpectrumFrame(bars = if (bars.isEmpty()) List(32) { 0f } else bars)
        }.getOrDefault(SpectrumFrame())
    }
}

data class TransitionsSettings(
    val gapless: Boolean = true,
    val crossfadeSecs: Int = 0,
    val smartCrossfade: Boolean = false,
    val manualCrossfade: Boolean = false,
    val normalizeAudio: Boolean = false,
    val targetLufs: Float = -14f,
) {
    fun toJson(): String = JSONObject()
        .put("gapless", gapless)
        .put("crossfade_ms", (crossfadeSecs.coerceIn(0, 12)) * 1000L)
        .put("smart_crossfade", smartCrossfade)
        .put("manual_crossfade", manualCrossfade)
        .put("normalize_lufs", if (normalizeAudio) targetLufs.toDouble() else JSONObject.NULL)
        .toString()

    companion object {
        fun parse(raw: String?): TransitionsSettings {
            if (raw.isNullOrBlank()) return TransitionsSettings()
            return runCatching {
                val obj = JSONObject(raw)
                val ms = obj.optLong("crossfade_ms", 0L)
                val normNull = obj.isNull("normalize_lufs")
                TransitionsSettings(
                    gapless = obj.optBoolean("gapless", true),
                    crossfadeSecs = (ms / 1000L).toInt().coerceIn(0, 12),
                    smartCrossfade = obj.optBoolean("smart_crossfade", false),
                    manualCrossfade = obj.optBoolean("manual_crossfade", false),
                    normalizeAudio = !normNull,
                    targetLufs = if (!normNull) obj.optDouble("normalize_lufs", -14.0).toFloat() else -14f,
                )
            }.getOrDefault(TransitionsSettings())
        }
    }
}

/**
 * Song Sections (A-B Loop) model matching upstream Mystify v0.9.10–v0.9.12 playback tools.
 */
data class SongSectionLoop(
    val startMs: Long? = null,
    val endMs: Long? = null,
    val enabled: Boolean = false,
) {
    val hasValidRange: Boolean
        get() = startMs != null && endMs != null && endMs - startMs >= 1_000L

    fun withStart(posMs: Long): SongSectionLoop {
        val clamped = posMs.coerceAtLeast(0L)
        val keepEnd = endMs?.takeIf { it - clamped >= 1_000L }
        return copy(startMs = clamped, endMs = keepEnd, enabled = enabled && keepEnd != null)
    }

    fun withEnd(posMs: Long, durationMs: Long): SongSectionLoop {
        val upper = if (durationMs > 0L) posMs.coerceIn(0L, durationMs) else posMs.coerceAtLeast(0L)
        val a = startMs ?: 0L
        if (upper - a < 1_000L) return this
        return copy(startMs = a, endMs = upper, enabled = true)
    }

    fun toggleEnabled(): SongSectionLoop =
        if (hasValidRange) copy(enabled = !enabled) else this

    fun clear(): SongSectionLoop = SongSectionLoop()

    /**
     * Returns [startMs] when playback should jump back to the beginning of the active section.
     */
    fun shouldLoopSectionBack(positionMs: Long): Long? {
        if (!enabled || !hasValidRange) return null
        val a = startMs ?: return null
        val b = endMs ?: return null
        return if (positionMs >= b) a else null
    }
}

enum class VisualizerStyle(val id: String) {
    BARS("bars"),
    WAVE("wave"),
    MIRROR("mirror"),
    RING("ring");

    companion object {
        fun fromId(raw: String?): VisualizerStyle =
            entries.firstOrNull { it.id == raw } ?: BARS
    }
}

enum class VisualizerPalette(val id: String) {
    COVER("cover"),
    WHITE("white"),
    RAINBOW("rainbow"),
    SUNSET("sunset");

    companion object {
        fun fromId(raw: String?): VisualizerPalette =
            entries.firstOrNull { it.id == raw } ?: COVER
    }
}

enum class DynamicAccentScope(val id: String) {
    WHOLE_APP("whole_app"),
    NOW_PLAYING_ONLY("now_playing");

    companion object {
        fun fromId(raw: String?): DynamicAccentScope =
            entries.firstOrNull { it.id == raw } ?: WHOLE_APP
    }
}

enum class CoverShapeStyle(val id: String) {
    ROUNDED("rounded"),
    SQUARE("square"),
    CIRCLE("circle"),
    VINYL("vinyl");

    companion object {
        fun fromId(raw: String?): CoverShapeStyle =
            entries.firstOrNull { it.id == raw } ?: ROUNDED
    }
}

/**
 * Preferred lyrics provider (upstream Mystify v0.10.4), with automatic fallback.
 */
enum class LyricsProviderOption(val id: String) {
    AUTO("auto"),
    SPOTIFY("spotify"),
    LRCLIB("lrclib"),
    LRC_RED("lrc_red"),
    LYRICS_PLUS("lyricsplus");

    companion object {
        fun fromId(raw: String?): LyricsProviderOption =
            entries.firstOrNull { it.id.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

fun clampLyricInactiveOpacity(v: Float): Float =
    if (v.isFinite()) v.coerceIn(0.25f, 0.85f) else 0.55f

fun clampLyricGlowIntensity(v: Float): Float =
    if (v.isFinite()) v.coerceIn(0f, 1f) else 0.75f

data class MixPresetOption(
    val wire: String,
    val label: String,
    val volume: String,
    val eq: String,
    val filter: String,
)

val MIX_PRESETS: List<MixPresetOption> = listOf(
    MixPresetOption("blend", "Blend", "Overlap", "EqSwap", "None"),
    MixPresetOption("fade", "Fade", "Smooth", "None", "None"),
    MixPresetOption("rise", "Rise", "Overlap", "BassSwap", "None"),
    MixPresetOption("wave", "Wave", "Overlap", "BassSwap", "LowPassIn"),
    MixPresetOption("melt", "Melt", "Overlap", "BassSwap", "HighPassIn"),
    MixPresetOption("slam", "Slam", "Cut", "None", "None"),
    MixPresetOption("dissolve", "Dissolve", "FadeInFadeOut", "None", "None"),
    MixPresetOption("surge", "Surge", "Overlap", "BassSwap", "HighPass"),
    MixPresetOption("afterglow", "Afterglow", "Smooth", "EqSwap", "None"),
    MixPresetOption("no_transition", "None", "Cut", "None", "None"),
)

val MIX_VOLUME_OPTIONS: List<Pair<String, String>> = listOf(
    "Smooth" to "Smooth",
    "Overlap" to "Overlap",
    "FadeInFadeOut" to "Fade In/Out",
    "Cut" to "Cut",
    "Linear" to "Linear",
    "Switcheroo" to "Switcheroo",
)

val MIX_EQ_OPTIONS: List<Pair<String, String>> = listOf(
    "EqSwap" to "EQ Swap",
    "BassSwap" to "Bass Swap",
    "BassCuts" to "Bass Cuts",
    "NoBass" to "No Bass",
    "None" to "None",
)

val MIX_FILTER_OPTIONS: List<Pair<String, String>> = listOf(
    "None" to "None",
    "LowPassIn" to "Low-Pass In",
    "HighPassIn" to "High-Pass In",
    "LowPass" to "Low-Pass Out",
    "HighPass" to "High-Pass Out",
)

val MIX_FX_OPTIONS: List<Pair<String, String>> = listOf(
    "none" to "None",
    "reverb_out_centre" to "Reverb Center",
    "reverb_out_end" to "Reverb Out",
    "echo_half_out_end" to "Echo 1/2",
    "echo1_out_end" to "Echo 1",
    "delay_half_cut_end" to "Delay 1/2",
)

val MIX_LOOP_OPTIONS: List<Pair<String, String>> = listOf(
    "none" to "Off",
    "two_beat" to "2 Beats",
    "four_beat" to "4 Beats",
    "eight_beat" to "8 Beats",
    "halving_end" to "Halving",
)

data class MixPairSettings(
    val contextUri: String = "",
    val fromUri: String = "",
    val fromDurationMs: Long = 0L,
    val toUri: String = "",
    val toDurationMs: Long = 0L,
    val preset: String = "blend",
    val bars: Int = 8,
    val volume: String = "Overlap",
    val eq: String = "EqSwap",
    val filter: String = "None",
    val effect: String = "none",
    val looping: String = "none",
    val beatmatch: String = "auto",
) {
    fun withPreset(p: MixPresetOption): MixPairSettings = copy(
        preset = p.wire,
        volume = p.volume,
        eq = p.eq,
        filter = p.filter,
    )

    fun toJson(): String = JSONObject()
        .put("context_uri", contextUri)
        .put("from_uri", fromUri)
        .put("from_duration_ms", fromDurationMs)
        .put("to_uri", toUri)
        .put("to_duration_ms", toDurationMs)
        .put("preset", preset)
        .put("bars", bars)
        .put("volume", volume)
        .put("eq", eq)
        .put("filter", filter)
        .put("effect", effect)
        .put("looping", looping)
        .put("beatmatch", beatmatch)
        .toString()
}

data class MixApplyResult(
    val ok: Boolean,
    val lengthMs: Long = 0L,
    val bars: Int = 0,
    val speed: Float = 1f,
    val beatmatched: Boolean = false,
    val fromBpm: Float = 0f,
    val toBpm: Float = 0f,
    val error: String? = null,
) {
    companion object {
        fun parse(raw: String): MixApplyResult = runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("ok", false)) {
                return@runCatching MixApplyResult(ok = false, error = obj.optString("error").takeIf { it.isNotEmpty() })
            }
            MixApplyResult(
                ok = true,
                lengthMs = obj.optLong("length_ms", 0L),
                bars = obj.optInt("bars", 0),
                speed = obj.optDouble("speed", 1.0).toFloat(),
                beatmatched = obj.optBoolean("beatmatched", false),
                fromBpm = obj.optDouble("from_bpm", 0.0).toFloat(),
                toBpm = obj.optDouble("to_bpm", 0.0).toFloat(),
            )
        }.getOrElse { MixApplyResult(ok = false, error = it.message ?: "Invalid mix response") }
    }
}

sealed class SleepTimerMode {
    data object Off : SleepTimerMode()
    data class Countdown(
        val totalMinutes: Int,
        val endAtMs: Long,
        val fadeOutSecs: Int = 20,
    ) : SleepTimerMode()
    data class EndOfTrack(val targetUri: String) : SleepTimerMode()
}

/**
 * Computes a smooth cosine sleep fade-out gain (`1f..0f`) during the final [fadeWindowMs].
 */
fun computeSleepFadeGain(remainingMs: Long, fadeWindowMs: Long): Float {
    if (remainingMs <= 0L) return 0f
    if (fadeWindowMs <= 0L || remainingMs >= fadeWindowMs) return 1f
    val progress = (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
    return (0.5f - 0.5f * cos(progress * PI.toFloat())).coerceIn(0f, 1f)
}

fun formatRemainingTime(remainingMs: Long): String {
    val totalSec = ((remainingMs.coerceAtLeast(0L) + 999L) / 1000L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hrs > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatDbValue(db: Float): String = when {
    db > 0.04f -> String.format(Locale.US, "+%.1f", db)
    db < -0.04f -> String.format(Locale.US, "%.1f", db)
    else -> "0.0"
}
