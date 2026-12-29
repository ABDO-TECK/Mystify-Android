package com.mystify.android

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.mystify.android.core.KeystoreManager
import com.mystify.android.core.MystifyNative
import com.mystify.android.core.PollStatus
import com.mystify.android.core.ProxyConfig
import com.mystify.android.core.UserProfileInfo
import com.mystify.android.ui.screens.AccountHubScreen
import com.mystify.android.ui.screens.AuthUiState
import com.mystify.android.ui.screens.LoginScreen
import com.mystify.android.ui.theme.MystifyPreset
import com.mystify.android.ui.theme.MystifySkin
import com.mystify.android.ui.theme.MystifyTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("mystify_ui_prefs", Context.MODE_PRIVATE)
        val initialSkin = if (prefs.getString("skin", "glass") == "flat") {
            MystifySkin.MYSTIFY_FLAT
        } else {
            MystifySkin.LIQUID_GLASS
        }
        val initialPreset = prefs.getString("preset_id", null)
        val coreVersion = MystifyNative.coreVersion()

        setContent {
            var activeSkin by remember { mutableStateOf(initialSkin) }
            var selectedPresetId by remember { mutableStateOf(initialPreset) }
            val activePreset = MystifyPreset.find(selectedPresetId)

            var authState by remember { mutableStateOf<AuthUiState>(AuthUiState.Checking) }
            var signedInProfile by remember { mutableStateOf<UserProfileInfo?>(null) }
            var proxyConfig by remember { mutableStateOf(ProxyConfig()) }
            var pairingJob by remember { mutableStateOf<Job?>(null) }

            val scope = rememberCoroutineScope()

            fun persistAppearance(skin: MystifySkin, presetId: String?) {
                prefs.edit()
                    .putString("skin", if (skin == MystifySkin.MYSTIFY_FLAT) "flat" else "glass")
                    .putString("preset_id", presetId)
                    .apply()
            }

            fun restoreAccount() {
                pairingJob?.cancel()
                authState = AuthUiState.Checking
                scope.launch {
                    val res = MystifyNative.restoreSession()
                    if (res.ok && res.profile != null) {
                        signedInProfile = res.profile
                    } else {
                        signedInProfile = null
                        val message = when {
                            res.retryable -> getString(R.string.error_unreachable)
                            res.hasSavedSession -> res.error ?: getString(R.string.sign_in_prompt)
                            else -> getString(R.string.sign_in_prompt)
                        }
                        authState = AuthUiState.Start(
                            message = message,
                            canRetry = res.retryable && res.hasSavedSession,
                        )
                    }
                }
            }

            fun beginPairing() {
                pairingJob?.cancel()
                authState = AuthUiState.Checking
                pairingJob = scope.launch {
                    val code = MystifyNative.startDeviceLogin()
                    if (!code.ok || code.deviceCode.isEmpty()) {
                        authState = AuthUiState.Start(
                            message = code.error ?: getString(R.string.error_request_code),
                        )
                        return@launch
                    }

                    val expiresAtMs = System.currentTimeMillis() + code.expiresIn * 1000L
                    var waitMs = code.interval * 1000L
                    authState = AuthUiState.Waiting(code = code, expiresAtMs = expiresAtMs)

                    while (System.currentTimeMillis() < expiresAtMs) {
                        delay(waitMs)
                        val poll = MystifyNative.pollDeviceLogin(code.deviceCode)
                        when (poll.status) {
                            PollStatus.PENDING -> Unit
                            PollStatus.SLOW_DOWN -> waitMs += 5_000L
                            PollStatus.DENIED -> {
                                authState = AuthUiState.Start(getString(R.string.error_denied))
                                return@launch
                            }
                            PollStatus.EXPIRED -> {
                                authState = AuthUiState.Start(getString(R.string.error_expired))
                                return@launch
                            }
                            PollStatus.APPROVED -> {
                                if (poll.profile != null) {
                                    signedInProfile = poll.profile
                                } else {
                                    restoreAccount()
                                }
                                return@launch
                            }
                            PollStatus.ERROR -> {
                                if (!poll.retryable) {
                                    authState = AuthUiState.Start(
                                        message = poll.error ?: getString(R.string.error_verify_code),
                                    )
                                    return@launch
                                }
                            }
                        }
                    }
                    authState = AuthUiState.Start(getString(R.string.error_expired))
                }
            }

            LaunchedEffect(Unit) {
                if (!MystifyNative.isLoaded) {
                    authState = AuthUiState.Start(getString(R.string.rust_core_fallback))
                    return@LaunchedEffect
                }
                val masterKey = KeystoreManager.getOrCreateMasterKey(applicationContext)
                val tz = TimeZone.getDefault().id ?: "UTC"
                val lang = Locale.getDefault().toLanguageTag()
                val initRes = MystifyNative.init(
                    dataDir = applicationContext.filesDir.absolutePath,
                    storageKey = masterKey,
                    timeZone = tz,
                    acceptLanguage = lang,
                )
                proxyConfig = MystifyNative.getProxy()
                if (!initRes.ok) {
                    authState = AuthUiState.Start(initRes.error ?: getString(R.string.rust_core_fallback))
                } else if (initRes.hasSavedSession) {
                    restoreAccount()
                } else {
                    authState = AuthUiState.Start(getString(R.string.sign_in_prompt))
                }
            }

            MystifyTheme(skin = activeSkin, preset = activePreset) {
                val profile = signedInProfile
                if (profile != null) {
                    AccountHubScreen(
                        profile = profile,
                        activeSkin = activeSkin,
                        selectedPresetId = selectedPresetId,
                        coreVersion = coreVersion,
                        onSkinChange = {
                            activeSkin = it
                            persistAppearance(it, selectedPresetId)
                        },
                        onPresetSelect = {
                            selectedPresetId = it
                            persistAppearance(activeSkin, it)
                        },
                        onSignOut = {
                            scope.launch {
                                MystifyNative.logout()
                                signedInProfile = null
                                authState = AuthUiState.Start(getString(R.string.sign_in_prompt))
                            }
                        },
                    )
                } else {
                    LoginScreen(
                        authState = authState,
                        proxyConfig = proxyConfig,
                        onSignInClick = { beginPairing() },
                        onRetryClick = { restoreAccount() },
                        onCancelPairing = {
                            pairingJob?.cancel()
                            authState = AuthUiState.Start(getString(R.string.sign_in_ready))
                        },
                        onApplyProxy = { updated ->
                            scope.launch {
                                val res = MystifyNative.setProxy(updated)
                                if (res.ok) {
                                    proxyConfig = updated
                                    restoreAccount()
                                } else {
                                    authState = AuthUiState.Start(res.error)
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
