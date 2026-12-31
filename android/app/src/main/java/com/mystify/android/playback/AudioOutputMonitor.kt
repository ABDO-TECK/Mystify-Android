package com.mystify.android.playback

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import com.mystify.android.R
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

// API 31 AudioDeviceInfo constants guarded safely for minSdk 26 compatibility.
private const val TYPE_BLE_HEADSET_COMPAT = 26
private const val TYPE_BLE_SPEAKER_COMPAT = 27

data class OutputDeviceProfile(
    val key: String,
    val label: String,
    val kind: String,
) {
    fun localizedLabel(context: Context): String = when {
        key == "speaker" -> context.getString(R.string.output_phone_speaker)
        key == "wired" -> context.getString(R.string.output_wired_headphones)
        key == "bt:bluetooth" || label == "Bluetooth Audio" -> context.getString(R.string.output_bluetooth_audio)
        key == "usb:usb" || label == "USB Audio" -> context.getString(R.string.output_usb_audio)
        else -> label
    }
}

private fun sanitizeDeviceSegment(raw: String?): String = raw
    ?.trim()
    ?.lowercase()
    ?.replace(Regex("[^a-z0-9]+"), "_")
    ?.trim('_')
    ?.take(36)
    .orEmpty()

/**
 * Pure mapper converting an Android [AudioDeviceInfo] type + product name into a stable
 * profile key so per-device EQ presets work identically across reconnects and JVM unit tests.
 */
fun resolveDeviceKey(type: Int, productName: String?): OutputDeviceProfile {
    val cleanName = productName?.trim().orEmpty()
    return when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        TYPE_BLE_HEADSET_COMPAT,
        TYPE_BLE_SPEAKER_COMPAT,
        -> {
            val slug = sanitizeDeviceSegment(cleanName).ifEmpty { "bluetooth" }
            val label = cleanName.ifEmpty { "Bluetooth Audio" }
            OutputDeviceProfile(key = "bt:$slug", label = label, kind = "bluetooth")
        }
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        -> {
            val slug = sanitizeDeviceSegment(cleanName).ifEmpty { "usb" }
            val label = cleanName.ifEmpty { "USB Audio" }
            OutputDeviceProfile(key = "usb:$slug", label = label, kind = "usb")
        }
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        -> OutputDeviceProfile(key = "wired", label = "Wired Headphones", kind = "wired")
        else -> OutputDeviceProfile(key = "speaker", label = "Phone Speaker", kind = "speaker")
    }
}

private fun devicePriority(type: Int): Int = when {
    type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 100
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (type == TYPE_BLE_HEADSET_COMPAT || type == TYPE_BLE_SPEAKER_COMPAT) -> 95
    type == AudioDeviceInfo.TYPE_USB_HEADSET -> 90
    type == AudioDeviceInfo.TYPE_USB_DEVICE -> 85
    type == AudioDeviceInfo.TYPE_WIRED_HEADSET || type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> 80
    type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> 10
    else -> 0
}

fun currentActiveOutputDevice(context: Context): OutputDeviceProfile {
    val manager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        ?: return OutputDeviceProfile("speaker", "Phone Speaker", "speaker")
    val devices = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
    val best = devices
        .filter { devicePriority(it.type) > 0 }
        .maxByOrNull { devicePriority(it.type) }
        ?: return OutputDeviceProfile("speaker", "Phone Speaker", "speaker")
    return resolveDeviceKey(best.type, best.productName?.toString())
}

/**
 * Observes the highest-priority active audio output route (Bluetooth > USB > Wired > Speaker).
 */
fun observeActiveOutputDevice(context: Context): Flow<OutputDeviceProfile> = callbackFlow {
    val appCtx = context.applicationContext
    val manager = appCtx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    trySend(currentActiveOutputDevice(appCtx))
    if (manager == null) {
        close()
        return@callbackFlow
    }

    val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            trySend(currentActiveOutputDevice(appCtx))
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            trySend(currentActiveOutputDevice(appCtx))
        }
    }
    manager.registerAudioDeviceCallback(callback, null)
    awaitClose {
        runCatching { manager.unregisterAudioDeviceCallback(callback) }
    }
}.distinctUntilChanged()
