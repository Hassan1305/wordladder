@file:OptIn(com.google.firebase.ai.type.PublicPreviewAPI::class)

package app.wordladder.ai

import com.google.firebase.ai.OnDeviceModelStatus

/**
 * Where the on-device model (Gemini Nano) stands on this phone. One shared value,
 * read by Onboarding, the scan screen, Home and Settings. The pure helpers here
 * are unit-tested; the SDK calls live in [Hybrid].
 */
sealed interface ModelState {
    /** Not known yet: the start-up check is still running. */
    data object Checking : ModelState
    /** This phone can't run the on-device model. */
    data object Unavailable : ModelState
    /** The phone can run it, after a one-time download. */
    data object Downloadable : ModelState
    /** Downloading. [percent] is null when the size isn't known (indeterminate). */
    data class Downloading(val percent: Int? = null, val bytesDone: Long = 0, val bytesTotal: Long = 0) : ModelState
    /** Ready: photos and hints can stay on this phone, even offline. */
    data object Available : ModelState
    /** The download didn't finish. The person can try again. */
    data class Failed(val message: String = FAILED_MESSAGE) : ModelState

    companion object {
        const val FAILED_MESSAGE = "The download didn’t finish. Please try again, ideally on Wi-Fi."

        fun from(status: OnDeviceModelStatus?): ModelState = when (status) {
            OnDeviceModelStatus.AVAILABLE -> Available
            OnDeviceModelStatus.DOWNLOADING -> Downloading()
            OnDeviceModelStatus.DOWNLOADABLE -> Downloadable
            else -> Unavailable
        }

        /** Whole percent 0..100, or null when the total isn't known. */
        fun percentOf(done: Long, total: Long): Int? =
            if (total <= 0) null else (done.coerceAtLeast(0) * 100 / total).toInt().coerceIn(0, 100)

        fun downloading(done: Long, total: Long) = Downloading(percentOf(done, total), done.coerceAtLeast(0), total.coerceAtLeast(0))

        /**
         * A fresh check result, merged with what is already known. A later check never
         * turns a ready model into "can't run it" (that is a failed check, not a lost
         * model), and a failure message stays until the person tries again.
         */
        fun merge(current: ModelState, fresh: ModelState): ModelState = when {
            current == Available && fresh == Unavailable -> Available
            current is Failed && fresh == Downloadable -> current
            else -> fresh
        }

        /** Whether the scan screen offers "Get on-device mode". */
        fun offerOnScan(s: ModelState) = s == Downloadable || s is Downloading || s is Failed

        /** Whether Home shows the small download card. */
        fun showHomeBanner(s: ModelState, dismissed: Boolean) =
            !dismissed && (s == Downloadable || s is Downloading || s is Failed)

        private fun mb(bytes: Long) = "${(bytes + 500_000) / 1_000_000} MB"

        /** One calm progress line, e.g. "Downloading the on-device model: 42% (310 MB of 740 MB)". */
        fun progressText(s: Downloading): String = when {
            s.percent == null -> "Downloading the on-device model…"
            s.bytesTotal > 0 -> "Downloading the on-device model: ${s.percent}% (${mb(s.bytesDone)} of ${mb(s.bytesTotal)})"
            else -> "Downloading the on-device model: ${s.percent}%"
        }

        /** 0..1 for a determinate bar, or null for an indeterminate one. */
        fun fraction(s: Downloading): Float? = s.percent?.let { it / 100f }
    }
}
