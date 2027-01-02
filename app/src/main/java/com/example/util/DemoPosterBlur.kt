package com.example.util

import android.content.Context
import android.graphics.Bitmap
import coil3.request.transformations
import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.size.Size
import coil3.transform.Transformation
import com.example.BuildConfig

/**
 * Debug builds only: blurs every poster, backdrop and photo for promo footage, the same way the
 * Play screenshots were blurred (copyright). Square images (streaming app logos) stay sharp.
 * Off by default; turned on per device with the prefs file `watchpilot_demo`, key `blur_posters`.
 * Release builds never install it ([BuildConfig.DEBUG] is false, so R8 drops it).
 */
object DemoPosterBlur {
    private const val PREFS = "watchpilot_demo"
    private const val KEY = "blur_posters"

    fun enabled(context: Context): Boolean =
        BuildConfig.DEBUG &&
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    /** Logos are about square; posters (2:3), backdrops (16:9) and photos are not. */
    fun shouldBlur(width: Int, height: Int): Boolean {
        if (width <= 0 || height <= 0) return false
        val ratio = width.toFloat() / height
        return ratio < 0.85f || ratio > 1.15f
    }

    val interceptor: Interceptor = object : Interceptor {
        override suspend fun intercept(chain: Interceptor.Chain): ImageResult =
            chain.withRequest(chain.request.newBuilder().transformations(BlurTransformation).build()).proceed()
    }

    private object BlurTransformation : Transformation() {
        override val cacheKey: String = "demo_poster_blur"

        override suspend fun transform(input: Bitmap, size: Size): Bitmap {
            if (!shouldBlur(input.width, input.height)) return input
            // Shrink hard, then scale back up in small filtered steps: a cheap, smooth blur
            // (one big upscale looks blocky).
            var bmp = Bitmap.createScaledBitmap(input, (input.width / 32).coerceAtLeast(2), (input.height / 32).coerceAtLeast(2), true)
            for (divisor in intArrayOf(16, 8, 4, 2, 1)) {
                bmp = Bitmap.createScaledBitmap(bmp, (input.width / divisor).coerceAtLeast(2), (input.height / divisor).coerceAtLeast(2), true)
            }
            return bmp
        }
    }
}
