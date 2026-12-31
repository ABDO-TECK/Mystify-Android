package com.mystify.android.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.LocalMystifySkin
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * In-window overlay entry rendered directly inside the Activity/Stage root `Box`
 * so `LiquidGlassModal` and `LiquidGlassSheet` refract the REAL blurred app/stage pixels
 * (matching `vendor/rust-glass/src/widgets/dialog.rs`).
 */
class OverlayEntry internal constructor(
    val key: Any,
    val contentState: MutableState<@Composable () -> Unit>,
)

@Stable
class LiquidOverlayHostState {
    private val _entries = mutableStateListOf<OverlayEntry>()
    val entries: List<OverlayEntry> get() = _entries
    val hasActiveOverlay: Boolean get() = _entries.isNotEmpty()

    fun register(key: Any, content: @Composable () -> Unit) {
        val existing = _entries.firstOrNull { it.key == key }
        if (existing != null) {
            existing.contentState.value = content
        } else {
            _entries.add(OverlayEntry(key, mutableStateOf(content)))
        }
    }

    fun unregister(key: Any) {
        _entries.removeAll { it.key == key }
    }

    fun clear() {
        _entries.clear()
    }
}

@Composable
fun rememberLiquidOverlayHostState(): LiquidOverlayHostState = remember { LiquidOverlayHostState() }

val LocalLiquidOverlayHost = compositionLocalOf<LiquidOverlayHostState?> { null }

/**
 * Registers [content] inside the nearest [LocalLiquidOverlayHost], falling back gracefully
 * to a Compose [Dialog] if called outside a host.
 */
@Composable
fun LiquidOverlaySlot(
    key: Any,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val host = LocalLiquidOverlayHost.current
    if (host != null) {
        SideEffect {
            host.register(key, content)
        }
        DisposableEffect(host, key) {
            onDispose {
                host.unregister(key)
            }
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}

/**
 * Draws all active in-window overlays above the captured backdrop source.
 */
@Composable
fun LiquidOverlayLayer(
    state: LiquidOverlayHostState,
    modifier: Modifier = Modifier,
) {
    if (state.entries.isEmpty()) return
    Box(modifier = modifier.fillMaxSize()) {
        // Always refract the LIVE full scene pixels beneath sheets/modals (never empty background).
        CompositionLocalProvider(
            LocalInsideContentBackdrop provides false,
            LocalInsideGlassSurface provides false,
        ) {
            state.entries.forEach { entry ->
                androidx.compose.runtime.key(entry.key) {
                    entry.contentState.value.invoke()
                }
            }
        }
    }
}

/**
 * Centered Liquid Glass modal panel mirroring `vendor/rust-glass/src/widgets/dialog.rs::modal`.
 */
@Composable
fun LiquidGlassModal(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissible: Boolean = true,
    maxWidth: Dp = 440.dp,
    title: (@Composable () -> Unit)? = null,
    buttons: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val overlayKey = remember { Any() }

    LiquidOverlaySlot(
        key = overlayKey,
        onDismiss = { if (dismissible) onDismissRequest() },
    ) {
        val sceneBackdrop = LocalLiquidBackdrop.current
        val scope = rememberCoroutineScope()
        var visible by remember { mutableStateOf(false) }
        var isDismissing by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        fun triggerAnimatedDismiss() {
            if (!dismissible || isDismissing) return
            isDismissing = true
            visible = false
            scope.launch {
                delay(180L)
                onDismissRequest()
            }
        }

        val openProgress by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
            label = "modalOpenProgress",
        )
        val scrimAlpha = openProgress * (if (isGlass) 0.44f else 0.52f)
        val modalScale = 0.95f + 0.05f * openProgress
        val modalAlpha = openProgress.coerceIn(0f, 1f)
        val isModalAnimating = openProgress > 0.01f && openProgress < 0.99f

        BackHandler(enabled = dismissible) { triggerAnimatedDismiss() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    triggerAnimatedDismiss()
                }
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassSurface(
                modifier = modifier
                    .widthIn(max = maxWidth)
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = modalScale
                        scaleY = modalScale
                        alpha = modalAlpha
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                cornerRadius = if (isGlass) 30.dp else 14.dp,
                padding = 0.dp,
                material = GlassMaterialPreset.REGULAR,
                useBackdrop = true,
                explicitBackdrop = sceneBackdrop,
                isAnimating = isModalAnimating,
            ) {
                // Translucent frosted backing keeps form inputs & option rows crisp over busy scenes.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isGlass) {
                                colors.popup.copy(alpha = if (colors.isLight) 0.56f else 0.52f)
                            } else {
                                Color.Transparent
                            },
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (title != null) {
                        title()
                    }
                    content()
                    if (buttons != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        buttons()
                    }
                }
            }
        }
    }
}

/**
 * Rising floating Liquid Glass bottom sheet mirroring `vendor/rust-glass/src/widgets/dialog.rs::sheet`:
 * supports swipe-down to dismiss and rubber-band upward pull.
 */
