package com.mystify.android.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.R
import com.mystify.android.core.LyricLineItem
import com.mystify.android.core.LocalIsOnline
import com.mystify.android.core.LocalizedErrorMapper
import com.mystify.android.core.LyricsData
import com.mystify.android.core.findActiveLyricLineIndex
import com.mystify.android.core.formatDurationMs
import com.mystify.android.core.formatTimingOffset
import com.mystify.android.core.splitRubySegments
import com.mystify.android.ui.theme.ArabicTitleFontFamily
import com.mystify.android.ui.theme.ArabicUiFontFamily
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.withArabicScriptFallback
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val MAX_ESTIMATED_LINE_MS = 3800L
private const val AUTO_RESUME_DELAY_MS = 3000L
private const val GAP_MIN_MS = 3000L
private const val HELD_MIN_MS = 750L
private const val HELD_PER_LETTER_MS = 90L
private const val SETTLE_MS = 700f
private const val RISE_MS = 140f

/**
 * Default visual lead compensating for audio output buffer latency and scroll animation lag
 * so synced lyric lines light up right on the beat across all songs.
 */
const val LYRIC_VISUAL_LEAD_MS = 160L

private fun smoothstep(x: Float): Float {
    val c = x.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * Pure per-word visual state faithfully ported from upstream Mystify
 * (`crates/mystify/src/verse.rs` & `sung.rs`).
 */
data class UpstreamWordVisual(
    val fillFraction: Float,
    val liftFraction: Float,
    val growScale: Float,
    val glowAlpha: Float,
    val isHeldWord: Boolean,
    val isActive: Boolean,
)

fun hasArabicOrCursiveScript(text: String): Boolean =
    text.any { ch ->
        val code = ch.code
        code in 0x0600..0x06FF ||
            code in 0x0750..0x077F ||
            code in 0x08A0..0x08FF ||
            code in 0xFB50..0xFDFF ||
            code in 0xFE70..0xFEFF
    }

/**
 * Selects the iPhone-style Arabic font (`IBM Plex Sans Arabic`) whenever lyric content
 * contains Arabic script, even if the app UI language is set to English or another language.
 */
fun resolveLyricFontFamily(text: String, fallback: FontFamily?): FontFamily? =
    if (hasArabicOrCursiveScript(text)) ArabicTitleFontFamily else fallback

fun resolveLyricSubFontFamily(text: String, fallback: FontFamily?): FontFamily? =
    if (hasArabicOrCursiveScript(text)) ArabicUiFontFamily else fallback

fun computeUpstreamWordVisual(
    posMs: Long,
    startMs: Long,
    endMs: Long,
    letterCount: Int,
): UpstreamWordVisual {
    val safeLetters = letterCount.coerceAtLeast(1)
    val dur = (endMs - startMs).coerceAtLeast(1L)
    val isHeld = safeLetters >= 3 && dur >= HELD_MIN_MS && dur >= HELD_PER_LETTER_MS * safeLetters
    if (posMs < startMs) {
        return UpstreamWordVisual(
            fillFraction = 0f,
            liftFraction = 0f,
            growScale = 1f,
            glowAlpha = 0f,
            isHeldWord = isHeld,
            isActive = false,
        )
    }
    val rawP = ((posMs - startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val rise = smoothstep(((posMs - startMs).toFloat() / RISE_MS).coerceIn(0f, 1f))
    val settle = if (posMs <= endMs) {
        1f
    } else {
        1f - smoothstep(((posMs - endMs).toFloat() / SETTLE_MS).coerceIn(0f, 1f))
    }
    val up = (rise * settle).coerceIn(0f, 1f)
    val lift = (if (isHeld) 0.12f else 0.08f) * up
    val grow = 1f + (if (isHeld) 0.03f else 0.018f) * up
    val glow = (if (isHeld) 0.80f else 0.50f) * up
    return UpstreamWordVisual(
        fillFraction = rawP,
        liftFraction = lift,
        growScale = grow,
        glowAlpha = glow,
        isHeldWord = isHeld,
        isActive = posMs < endMs || settle > 0.02f,
    )
}

/**
 * Pure monotonic clock helper mirroring upstream `crates/mystify/src/verse.rs::steady`.
 * Smooths between player snapshots without stepping backward on minor jitter (< 180ms),
 * while snapping immediately on seeks (>= 180ms).
 */
fun steadyLyricClock(shownMs: Double, elapsedMs: Double, reportedMs: Double): Double {
    if (!shownMs.isFinite() || !elapsedMs.isFinite() || !reportedMs.isFinite()) return 0.0
    val safeElapsed = elapsedMs.coerceIn(0.0, 250.0)
    val off = reportedMs - shownMs - safeElapsed
    return if (abs(off) > 180.0) reportedMs else maxOf(shownMs + safeElapsed + off * 0.35, shownMs)
}

/**
 * Word timing span (synthesized or syllable-derived) mirroring `crates/mystify/src/sung.rs`.
 */
data class KaraokeWordSpan(
    val startIdx: Int,
    val endIdx: Int,
    val fromMs: Long,
    val untilMs: Long,
)

private fun isSilentLyricMarker(words: String): Boolean =
    words.none { !it.isWhitespace() && it !in charArrayOf('♪', '♫', '♩', '♬', '•', '·') }

/**
 * Computes per-word karaoke timings for a lyric line. Uses real syllable timings when present,
 * otherwise distributes timing proportionally across words (capped at 5400ms) so every synced
 * song renders smooth word-by-word highlight motion like upstream Mystify.
 */
fun computeEstimatedWords(line: LyricLineItem, lineDurationMs: Long): List<KaraokeWordSpan> {
    val text = line.words
    if (text.isBlank()) return emptyList()
    val safeLen = lineDurationMs.coerceAtLeast(300L)

    if (line.syllables.isNotEmpty()) {
        val raw = line.syllables.mapIndexed { idx, syl ->
            val s = syl.startU16.coerceIn(0, text.length)
            val e = (line.syllables.getOrNull(idx + 1)?.startU16 ?: text.length).coerceIn(s, text.length)
            val until = line.syllables.getOrNull(idx + 1)?.startMs ?: (line.startMs + safeLen)
            KaraokeWordSpan(s, e, syl.startMs, maxOf(until, syl.startMs + 80L))
        }.filter { it.endIdx > it.startIdx }
        if (raw.isNotEmpty()) return raw
    }

    val sungWindow = minOf((safeLen * 0.78).toLong(), MAX_ESTIMATED_LINE_MS).coerceAtLeast(250L)
    val charTotal = text.length.coerceAtLeast(1)
    val out = ArrayList<KaraokeWordSpan>()
    var i = 0
    while (i < text.length) {
        while (i < text.length && text[i].isWhitespace()) i++
        if (i >= text.length) break
        val start = i
        val isCjk = text[i].code in 0x2E80..0x9FFF || text[i].code in 0xF900..0xFAFF
        if (isCjk) {
            i++
        } else {
            while (i < text.length && !text[i].isWhitespace()) i++
        }
        val end = i
        val from = line.startMs + (sungWindow * start) / charTotal
        val until = line.startMs + (sungWindow * end) / charTotal
        out.add(KaraokeWordSpan(start, end, from, maxOf(until, from + 80L)))
    }
    return out
}

/**
 * Display row for synced lyrics: either a lyric line or a 3-dot instrumental break.
 */
sealed class LyricDisplayRow {
    abstract val fromMs: Long
    abstract val untilMs: Long
    abstract val key: String

    data class Line(
        val index: Int,
        val line: LyricLineItem,
        override val fromMs: Long,
        override val untilMs: Long,
    ) : LyricDisplayRow() {
        override val key: String = "l_${index}_${line.startMs}"
    }

    data class Instrumental(
        val id: Int,
        override val fromMs: Long,
        override val untilMs: Long,
    ) : LyricDisplayRow() {
        override val key: String = "gap_${id}_$fromMs"
    }
}

/**
 * Builds the lyric row list inserting animated 3-dot interludes for gaps >= 3000ms.
 */
fun buildLyricDisplayRows(lines: List<LyricLineItem>, isSynced: Boolean, durationMs: Long): List<LyricDisplayRow> {
    if (lines.isEmpty()) return emptyList()
    if (!isSynced) {
        return lines.mapIndexed { idx, l -> LyricDisplayRow.Line(idx, l, l.startMs, l.startMs + 4000L) }
    }
    val out = ArrayList<LyricDisplayRow>(lines.size + 4)
    var prevEnd = 0L
    var gapSeq = 0
    for (i in lines.indices) {
        val l = lines[i]
        val nextStart = lines.getOrNull(i + 1)?.startMs ?: durationMs.coerceAtLeast(l.startMs + 3000L)
        val quiet = isSilentLyricMarker(l.words)
        val gapUntil = if (quiet) nextStart else l.startMs
        val minGap = if (out.isEmpty()) 2000L else GAP_MIN_MS
        if (gapUntil - prevEnd >= minGap && (out.lastOrNull() !is LyricDisplayRow.Instrumental)) {
            out.add(LyricDisplayRow.Instrumental(gapSeq++, prevEnd, gapUntil))
        }
        if (!quiet) {
            val end = maxOf(nextStart, l.startMs + 600L)
            out.add(LyricDisplayRow.Line(i, l, l.startMs, end))
            prevEnd = minOf(end, l.startMs + MAX_ESTIMATED_LINE_MS)
        } else {
            val last = out.lastOrNull()
            if (last is LyricDisplayRow.Instrumental) {
                out[out.lastIndex] = last.copy(untilMs = nextStart)
            }
            prevEnd = nextStart
        }
    }
    return out
}

fun formatCopyableLyrics(lines: List<LyricLineItem>): String =
    lines.mapNotNull { l ->
        val w = l.words.trim()
        if (w.isEmpty() || isSilentLyricMarker(w)) null else buildString {
            append(w)
            if (!l.translation.isNullOrBlank()) {
                append('\n').append(l.translation.trim())
            }
        }
    }.joinToString("\n")

private fun copyText(
    context: Context,
    toastHost: LiquidToastHostState?,
    text: String,
    label: String,
) {
    val cm = context.getSystemService(ClipboardManager::class.java) ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Mystify Lyrics", text))
    if (toastHost != null) toastHost.show(label)
    else Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
}

@Composable
fun LyricsPanel(
    lyrics: LyricsData?,
    loading: Boolean,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    offsetMs: Long,
    showFurigana: Boolean,
    showRomanization: Boolean,
    onOffsetChange: (Long) -> Unit,
    onToggleFurigana: () -> Unit,
    onToggleRomanization: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    hideToolbar: Boolean = false,
    inactiveLineOpacity: Float = 0.55f,
    activeGlowIntensity: Float = 0.75f,
) {
    val colors = LocalMystifyColors.current
    val context = LocalContext.current
    val toastHost = LocalLiquidToastHost.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val powerSaver = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }

    // Continuous real-time monotonic clock — never cancels/restarts on every positionMs snapshot!
    var livePosMs by remember(lyrics) { mutableLongStateOf(positionMs) }
    val reportedPosRef = remember { doubleArrayOf(positionMs.toDouble()) }
    val reportedWallRef = remember { longArrayOf(SystemClock.elapsedRealtime()) }
    val shownPosRef = remember(lyrics) { doubleArrayOf(positionMs.toDouble()) }

    SideEffect {
        val now = SystemClock.elapsedRealtime()
        if (abs(positionMs.toDouble() - reportedPosRef[0]) > 0.5 || !isPlaying) {
            reportedPosRef[0] = positionMs.toDouble()
            reportedWallRef[0] = now
            if (!isPlaying || abs(positionMs.toDouble() - shownPosRef[0]) > 600.0) {
                shownPosRef[0] = positionMs.toDouble()
                livePosMs = if (durationMs > 0L) positionMs.coerceIn(0L, durationMs) else positionMs.coerceAtLeast(0L)
            }
        }
    }

    LaunchedEffect(isPlaying, durationMs, lyrics) {
        if (!isPlaying) {
            val snapped = if (durationMs > 0L) reportedPosRef[0].toLong().coerceIn(0L, durationMs) else reportedPosRef[0].toLong().coerceAtLeast(0L)
            shownPosRef[0] = snapped.toDouble()
            livePosMs = snapped
            return@LaunchedEffect
        }
        var prevWall = SystemClock.elapsedRealtime()
        while (true) {
            withFrameMillis {
                val nowWall = SystemClock.elapsedRealtime()
                val frameDt = (nowWall - prevWall).coerceIn(1L, 80L).toDouble()
                prevWall = nowWall
                val targetPos = reportedPosRef[0] + (nowWall - reportedWallRef[0]).coerceAtLeast(0L).toDouble()
                val next = steadyLyricClock(shownPosRef[0], frameDt, targetPos)
                shownPosRef[0] = next
                livePosMs = if (durationMs > 0L) next.toLong().coerceIn(0L, durationMs) else next.toLong().coerceAtLeast(0L)
            }
        }
    }

    val effectivePosMs = (livePosMs + (if (isPlaying) LYRIC_VISUAL_LEAD_MS else 0L) + offsetMs).coerceAtLeast(0L)
    val displayRows = remember(lyrics?.lines, lyrics?.isSynced, durationMs) {
        if (lyrics == null) emptyList() else buildLyricDisplayRows(lyrics.lines, lyrics.isSynced, durationMs)
    }

    val activeRowIdx = remember(displayRows, lyrics?.isSynced, effectivePosMs) {
        if (lyrics?.isSynced != true || displayRows.isEmpty()) -1
        else {
            val idx = displayRows.indexOfLast { it.fromMs <= effectivePosMs }
            if (idx >= 0) idx else 0
        }
    }
    val activeLineIndex = remember(lyrics?.lines, lyrics?.isSynced, effectivePosMs) {
        if (lyrics?.isSynced == true) findActiveLyricLineIndex(lyrics.lines, effectivePosMs) else -1
    }

    // Track ONLY genuine user drags (fixes programmatic animateScrollToItem false detach!).
    var userResumeAtMs by remember { mutableLongStateOf(0L) }
    var isDragging by remember { mutableStateOf(false) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isDragging = true
                    userResumeAtMs = SystemClock.elapsedRealtime() + 60_000L
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isDragging = false
                    userResumeAtMs = SystemClock.elapsedRealtime() + AUTO_RESUME_DELAY_MS
                }
            }
        }
    }
    val userDetached = isDragging || (userResumeAtMs > SystemClock.elapsedRealtime())

    LaunchedEffect(activeRowIdx, lyrics?.isSynced, userDetached) {
        if (lyrics?.isSynced != true || activeRowIdx < 0 || userDetached) return@LaunchedEffect
        runCatching {
            val offsetPx = -(listState.layoutInfo.viewportSize.height / 3).coerceAtLeast(0)
            listState.animateScrollToItem(index = activeRowIdx, scrollOffset = offsetPx)
        }
    }

    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var offsetPopupOpen by remember { mutableStateOf(false) }

    if (offsetPopupOpen) {
        SongOffsetDialog(
            offsetMs = offsetMs,
            onChange = onOffsetChange,
            onDismiss = { offsetPopupOpen = false },
        )
    }

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        padding = 14.dp,
        material = GlassMaterialPreset.CLEAR,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                when {
                    loading && lyrics == null -> {
                        LyricsGlassSkeleton()
                    }
                    lyrics == null || !lyrics.ok || lyrics.lines.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = stringResource(R.string.lyrics_unavailable),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.text,
                                textAlign = TextAlign.Center,
                            )
                            if (!lyrics?.error.isNullOrEmpty()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = LocalizedErrorMapper.localizeError(context, lyrics?.error, LocalIsOnline.current),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                    textAlign = TextAlign.Center,
                                    maxLines = 3,
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(onClick = onRetry)
                                    .padding(horizontal = 18.dp, vertical = 8.dp),
                            ) {
                                Text(stringResource(R.string.retry), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                            }
                        }
                    }
                    searchOpen -> {
                        val q = searchQuery.trim().lowercase()
                        val matches = remember(lyrics.lines, q) {
                            if (q.isEmpty()) lyrics.lines.mapIndexed { i, l -> i to l }
                            else lyrics.lines.mapIndexedNotNull { i, l ->
                                if (l.words.lowercase().contains(q)) i to l else null
                            }
                        }
                        LiquidGlassTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = stringResource(R.string.p91_find_in_lyrics),
                            leadingIcon = Icons.Rounded.Search,
                            trailingIcon = {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    tint = colors.muted,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .liquidPressFeedback(onClick = {
                                            searchQuery = ""
                                            searchOpen = false
                                        }),
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (matches.isEmpty()) {
                                item {
                                    Text(
                                        text = stringResource(R.string.p91_no_lyric_matches),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.muted,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            } else {
                                itemsIndexed(matches, key = { _, p -> "${p.first}_${p.second.startMs}" }) { _, (_, line) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(SquircleShape(12.dp))
                                            .background(colors.tone(0.05f))
                                            .liquidPressFeedback(onClick = {
                                                if (lyrics.isSynced) {
                                                    userResumeAtMs = 0L
                                                    onSeekToMs((line.startMs - offsetMs).coerceAtLeast(0L))
                                                }
                                                searchOpen = false
                                                searchQuery = ""
                                            })
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (lyrics.isSynced) {
                                            Text(
                                                text = formatDurationMs(line.startMs),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.accent,
                                            )
                                        }
                                        Text(
                                            text = line.words,
                                            style = MaterialTheme.typography.bodyLarge.withArabicScriptFallback(line.words),
                                            color = colors.text,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        val effectiveRtl = lyrics.isRtl || lyrics.lines.any { hasArabicOrCursiveScript(it.words) }
                        val direction = if (effectiveRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    // Smooth top/bottom 22% fading mask matching upstream `verse.rs`.
                                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                    .drawWithContent {
                                        drawContent()
                                        drawRect(
                                            brush = Brush.verticalGradient(
                                                0.0f to Color.Transparent,
                                                0.16f to Color.Black,
                                                0.84f to Color.Black,
                                                1.0f to Color.Transparent,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    },
                                contentPadding = PaddingValues(vertical = 44.dp, horizontal = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                itemsIndexed(
                                    items = displayRows,
                                    key = { _, row -> row.key },
                                ) { rowIdx, row ->
                                    when (row) {
                                        is LyricDisplayRow.Instrumental -> {
                                            val isActive = lyrics.isSynced && rowIdx == activeRowIdx
                                            InstrumentalDotsRow(
                                                visible = isActive,
                                                progress = ((effectivePosMs - row.fromMs).toFloat() / (row.untilMs - row.fromMs).coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
                                                reduceMotion = powerSaver,
                                            )
                                        }
                                        is LyricDisplayRow.Line -> {
                                            val isActive = lyrics.isSynced && (rowIdx == activeRowIdx || row.index == activeLineIndex)
                                            val isPast = lyrics.isSynced && activeRowIdx >= 0 && rowIdx < activeRowIdx
                                            val distFromActive = if (activeRowIdx >= 0) abs(rowIdx - activeRowIdx) else 0
                                            val copiedLabel = stringResource(R.string.p91_copied_line)
                                            LyricLineRow(
                                                line = row.line,
                                                lineDurationMs = (row.untilMs - row.fromMs).coerceAtLeast(600L),
                                                isActive = isActive,
                                                isPast = isPast,
                                                isSynced = lyrics.isSynced,
                                                distanceFromActive = distFromActive,
                                                effectivePosMs = effectivePosMs,
                                                isRtl = lyrics.isRtl,
                                                showFurigana = showFurigana,
                                                showRomanization = showRomanization,
                                                reduceMotion = powerSaver,
                                                inactiveLineOpacity = inactiveLineOpacity,
                                                activeGlowIntensity = activeGlowIntensity,
                                                onClick = {
                                                    if (lyrics.isSynced) {
                                                        userResumeAtMs = 0L
                                                        onSeekToMs((row.line.startMs - offsetMs).coerceAtLeast(0L))
                                                    }
                                                },
                                                onLongClick = { copyText(context, toastHost, row.line.words, copiedLabel) },
                                            )
                                        }
                                    }
                                }

                                if (!lyrics.providerDisplayName.isNullOrEmpty()) {
                                    item(key = "provider_footer") {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = stringResource(R.string.lyrics_provider, lyrics.providerDisplayName),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.faint,
                                            modifier = Modifier.fillMaxWidth(),
                                            textAlign = TextAlign.Center,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom toolbar mirroring upstream `verse.rs`: Find, Copy, Offset, Furigana, Romanization
                if (!hideToolbar && lyrics != null && lyrics.ok && lyrics.lines.isNotEmpty() && !searchOpen) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val copiedAllLabel = stringResource(R.string.p91_copied_lyrics)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LyricsIconPill(Icons.Rounded.Search, stringResource(R.string.p91_find_in_lyrics), false) {
                            searchOpen = true
                            offsetPopupOpen = false
                        }
                        LyricsIconPill(Icons.Rounded.ContentCopy, stringResource(R.string.p91_copy_lyrics), false) {
                            val text = formatCopyableLyrics(lyrics.lines)
                            if (text.isNotEmpty()) copyText(context, toastHost, text, copiedAllLabel)
                        }
                        if (lyrics.isSynced) {
                            LyricsOptionPill(
                                label = if (offsetMs == 0L) stringResource(R.string.p91_offset_short) else formatTimingOffset(offsetMs),
                                selected = offsetMs != 0L || offsetPopupOpen,
                                icon = Icons.Rounded.Schedule,
                                onClick = { offsetPopupOpen = true },
                            )
                        }
                        if (lyrics.hasFurigana) {
                            LyricsOptionPill(
                                label = stringResource(R.string.lyrics_furigana),
                                selected = showFurigana,
                                onClick = onToggleFurigana,
                            )
                        }
                        if (lyrics.hasRomanization) {
                            LyricsOptionPill(
                                label = stringResource(R.string.lyrics_romanization),
                                selected = showRomanization,
                                onClick = onToggleRomanization,
                            )
                        }
                    }
                }
            }

            // Floating "Sync" pill after manual drag
            AnimatedVisibility(
                visible = userDetached && !searchOpen && lyrics?.isSynced == true && activeRowIdx >= 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 48.dp, end = 6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable {
                            userResumeAtMs = 0L
                            scope.launch {
                                val offsetPx = -(listState.layoutInfo.viewportSize.height / 3).coerceAtLeast(0)
                                listState.animateScrollToItem(index = activeRowIdx.coerceAtLeast(0), scrollOffset = offsetPx)
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Rounded.MyLocation, contentDescription = null, tint = colors.ink, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.lyrics_sync), style = MaterialTheme.typography.labelLarge, color = colors.ink)
                }
            }
        }
    }
}

@Composable
private fun InstrumentalDotsRow(
    visible: Boolean,
    progress: Float,
    reduceMotion: Boolean,
) {
    val colors = LocalMystifyColors.current
    val shown by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 224f),
        label = "dotsShown",
    )
    if (shown <= 0.02f) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = (10f * shown).dp, horizontal = 10.dp)
            .graphicsLayer { alpha = shown },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { k ->
            val t = (progress * 3f - k).coerceIn(0f, 1f)
            val hop = if (reduceMotion) 0f else sin(t * PI).toFloat()
            Box(
                modifier = Modifier
                    .size((10f + hop * 2.5f).dp)
                    .graphicsLayer { translationY = -hop * 10f }
                    .clip(CircleShape)
                    .background(lerp(colors.muted.copy(alpha = 0.45f), colors.text, t * t * (3f - 2f * t))),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun LyricLineRow(
    line: LyricLineItem,
    lineDurationMs: Long,
    isActive: Boolean,
    isPast: Boolean,
    isSynced: Boolean,
    distanceFromActive: Int,
    effectivePosMs: Long,
    isRtl: Boolean,
    showFurigana: Boolean,
    showRomanization: Boolean,
    reduceMotion: Boolean,
    inactiveLineOpacity: Float = 0.55f,
    activeGlowIntensity: Float = 0.75f,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val quality = LocalGlassQuality.current
    val safeInactive = inactiveLineOpacity.coerceIn(0.25f, 0.85f)
    val safeGlow = activeGlowIntensity.coerceIn(0f, 1f)
    // Spring matching upstream `Tuning::new(0.42, 0.86)` -> stiffness ≈ 224, damping = 0.86
    val lit by animateFloatAsState(
        targetValue = if (!isSynced || isActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 224f),
        label = "lyricLit",
    )

    val depthAlpha = when {
        !isSynced -> 0.94f
        isActive -> 1.0f
        isPast -> (safeInactive * 0.76f - distanceFromActive * 0.04f).coerceAtLeast(0.16f)
        else -> (safeInactive - distanceFromActive * 0.06f).coerceAtLeast(0.18f)
    }
    val rowAlpha = lerp(depthAlpha, 1.0f, lit)
    val scale = if (reduceMotion || !isSynced) 1f else 1f + lit * 0.09f
    val liftPx = if (reduceMotion || !isSynced) 0f else -lit * 4f
    val distantBlur = if (!reduceMotion && isSynced && !isActive && quality == GlassQuality.HIGH && distanceFromActive >= 2) {
        ((distanceFromActive - 1) * 1.1f).coerceAtMost(3.2f).dp
    } else {
        0.dp
    }

    val origin = if (isRtl) TransformOrigin(1f, 0.5f) else TransformOrigin(0f, 0.5f)
    val baseSize = if (line.isBackground) 16.sp else 22.sp
    val fontWeight = if (isActive || !isSynced) FontWeight.ExtraBold else FontWeight.Bold
    val lineIsArabic = remember(line.words) { hasArabicOrCursiveScript(line.words) }
    val lyricFont = resolveLyricFontFamily(line.words, MaterialTheme.typography.headlineMedium.fontFamily)
    val lyricLineHeight = (baseSize.value * if (lineIsArabic) 1.44f else 1.32f).sp
    val useFurigana = showFurigana && line.ruby.isNotEmpty()
    val useKaraoke = isSynced && !useFurigana && (isActive || lit > 0.04f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (distantBlur > 0.dp) Modifier.mystifyBackdropBlur(distantBlur) else Modifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationY = liftPx
                alpha = rowAlpha
                transformOrigin = origin
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = { if (isSynced) onClick() },
                onLongClick = onLongClick,
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (useFurigana) {
            val segments = remember(line.words, line.ruby) { splitRubySegments(line.words, line.ruby) }
            FlowRow(
                horizontalArrangement = Arrangement.Start,
                verticalArrangement = Arrangement.Bottom,
            ) {
                segments.forEach { seg ->
                    if (seg.furigana != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = seg.furigana,
                                fontSize = 11.sp,
                                lineHeight = 12.sp,
                                color = if (isActive) colors.accent else colors.muted,
                                maxLines = 1,
                            )
                            Text(
                                text = seg.text,
                                fontSize = baseSize,
                                fontWeight = fontWeight,
                                color = lerp(colors.muted, colors.text, lit),
                                lineHeight = (baseSize.value * 1.25f).sp,
                            )
                        }
                    } else {
                        Text(
                            text = seg.text,
                            fontSize = baseSize,
                            fontWeight = fontWeight,
                            color = lerp(colors.muted, colors.text, lit),
                            lineHeight = (baseSize.value * 1.25f).sp,
                        )
                    }
                }
            }
        } else if (useKaraoke) {
            val wordSpans = remember(line.words, line.startMs, line.syllables, lineDurationMs) {
                computeEstimatedWords(line, lineDurationMs)
            }
            val dimCol = lerp(colors.muted.copy(alpha = 0.52f), colors.text.copy(alpha = 0.42f), lit)

            // Upstream Mystify `verse.rs` + `sung.rs`: per-word horizontal light sweep (`Lit::Edge`),
            // elastic lift/grow/glow, and held-word letter wave for non-cursive scripts.
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(if (lineIsArabic) 5.dp else 6.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                wordSpans.forEach { w ->
                    val s = w.startIdx.coerceIn(0, line.words.length)
                    val e = w.endIdx.coerceIn(s, line.words.length)
                    if (e <= s) return@forEach
                    val wordText = line.words.substring(s, e)
                    val wordIsRtl = lineIsArabic || hasArabicOrCursiveScript(wordText)
                    val vis = computeUpstreamWordVisual(
                        posMs = effectivePosMs,
                        startMs = w.fromMs,
                        endMs = w.untilMs,
                        letterCount = wordText.length,
                    )
                    val wordShadow = if (!reduceMotion && safeGlow > 0.02f && vis.glowAlpha > 0.02f) {
                        Shadow(
                            color = colors.accent.copy(alpha = (vis.glowAlpha * safeGlow).coerceIn(0f, 0.90f)),
                            offset = Offset.Zero,
                            blurRadius = (if (vis.isHeldWord) 20f else 14f) * (0.6f + 0.6f * safeGlow),
                        )
                    } else {
                        null
                    }
                    val wordLiftPx = if (reduceMotion) 0f else -vis.liftFraction * 26f
                    val wordScale = if (reduceMotion) 1f else vis.growScale

                    if (vis.isHeldWord && !wordIsRtl && !reduceMotion && vis.isActive) {
                        // Non-cursive held word: letter-by-letter traveling wave (matches `sung.rs`).
                        Row(
                            modifier = Modifier.graphicsLayer {
                                translationY = wordLiftPx
                                scaleX = wordScale
                                scaleY = wordScale
                            },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val len = wordText.length.coerceAtLeast(1)
                            wordText.forEachIndexed { idx, ch ->
                                val charStart = idx.toFloat() / len
                                val charEnd = (idx + 1).toFloat() / len
                                val cp = ((vis.fillFraction - charStart) / (charEnd - charStart).coerceAtLeast(0.01f))
                                    .coerceIn(0f, 1f)
                                val cs = smoothstep(cp)
                                val wave = sin(cp * PI).toFloat()
                                Text(
                                    text = ch.toString(),
                                    style = TextStyle(
                                        fontFamily = lyricFont,
                                        fontSize = baseSize,
                                        fontWeight = fontWeight,
                                        lineHeight = lyricLineHeight,
                                        color = lerp(dimCol, colors.text, cs),
                                        shadow = if (wave > 0.08f && safeGlow > 0.02f) {
                                            Shadow(
                                                color = colors.accent.copy(alpha = (safeGlow * wave).coerceIn(0f, 0.92f)),
                                                offset = Offset.Zero,
                                                blurRadius = 18f * (0.6f + 0.6f * safeGlow),
                                            )
                                        } else null,
                                    ),
                                    modifier = Modifier.graphicsLayer {
                                        translationY = -wave * 4.5f
                                        val cg = 1f + 0.04f * wave
                                        scaleX = cg
                                        scaleY = cg
                                    },
                                )
                            }
                        }
                    } else {
                        // Smooth horizontal light sweep (`Lit::Edge`) preserving connected Arabic ligatures.
                        val sweepEdge = vis.fillFraction.coerceIn(0f, 1f)
                        val softBand = 0.18f
                        val textStyle = when {
                            effectivePosMs >= w.untilMs -> TextStyle(
                                fontFamily = lyricFont,
                                fontSize = baseSize,
                                fontWeight = fontWeight,
                                lineHeight = lyricLineHeight,
                                color = colors.text,
                                shadow = wordShadow,
                            )
                            effectivePosMs < w.fromMs -> TextStyle(
                                fontFamily = lyricFont,
                                fontSize = baseSize,
                                fontWeight = fontWeight,
                                lineHeight = lyricLineHeight,
                                color = dimCol,
                            )
                            else -> {
                                val stops = if (wordIsRtl) {
                                    val edge = 1f - sweepEdge
                                    arrayOf(
                                        0f to dimCol,
                                        (edge - softBand).coerceIn(0f, 1f) to dimCol,
                                        (edge + softBand).coerceIn(0f, 1f) to colors.text,
                                        1f to colors.text,
                                    )
                                } else {
                                    arrayOf(
                                        0f to colors.text,
                                        (sweepEdge - softBand).coerceIn(0f, 1f) to colors.text,
                                        (sweepEdge + softBand).coerceIn(0f, 1f) to dimCol,
                                        1f to dimCol,
                                    )
                                }
                                TextStyle(
                                    fontFamily = lyricFont,
                                    fontSize = baseSize,
                                    fontWeight = fontWeight,
                                    lineHeight = lyricLineHeight,
                                    brush = Brush.horizontalGradient(*stops),
                                    shadow = wordShadow,
                                )
                            }
                        }
                        Text(
                            text = wordText,
                            style = textStyle,
                            modifier = Modifier.graphicsLayer {
                                translationY = wordLiftPx
                                scaleX = wordScale
                                scaleY = wordScale
                            },
                        )
                    }
                }
            }
        } else {
            Text(
                text = line.words.ifEmpty { "…" },
                fontFamily = lyricFont,
                fontSize = baseSize,
                fontWeight = fontWeight,
                fontStyle = if (line.isBackground) FontStyle.Italic else FontStyle.Normal,
                color = lerp(colors.text.copy(alpha = 0.72f), colors.text, lit),
                lineHeight = lyricLineHeight,
            )
        }

        if (!line.backgroundWords.isNullOrEmpty()) {
            Text(
                text = line.backgroundWords,
                fontFamily = resolveLyricFontFamily(line.backgroundWords, lyricFont),
                fontSize = 14.sp,
                fontStyle = FontStyle.Italic,
                color = colors.muted.copy(alpha = 0.85f),
            )
        }

        if (showRomanization && line.roman.isNotEmpty()) {
            Text(
                text = line.roman,
                fontFamily = resolveLyricSubFontFamily(line.roman, MaterialTheme.typography.bodySmall.fontFamily),
                fontSize = 13.sp,
                color = lerp(colors.muted, colors.accent.copy(alpha = 0.92f), lit),
                lineHeight = 17.sp,
            )
        }

        if (!line.translation.isNullOrEmpty()) {
            Text(
                text = line.translation,
                fontFamily = resolveLyricSubFontFamily(line.translation, MaterialTheme.typography.bodySmall.fontFamily),
                fontSize = 13.sp,
                color = colors.faint,
                lineHeight = if (hasArabicOrCursiveScript(line.translation)) 20.sp else 17.sp,
            )
        }
    }
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t.coerceIn(0f, 1f)

@Composable
private fun LyricsIconPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.tone(0.10f))
            .border(1.dp, if (selected) colors.accent else colors.tone(0.16f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (selected) colors.ink else colors.text, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun LyricsOptionPill(
    label: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.tone(0.10f))
            .border(1.dp, if (selected) colors.accent else colors.tone(0.16f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (selected) colors.ink else colors.text, modifier = Modifier.size(14.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.ink else colors.text,
            maxLines = 1,
        )
    }
}

@Composable
private fun SongOffsetDialog(
    offsetMs: Long,
    onChange: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    LiquidGlassModal(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.p91_song_offset_title), style = MaterialTheme.typography.titleMedium, color = colors.text)
                Text(formatTimingOffset(offsetMs), style = MaterialTheme.typography.labelLarge, color = colors.accent)
            }
        },
        buttons = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MystifyGlassButton(
                    label = stringResource(R.string.p91_reset),
                    onClick = { onChange(0L) },
                    style = GlassButtonStyle.Glass,
                    modifier = Modifier.weight(1f),
                )
                MystifyGlassButton(
                    label = stringResource(R.string.p91_done),
                    onClick = onDismiss,
                    style = GlassButtonStyle.Prominent,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf("-0.5s" to -500L, "-0.05s" to -50L, "+0.05s" to 50L, "+0.5s" to 500L).forEach { (lbl, delta) ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clip(SquircleShape(10.dp))
                        .background(colors.tone(0.10f))
                        .liquidPressFeedback(onClick = { onChange((offsetMs + delta).coerceIn(-5000L, 5000L)) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(lbl, style = MaterialTheme.typography.labelLarge, color = colors.text)
                }
            }
        }
    }
}
