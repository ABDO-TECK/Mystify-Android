package com.mystify.android.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.R
import com.mystify.android.core.LyricLineItem
import com.mystify.android.core.LyricsData
import com.mystify.android.core.computeSyllableProgress
import com.mystify.android.core.findActiveLyricLineIndex
import com.mystify.android.core.formatTimingOffset
import com.mystify.android.core.splitRubySegments
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.MystifySprings
import kotlinx.coroutines.launch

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
) {
    val colors = LocalMystifyColors.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Smooth 60fps playhead extrapolation anchored to the latest Rust player snapshot.
    var livePosMs by remember { mutableLongStateOf(positionMs) }
    LaunchedEffect(positionMs, isPlaying, durationMs) {
        val anchorPos = positionMs
        val anchorClock = SystemClock.elapsedRealtime()
        livePosMs = anchorPos
        if (!isPlaying) return@LaunchedEffect
        while (true) {
            withFrameMillis {
                val elapsed = (SystemClock.elapsedRealtime() - anchorClock).coerceAtLeast(0L)
                val next = anchorPos + elapsed
                livePosMs = if (durationMs > 0L) next.coerceAtMost(durationMs) else next
            }
        }
    }

    val effectivePosMs = (livePosMs + offsetMs).coerceAtLeast(0L)
    val activeIndex = remember(lyrics?.lines, lyrics?.isSynced, effectivePosMs) {
        if (lyrics?.isSynced == true) findActiveLyricLineIndex(lyrics.lines, effectivePosMs) else -1
    }

    var userDetached by remember { mutableStateOf(false) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            userDetached = true
        }
    }

    LaunchedEffect(activeIndex, lyrics?.isSynced) {
        if (lyrics?.isSynced != true || activeIndex < 0 || userDetached) return@LaunchedEffect
        runCatching {
            val offsetPx = -(listState.layoutInfo.viewportSize.height / 3).coerceAtLeast(0)
            listState.animateScrollToItem(index = activeIndex, scrollOffset = offsetPx)
        }
    }

    LiquidGlassSurface(
        modifier = modifier.fillMaxWidth(),
        padding = 14.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top controls row: timing offset + Furigana / Romanization toggles
                if (lyrics != null && lyrics.ok && lyrics.lines.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (lyrics.isSynced) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.tone(0.08f))
                                    .border(1.dp, colors.tone(0.14f), CircleShape)
                                    .padding(horizontal = 4.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { onOffsetChange((offsetMs - 100L).coerceIn(-5000L, 5000L)) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
                                }
                                Text(
                                    text = formatTimingOffset(offsetMs),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (offsetMs != 0L) colors.accent else colors.text,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable { onOffsetChange(0L) }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .clickable { onOffsetChange((offsetMs + 100L).coerceIn(-5000L, 5000L)) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.text, modifier = Modifier.size(16.dp))
                                }
                            }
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
                    Spacer(modifier = Modifier.height(10.dp))
                }

                when {
                    loading && lyrics == null -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = colors.accent)
                        }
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
                                    text = lyrics!!.error!!,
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
                    else -> {
                        val direction = if (lyrics.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides direction) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(vertical = 24.dp, horizontal = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                itemsIndexed(
                                    items = lyrics.lines,
                                    key = { idx, line -> "$idx:${line.startMs}" },
                                ) { index, line ->
                                    val isActive = lyrics.isSynced && index == activeIndex
                                    val isPast = lyrics.isSynced && activeIndex >= 0 && index < activeIndex
                                    LyricLineRow(
                                        line = line,
                                        isActive = isActive,
                                        isPast = isPast,
                                        isSynced = lyrics.isSynced,
                                        effectivePosMs = effectivePosMs,
                                        showFurigana = showFurigana,
                                        showRomanization = showRomanization,
                                        onClick = {
                                            if (lyrics.isSynced) {
                                                userDetached = false
                                                onSeekToMs((line.startMs - offsetMs).coerceAtLeast(0L))
                                            }
                                        },
                                    )
                                }

                                if (!lyrics.providerDisplayName.isNullOrEmpty()) {
                                    item(key = "provider_footer") {
                                        Spacer(modifier = Modifier.height(8.dp))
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
            }

            // Floating "Sync" button after manual scrolling
            AnimatedVisibility(
                visible = userDetached && lyrics?.isSynced == true && activeIndex >= 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable {
                            userDetached = false
                            scope.launch {
                                val offsetPx = -(listState.layoutInfo.viewportSize.height / 3).coerceAtLeast(0)
                                listState.animateScrollToItem(index = activeIndex.coerceAtLeast(0), scrollOffset = offsetPx)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricLineRow(
    line: LyricLineItem,
    isActive: Boolean,
    isPast: Boolean,
    isSynced: Boolean,
    effectivePosMs: Long,
    showFurigana: Boolean,
    showRomanization: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    val targetAlpha = when {
        !isSynced -> 0.92f
        isActive -> 1.0f
        isPast -> 0.42f
        else -> 0.62f
    }
    val lineAlpha by animateFloatAsState(
        targetValue = targetAlpha,
        animationSpec = MystifySprings.snap(),
        label = "lyricAlpha",
    )
    val fontSize = when {
        line.isBackground -> 16.sp
        isActive -> 24.sp
        else -> 20.sp
    }
    val fontWeight = if (isActive || !isSynced) FontWeight.Bold else FontWeight.SemiBold
    val useFurigana = showFurigana && line.ruby.isNotEmpty()
    val useKaraoke = isActive && line.syllables.isNotEmpty() && !useFurigana

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = isSynced, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .alpha(lineAlpha),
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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                        ) {
                            Text(
                                text = seg.furigana,
                                fontSize = 11.sp,
                                lineHeight = 12.sp,
                                color = if (isActive) colors.accent else colors.muted,
                                maxLines = 1,
                            )
                            Text(
                                text = seg.text,
                                fontSize = fontSize,
                                fontWeight = fontWeight,
                                color = if (isActive) colors.text else colors.text.copy(alpha = 0.92f),
                                lineHeight = (fontSize.value * 1.25f).sp,
                            )
                        }
                    } else {
                        Text(
                            text = seg.text,
                            fontSize = fontSize,
                            fontWeight = fontWeight,
                            color = if (isActive) colors.text else colors.text.copy(alpha = 0.92f),
                            lineHeight = (fontSize.value * 1.25f).sp,
                        )
                    }
                }
            }
        } else if (useKaraoke) {
            val annotated = buildAnnotatedString {
                append(line.words)
                val firstStart = line.syllables.first().startU16.coerceIn(0, line.words.length)
                if (firstStart > 0) {
                    addStyle(SpanStyle(color = colors.text.copy(alpha = 0.45f)), 0, firstStart)
                }
                line.syllables.forEachIndexed { idx, syl ->
                    val start = syl.startU16.coerceIn(0, line.words.length)
                    val end = (line.syllables.getOrNull(idx + 1)?.startU16 ?: line.words.length)
                        .coerceIn(start, line.words.length)
                    if (end <= start) return@forEachIndexed
                    val progress = computeSyllableProgress(line, idx, effectivePosMs)
                    val color = when {
                        progress >= 1f -> colors.text
                        progress <= 0f -> colors.text.copy(alpha = 0.40f)
                        else -> lerp(colors.text.copy(alpha = 0.45f), colors.accent, progress)
                    }
                    addStyle(SpanStyle(color = color), start, end)
                }
            }
            Text(
                text = annotated,
                fontSize = fontSize,
                fontWeight = fontWeight,
                lineHeight = (fontSize.value * 1.32f).sp,
            )
        } else {
            Text(
                text = line.words.ifEmpty { "…" },
                fontSize = fontSize,
                fontWeight = fontWeight,
                fontStyle = if (line.isBackground) FontStyle.Italic else FontStyle.Normal,
                color = if (isActive) colors.accent else colors.text,
                lineHeight = (fontSize.value * 1.32f).sp,
            )
        }

        if (!line.backgroundWords.isNullOrEmpty()) {
            Text(
                text = line.backgroundWords,
                fontSize = 14.sp,
                fontStyle = FontStyle.Italic,
                color = colors.muted,
            )
        }

        if (showRomanization && line.roman.isNotEmpty()) {
            Text(
                text = line.roman,
                fontSize = 13.sp,
                color = if (isActive) colors.accent.copy(alpha = 0.90f) else colors.muted,
                lineHeight = 17.sp,
            )
        }

        if (!line.translation.isNullOrEmpty()) {
            Text(
                text = line.translation,
                fontSize = 13.sp,
                color = colors.faint,
                lineHeight = 17.sp,
            )
        }
    }
}

@Composable
private fun LyricsOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.tone(0.08f))
            .border(1.dp, if (selected) colors.accent else colors.tone(0.14f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.ink else colors.text,
            maxLines = 1,
        )
    }
}
