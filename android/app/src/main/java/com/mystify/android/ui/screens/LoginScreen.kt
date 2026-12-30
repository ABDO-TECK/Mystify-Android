package com.mystify.android.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import android.os.PowerManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mystify.android.R
import com.mystify.android.core.DeviceCodeResult
import com.mystify.android.core.ProxyConfig
import com.mystify.android.core.ProxyMode
import com.mystify.android.ui.components.ContextualIconSwap
import com.mystify.android.ui.components.GlassButtonStyle
import com.mystify.android.ui.components.GlassMaterialPreset
import com.mystify.android.ui.components.LiquidGlassSurface
import com.mystify.android.ui.components.LocalLiquidBackdrop
import com.mystify.android.ui.components.MystifyBackground
import com.mystify.android.ui.components.MystifyEqualizerHeader
import com.mystify.android.ui.components.MystifyGlassButton
import com.mystify.android.ui.components.liquidBackdropSource
import com.mystify.android.ui.components.rememberLiquidBackdropState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import com.mystify.android.ui.theme.LocalMystifyColors
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifySprings
import com.mystify.android.ui.theme.LocalMystifySkin
import kotlinx.coroutines.delay

sealed interface AuthUiState {
    data object Checking : AuthUiState
    data class Start(val message: String? = null, val canRetry: Boolean = false) : AuthUiState
    data class Waiting(val code: DeviceCodeResult, val expiresAtMs: Long) : AuthUiState
}

