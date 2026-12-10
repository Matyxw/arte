package com.sonorastream.app.media.usb

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.sonorastream.app.media.SignalOutputRoute
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

data class UsbAudioStatus(
    val isApi34Supported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
    val usbDeviceConnected: Boolean = false,
    val usbDeviceName: String? = null,
    val bitPerfectSupportedByHal: Boolean = false,
    val activeRoute: SignalOutputRoute = SignalOutputRoute.OS_MIXER
)

/**
 * Gestor de salida USB-DAC Directa (Android 14+ / API 34+, CUT 33 v7.0 §9.2):
 * - Consulta AudioManager.getSupportedMixerAttributes en dispositivos USB conectados.
 * - Solicita MIXER_BEHAVIOR_BIT_PERFECT cuando el HAL AIDL lo soporta, o negocia
 *   los atributos nativos preferidos en el resto de DACs USB.
 * - Libera limpiamente los atributos preferidos al pausar, desconectar o desactivar el modo.
 */
@Singleton
class UsbDirectAudioManager @Inject constructor(
    @ApplicationContext context: Context
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val _status = MutableStateFlow(UsbAudioStatus())
    val status: StateFlow<UsbAudioStatus> = _status.asStateFlow()

    private var activeUsbDevice: AudioDeviceInfo? = null
    private var lastOptIn = false
    private var lastPlaying = false
    private var lastSampleRateHz = 44_100
    private var listenerRegistered = false

    private val platformMediaAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshUsbDeviceAndRoute()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshUsbDeviceAndRoute()
        }
    }

    private val mixerAttributesChangedListener: Any? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            AudioManager.OnPreferredMixerAttributesChangedListener { _, _, mixerAttributes ->
                val route = when {
                    mixerAttributes == null -> SignalOutputRoute.OS_MIXER
                    mixerAttributes.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT ->
                        SignalOutputRoute.USB_BIT_PERFECT
                    else -> SignalOutputRoute.USB_DAC_NEGOTIATED
                }
                _status.update { it.copy(activeRoute = route) }
            }
        } else {
            null
        }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val listener = mixerAttributesChangedListener
                as? AudioManager.OnPreferredMixerAttributesChangedListener
            if (listener != null) {
                runCatching {
                    audioManager.addOnPreferredMixerAttributesChangedListener(callbackExecutor, listener)
                    listenerRegistered = true
                }
            }
        }
        callbackExecutor.execute {
            refreshUsbDeviceAndRoute()
        }
    }

    fun updatePlaybackSession(
        usbDirectOptIn: Boolean,
        isActivelyPlaying: Boolean,
        sampleRateHz: Int
    ) {
        val prevOptIn = lastOptIn
        lastOptIn = usbDirectOptIn
        lastPlaying = isActivelyPlaying
        if (sampleRateHz > 0) {
            lastSampleRateHz = sampleRateHz
        }
        if (activeUsbDevice == null && !usbDirectOptIn && !prevOptIn) {
            return
        }
        refreshUsbDeviceAndRoute()
    }

    fun releasePreferredAttributes() {
        lastPlaying = false
        if (activeUsbDevice == null) {
            return
        }
        clearPreferredAttributesInternal()
    }

    private fun refreshUsbDeviceAndRoute() {
        val usbDevice = findConnectedUsbOutputDevice()
        activeUsbDevice = usbDevice

        if (usbDevice == null) {
            clearPreferredAttributesInternal()
            _status.value = UsbAudioStatus(
                usbDeviceConnected = false,
                usbDeviceName = null,
                bitPerfectSupportedByHal = false,
                activeRoute = SignalOutputRoute.OS_MIXER
            )
            return
        }

        val deviceName = usbDevice.productName?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            ?: "USB DAC"

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            _status.value = UsbAudioStatus(
                isApi34Supported = false,
                usbDeviceConnected = true,
                usbDeviceName = deviceName,
                bitPerfectSupportedByHal = false,
                activeRoute = SignalOutputRoute.OS_MIXER
            )
            return
        }

        val supported = runCatching {
            audioManager.getSupportedMixerAttributes(usbDevice)
        }.getOrDefault(emptyList())

        val bitPerfectAttr = selectPreferredMixerAttribute(
            supported = supported,
            targetSampleRateHz = lastSampleRateHz,
            preferBitPerfect = true
        )
        val supportsBitPerfect = supported.any {
            it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        }

        if (!lastOptIn || !lastPlaying) {
            clearPreferredAttributesInternal(usbDevice)
            _status.value = UsbAudioStatus(
                isApi34Supported = true,
                usbDeviceConnected = true,
                usbDeviceName = deviceName,
                bitPerfectSupportedByHal = supportsBitPerfect,
                activeRoute = SignalOutputRoute.OS_MIXER
            )
            return
        }

        val chosen = bitPerfectAttr ?: selectPreferredMixerAttribute(
            supported = supported,
            targetSampleRateHz = lastSampleRateHz,
            preferBitPerfect = false
        )

        if (chosen == null) {
            _status.value = UsbAudioStatus(
                isApi34Supported = true,
                usbDeviceConnected = true,
                usbDeviceName = deviceName,
                bitPerfectSupportedByHal = supportsBitPerfect,
                activeRoute = SignalOutputRoute.OS_MIXER
            )
            return
        }

        val applied = runCatching {
            audioManager.setPreferredMixerAttributes(platformMediaAttributes, usbDevice, chosen)
        }.getOrDefault(false)

        val resolvedRoute = when {
            applied && chosen.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT ->
                SignalOutputRoute.USB_BIT_PERFECT
            applied -> SignalOutputRoute.USB_DAC_NEGOTIATED
            else -> SignalOutputRoute.OS_MIXER
        }

        _status.value = UsbAudioStatus(
            isApi34Supported = true,
            usbDeviceConnected = true,
            usbDeviceName = deviceName,
            bitPerfectSupportedByHal = supportsBitPerfect,
            activeRoute = resolvedRoute
        )
    }

    private fun clearPreferredAttributesInternal(device: AudioDeviceInfo? = activeUsbDevice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && device != null) {
            runCatching {
                audioManager.clearPreferredMixerAttributes(platformMediaAttributes, device)
            }
        }
        _status.update { it.copy(activeRoute = SignalOutputRoute.OS_MIXER) }
    }

    private fun findConnectedUsbOutputDevice(): AudioDeviceInfo? {
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { device ->
            device.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
    }

    private fun selectPreferredMixerAttribute(
        supported: List<AudioMixerAttributes>,
        targetSampleRateHz: Int,
        preferBitPerfect: Boolean
    ): AudioMixerAttributes? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || supported.isEmpty()) {
            return null
        }
        val pool = if (preferBitPerfect) {
            supported.filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
        } else {
            supported
        }
        if (pool.isEmpty()) return null

        val exactRate = pool.firstOrNull { attr ->
            attr.format.sampleRate == targetSampleRateHz &&
                attr.format.channelMask == AudioFormat.CHANNEL_OUT_STEREO
        }
        if (exactRate != null) return exactRate

        return pool.maxByOrNull { attr ->
            val bitDepthScore = when (attr.format.encoding) {
                AudioFormat.ENCODING_PCM_32BIT -> 32
                AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24
                AudioFormat.ENCODING_PCM_FLOAT -> 24
                AudioFormat.ENCODING_PCM_16BIT -> 16
                else -> 8
            }
            bitDepthScore * 1_000_000 + attr.format.sampleRate
        }
    }
}
