package com.example.util

/**
 * The hook line at the bottom of the Wrapped share image (unit tested). The image is often saved and
 * reshared without its message, so the card itself says what WatchPilot is and where to get it.
 * "In your language" means the catalog, not the app's screens. Say "free", never "free forever".
 */
object WrappedFooterRules {
    const val HOOK = "WatchPilot · what to watch tonight, on your apps, in your language · free on Google Play"
    private const val STORE_PART = " · free on Google Play"
    const val STORE_LINE = "Free on Google Play"

    /** One line when it fits, else the pitch and the store line on two lines. */
    fun lines(maxWidth: Float, measure: (String) -> Float): List<String> =
        if (measure(HOOK) <= maxWidth) listOf(HOOK)
        else listOf(HOOK.removeSuffix(STORE_PART), STORE_LINE)

    /** The largest size from [start] down to [min] (in steps of 1) at which [text] fits [maxWidth]. */
    fun textSizeToFit(
        text: String,
        maxWidth: Float,
        start: Float,
        min: Float,
        measureAt: (String, Float) -> Float
    ): Float {
        var size = start
        while (size > min && measureAt(text, size) > maxWidth) size -= 1f
        return size
    }
}