@Composable
fun LoginScreen(
    authState: AuthUiState,
    proxyConfig: ProxyConfig,
    onSignInClick: () -> Unit,
    onRetryClick: () -> Unit,
    onCancelPairing: () -> Unit,
    onApplyProxy: (ProxyConfig) -> Unit,
) {
    val colors = LocalMystifyColors.current
    val skin = LocalMystifySkin.current
    val context = LocalContext.current
    val reduceMotion = remember(context) {
        context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
    }
    var showProxy by remember { mutableStateOf(false) }
    var stage1 by remember { mutableStateOf(reduceMotion) }
    var stage2 by remember { mutableStateOf(reduceMotion) }
    var stage3 by remember { mutableStateOf(reduceMotion) }
    val loginBackdrop = rememberLiquidBackdropState()

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            stage1 = true; stage2 = true; stage3 = true
        } else {
            stage1 = true
            delay(100L)
            stage2 = true
            delay(100L)
            stage3 = true
        }
    }

    CompositionLocalProvider(LocalLiquidBackdrop provides loginBackdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Dedicated non-recursive background layer captured for real optical glass refraction.
            MystifyBackground(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidBackdropSource(loginBackdrop),
            ) {
                if (skin == MystifySkin.LIQUID_GLASS) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        colors.accent.copy(alpha = 0.28f),
                                        colors.bgGlow.copy(alpha = 0.20f),
                                        Color.Transparent,
                                    ),
                                    center = Offset(320f, 520f),
                                    radius = 900f,
                                )
                            )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = if (skin == MystifySkin.LIQUID_GLASS) 36.dp else 12.dp,
                    padding = 26.dp,
                    material = GlassMaterialPreset.THICK,
                    useBackdrop = true,
                ) {
                    if (showProxy) {
                        ProxySettingsForm(
                            initial = proxyConfig,
                            onApply = { updated ->
                                showProxy = false
                                onApplyProxy(updated)
                            },
                            onCancel = { showProxy = false },
                        )
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val isBusy = authState is AuthUiState.Checking
                            AnimatedVisibility(
                                visible = stage1,
                                enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 },
                            ) {
                                MystifyEqualizerHeader(busy = isBusy)
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            when (authState) {
                                AuthUiState.Checking -> {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        style = MaterialTheme.typography.displaySmall,
                                        color = colors.text,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.connecting_spotify),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.muted,
                                        textAlign = TextAlign.Center,
                                    )
                                    Spacer(modifier = Modifier.height(28.dp))
                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(32.dp),
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                }

                                is AuthUiState.Waiting -> {
                                    PairingContent(
                                        state = authState,
                                        onCancel = onCancelPairing,
                                    )
                                }

                                is AuthUiState.Start -> {
                                    AnimatedVisibility(
                                        visible = stage2,
                                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 6 },
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = stringResource(R.string.welcome_title),
                                                style = MaterialTheme.typography.displaySmall,
                                                color = colors.text,
                                                textAlign = TextAlign.Center,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = authState.message ?: stringResource(R.string.sign_in_prompt),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.muted,
                                                textAlign = TextAlign.Center,
                                            )
                                            Spacer(modifier = Modifier.height(26.dp))
                                            Text(
                                                text = stringResource(R.string.sign_in_browser_title),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.text,
                                                textAlign = TextAlign.Center,
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = stringResource(R.string.sign_in_browser_desc),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.muted,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(26.dp))

                                    AnimatedVisibility(
                                        visible = stage3,
                                        enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 5 },
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            if (authState.canRetry) {
                                                SecondaryPillButton(
                                                    label = stringResource(R.string.retry),
                                                    onClick = onRetryClick,
                                                    modifier = Modifier.weight(0.42f),
                                                )
                                            }
                                            PrimaryPillButton(
                                                label = stringResource(R.string.sign_in_spotify),
                                                onClick = onSignInClick,
                                                modifier = Modifier.weight(if (authState.canRetry) 0.58f else 1f),
                                            )
                                        }
                                    }
                                }
                            }

                            if (authState !is AuthUiState.Waiting) {
                                Spacer(modifier = Modifier.height(16.dp))
                                MystifyGlassButton(
                                    label = stringResource(R.string.proxy_settings),
                                    onClick = { showProxy = true },
                                    style = GlassButtonStyle.Glass,
                                    minHeight = 40.dp,
                                    leadingIcon = Icons.Rounded.Security,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairingContent(
    state: AuthUiState.Waiting,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalMystifyColors.current
    var remainingSec by remember(state.expiresAtMs) {
        mutableLongStateOf(((state.expiresAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
    }

    LaunchedEffect(state.expiresAtMs) {
        while (remainingSec > 0L) {
            delay(1000L)
            remainingSec = ((state.expiresAtMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        }
    }

    val copiedMsg = stringResource(R.string.code_copied)
    var justCopied by remember { mutableStateOf(false) }
    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(1800L)
            justCopied = false
        }
    }

    Text(
        text = stringResource(R.string.connect_spotify),
        style = MaterialTheme.typography.displaySmall,
        color = colors.text,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = stringResource(R.string.pairing_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(20.dp))

    // Code box matching Mystify's frosted pairing box (concentric inner radius: 36 - 26 = 10..20dp).
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.tone(0.10f))
            .border(1.dp, colors.tone(0.18f), RoundedCornerShape(20.dp))
            .clickable {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Spotify Pairing Code", state.code.userCode))
                justCopied = true
                Toast.makeText(context, copiedMsg, Toast.LENGTH_SHORT).show()
            }
            .padding(vertical = 18.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = state.code.userCode,
                color = colors.accent,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp,
            )
            ContextualIconSwap(
                icon = if (justCopied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                contentDescription = copiedMsg,
                tint = if (justCopied) colors.success else colors.muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }

    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = state.code.verificationUri,
        style = MaterialTheme.typography.bodyMedium,
        color = colors.text,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(6.dp))
    val timeText = "%d:%02d".format(remainingSec / 60L, remainingSec % 60L)
    Text(
        text = stringResource(R.string.waiting_approval, timeText),
        style = MaterialTheme.typography.bodyMedium,
        color = colors.muted,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(22.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SecondaryPillButton(
            label = stringResource(R.string.cancel),
            onClick = onCancel,
            modifier = Modifier.weight(0.38f),
        )
        PrimaryPillButton(
            label = stringResource(R.string.open_in_browser),
            onClick = {
                val url = state.code.openUrl
                if (url.startsWith("https://")) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                    runCatching { context.startActivity(intent) }
                }
            },
            modifier = Modifier.weight(0.62f),
            trailingIcon = {
                Icon(
                    imageVector = Icons.Rounded.OpenInBrowser,
                    contentDescription = null,
                    tint = colors.ink,
                    modifier = Modifier.size(18.dp),
                )
            },
        )
    }
}

@Composable
private fun ProxySettingsForm(
    initial: ProxyConfig,
    onApply: (ProxyConfig) -> Unit,
    onCancel: () -> Unit,
) {
    val colors = LocalMystifyColors.current
    var mode by remember(initial) { mutableStateOf(initial.mode) }
    var host by remember(initial) { mutableStateOf(initial.host) }
    var portText by remember(initial) { mutableStateOf(if (initial.port > 0) initial.port.toString() else "") }
    var username by remember(initial) { mutableStateOf(initial.username) }
    var password by remember(initial) { mutableStateOf(initial.password) }

    val draft = ProxyConfig(
        mode = mode,
        host = host,
        port = portText.toIntOrNull() ?: 0,
        username = username,
        password = password,
    )

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.tone(0.18f),
        focusedTextColor = colors.text,
        unfocusedTextColor = colors.text,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.muted,
        cursorColor = colors.accent,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.proxy_settings),
            style = MaterialTheme.typography.headlineMedium,
            color = colors.text,
        )
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ProxyMode.entries.forEach { option ->
                val selected = option == mode
                val bg by animateColorAsState(
                    if (selected) colors.accent else colors.raised,
                    MystifySprings.snap(),
                    label = "proxyModeBg",
                )
                val fg by animateColorAsState(
                    if (selected) colors.ink else colors.text,
                    MystifySprings.snap(),
                    label = "proxyModeFg",
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .border(1.dp, if (selected) colors.accent else colors.tone(0.14f), CircleShape)
                        .clickable { mode = option }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(option.label, style = MaterialTheme.typography.labelLarge, color = fg)
                }
            }
        }

        if (mode.isManual) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = host,
                    onValueChange = { host = it },
                    label = { Text(stringResource(R.string.proxy_host)) },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.68f),
                )
                OutlinedTextField(
                    value = portText,
                    onValueChange = { if (it.length <= 5 && it.all(Char::isDigit)) portText = it },
                    label = { Text(stringResource(R.string.proxy_port)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = textFieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.32f),
                )
            }
            if (mode.hasLogin) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.proxy_username)) },
                    singleLine = true,
                    colors = textFieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(stringResource(R.string.proxy_password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    colors = textFieldColors,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SecondaryPillButton(
                label = stringResource(R.string.cancel),
                onClick = onCancel,
                modifier = Modifier.weight(0.38f),
            )
            PrimaryPillButton(
                label = stringResource(R.string.proxy_apply),
                onClick = { if (draft.isReady) onApply(draft) },
                enabled = draft.isReady,
                modifier = Modifier.weight(0.62f),
            )
        }
    }
}

@Composable
fun PrimaryPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    MystifyGlassButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        style = GlassButtonStyle.Prominent,
        enabled = enabled,
        minHeight = 50.dp,
        trailingIcon = trailingIcon,
    )
}

@Composable
fun SecondaryPillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MystifyGlassButton(
        label = label,
        onClick = onClick,
        modifier = modifier,
        style = GlassButtonStyle.Glass,
        minHeight = 50.dp,
    )
}
