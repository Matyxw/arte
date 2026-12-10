package com.sonorastream.app.media

import android.content.Context
import androidx.compose.runtime.Immutable
import com.sonorastream.app.R
import com.sonorastream.app.domain.model.EbuR128Mode
import com.sonorastream.app.domain.model.PlayableItem
import com.sonorastream.app.presentation.i18n.cut33ActiveLocale
import com.sonorastream.app.presentation.i18n.cut33LocalizedContext

enum class SignalOutputRoute {
    OS_MIXER,
    USB_DAC_NEGOTIATED,
    USB_BIT_PERFECT
}

enum class QueueInsertionMode {
    REPLACE_AND_PLAY,
    PLAY_NEXT,
    ADD_TO_END
}

@Immutable
data class PendingQueueRequest(
    val items: List<PlayableItem>,
    val startIndex: Int,
    val activeUpcomingCount: Int
)

/**
 * Telemetría honesta de la cadena de audio reportada por ExoPlayer,
 * el procesador PCM EBU R128 y el gestor USB HAL (Android 14+).
 */
@Immutable
data class SignalPathInfo(
    val codecLabel: String = "—",
    val mimeType: String? = null,
    val sampleRateHz: Int = 0,
    val bitrateBps: Int = 0,
    val channelCount: Int = 0,
    val isLiveStream: Boolean = false,
    val ebuR128Mode: EbuR128Mode = EbuR128Mode.ALBUM,
    val ebuR128Active: Boolean = false,
    val ebuBypassedByLive: Boolean = false,
    val ebuBypassedByUsb: Boolean = false,
    val ebuAppliedGainDb: Float = 0f,
    val outputRoute: SignalOutputRoute = SignalOutputRoute.OS_MIXER,
    val usbDeviceConnected: Boolean = false,
    val usbDeviceName: String? = null,
    val usbBitPerfectSupported: Boolean = false,
    val isPreloadedNext: Boolean = false,
    val isRemoteCast: Boolean = false,
    val castDeviceName: String? = null
) {
    fun compactBadgeLabel(context: Context): String {
        val locCtx = context.cut33LocalizedContext()
        val activeLocale = locCtx.cut33ActiveLocale()
        val parts = mutableListOf<String>()
        if (isRemoteCast) {
            parts += locCtx.getString(R.string.signal_badge_cast)
        }
        if (codecLabel != "—") parts += codecLabel
        if (sampleRateHz > 0) {
            val khz = sampleRateHz / 1000f
            val formattedNum = if (khz % 1f == 0f) {
                String.format(activeLocale, "%d", khz.toInt())
            } else {
                String.format(activeLocale, "%.1f", khz)
            }
            parts += locCtx.getString(R.string.signal_rate_khz, formattedNum)
        } else if (bitrateBps > 0) {
            parts += locCtx.getString(R.string.signal_bitrate_kbps, bitrateBps / 1000)
        }
        if (!isRemoteCast && outputRoute == SignalOutputRoute.USB_BIT_PERFECT) {
            parts += locCtx.getString(R.string.signal_badge_usb)
        }
        return if (parts.isEmpty()) {
            locCtx.getString(if (isLiveStream) R.string.signal_badge_live else R.string.signal_badge_audio)
        } else {
            parts.joinToString(" · ")
        }
    }
}