@Composable
fun LiquidGlassSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    dismissible: Boolean = true,
    maxHeight: Dp = 680.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS
    val density = LocalDensity.current
    val overlayKey = remember { Any() }

    LiquidOverlaySlot(
        key = overlayKey,
        onDismiss = { if (dismissible) onDismissRequest() },
    ) {
        val sceneBackdrop = LocalLiquidBackdrop.current
        val scope = rememberCoroutineScope()
        var visible by remember { mutableStateOf(false) }
        var isDismissing by remember { mutableStateOf(false) }
        var dragOffsetPx by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(Unit) { visible = true }

        fun triggerAnimatedDismiss() {
            if (!dismissible || isDismissing) return
            isDismissing = true
            visible = false
            scope.launch {
                delay(220L)
                onDismissRequest()
            }
        }

        val dismissSlidePx = with(density) { 420.dp.toPx() }
        val isDragging = dragOffsetPx != 0f
        val animDragY by animateFloatAsState(
            targetValue = if (visible) dragOffsetPx else dismissSlidePx,
            animationSpec = when {
                isDragging -> MystifySprings.snap()
                visible -> tween(durationMillis = 200, easing = FastOutSlowInEasing)
                else -> tween(durationMillis = 190, easing = FastOutSlowInEasing)
            },
            label = "glassSheetDragY",
        )
        val openProgress = (1f - (animDragY / dismissSlidePx).coerceIn(0f, 1f))
        val scrimAlpha = openProgress * (if (isGlass) 0.30f else 0.48f)
        val isSheetAnimating = isDragging || (openProgress > 0.01f && openProgress < 0.99f)
        val dismissThresholdPx = with(density) { 120.dp.toPx() }
        val pullLimitPx = with(density) { 26.dp.toPx() }

        BackHandler(enabled = dismissible) { triggerAnimatedDismiss() }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = scrimAlpha))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    triggerAnimatedDismiss()
                }
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            LiquidGlassSurface(
                modifier = modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .graphicsLayer {
                        translationY = animDragY
                        alpha = (openProgress * 1.45f).coerceIn(0f, 1f)
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                cornerRadius = if (isGlass) 34.dp else 16.dp,
                padding = 0.dp,
                material = GlassMaterialPreset.REGULAR,
                useBackdrop = true,
                explicitBackdrop = sceneBackdrop,
                extraOffsetY = { animDragY },
                isAnimating = isSheetAnimating,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Swipeable grab handle area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(dismissible) {
                                if (!dismissible) return@pointerInput
                                detectVerticalDragGestures(
                                    onDragEnd = {
                                        if (dragOffsetPx > dismissThresholdPx) {
                                            triggerAnimatedDismiss()
                                        }
                                        dragOffsetPx = 0f
                                    },
                                    onDragCancel = { dragOffsetPx = 0f },
                                    onVerticalDrag = { _, dragAmount ->
                                        val next = dragOffsetPx + dragAmount
                                        dragOffsetPx = if (next < 0f) {
                                            rubberBandOffset(next, pullLimitPx)
                                        } else {
                                            next
                                        }
                                    },
                                )
                            }
                            .padding(top = 12.dp, bottom = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 40.dp, height = 4.5.dp)
                                .clip(CircleShape)
                                .background(colors.tone(0.34f)),
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 18.dp),
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * Floating top-center Liquid Glass toast capsule mirroring `vendor/rust-glass/src/widgets/toast.rs`.
 */
data class LiquidToastMessage(
    val id: Long,
    val text: String,
    val icon: ImageVector? = null,
)

@Stable
class LiquidToastHostState {
    private var seq = 0L
    var current by mutableStateOf<LiquidToastMessage?>(null)
        private set

    fun show(text: String, icon: ImageVector? = null) {
        if (text.isBlank()) return
        current = LiquidToastMessage(id = ++seq, text = text, icon = icon)
    }

    fun dismiss() {
        current = null
    }
}

@Composable
fun rememberLiquidToastHostState(): LiquidToastHostState = remember { LiquidToastHostState() }

val LocalLiquidToastHost = compositionLocalOf<LiquidToastHostState?> { null }

@Composable
fun LiquidGlassToastOverlay(
    state: LiquidToastHostState,
    modifier: Modifier = Modifier,
) {
    val msg = state.current
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val isGlass = skin == MystifySkin.LIQUID_GLASS

    LaunchedEffect(msg?.id) {
        if (msg != null) {
            delay(2600L)
            if (state.current?.id == msg.id) {
                state.dismiss()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(top = 14.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = msg != null,
            enter = slideInVertically(initialOffsetY = { -it - 40 }, animationSpec = MystifySprings.bouncy()) +
                fadeIn(tween(140)) + scaleIn(initialScale = 0.85f, animationSpec = MystifySprings.bouncy()),
            exit = slideOutVertically(targetOffsetY = { -it - 40 }, animationSpec = tween(180)) +
                fadeOut(tween(140)),
        ) {
            val active = msg ?: return@AnimatedVisibility
            LiquidGlassSurface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .graphicsLayer { clip = true }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { state.dismiss() },
                    ),
                cornerRadius = if (isGlass) 999.dp else 12.dp,
                isCapsule = isGlass,
                padding = 0.dp,
                material = GlassMaterialPreset.REGULAR,
                useBackdrop = true,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (active.icon != null) {
                        Icon(
                            imageVector = active.icon,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = active.text,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
