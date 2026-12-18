package com.example.data.catalog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import coil.decode.DataSource
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.request.SuccessResult

/**
 * WatchPilot catalog titles have no images (posters come only through TMDB). Their poster and
 * backdrop paths point at "/wpcatalog/<m|t><id>"; this Coil interceptor draws a text card for
 * them instead of loading anything, so every screen shows the title without code changes.
 */
class WpPosterCards(private val context: Context) : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data.toString()
        val at = url.indexOf(MARKER)
        if (at < 0) return chain.proceed(chain.request)
        val code = url.substring(at + MARKER.length).substringBefore('?')
        val isMovie = code.startsWith("m")
        val id = code.drop(1).toLongOrNull()
        val title = id?.let { WpCatalog.data()?.find(isMovie, it) }
        val wide = url.contains("/w1280/") || url.contains("/original/")
        val bitmap = draw(title, isMovie, wide)
        return SuccessResult(BitmapDrawable(context.resources, bitmap), chain.request, DataSource.MEMORY)
    }

    private fun draw(t: WpTitle?, isMovie: Boolean, wide: Boolean): Bitmap {
        val w = if (wide) 960 else 400
        val h = if (wide) 540 else 600
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val hue = ((t?.tmdbId ?: 0L) % 360).toFloat()
        val top = android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.45f, 0.32f))
        val bottom = android.graphics.Color.HSVToColor(floatArrayOf((hue + 40) % 360, 0.55f, 0.14f))
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP) })

        val pad = w * 0.08f
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE; textSize = if (wide) 64f else 46f; typeface = Typeface.DEFAULT_BOLD
        }
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = if (wide) 30f else 24f }
        val text = t?.title ?: "WatchPilot catalog"
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, titlePaint, (w - 2 * pad).toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(4).setEllipsize(TextUtils.TruncateAt.END).build()
        c.save(); c.translate(pad, h * 0.22f); layout.draw(c); c.restore()

        val meta = listOfNotNull(
            t?.let { WpCatalogInterceptor.LANGUAGE_NAMES[it.language] }, t?.year, if (isMovie) "Film" else "Series",
        ).joinToString(" · ")
        c.drawText(meta, pad, h * 0.22f + layout.height + small.textSize * 1.8f, small)
        t?.nativeTitle?.let { c.drawText(TextUtils.ellipsize(it, small, w - 2 * pad, TextUtils.TruncateAt.END).toString(), pad, h * 0.22f + layout.height + small.textSize * 3.2f, small) }
        c.drawText("WatchPilot catalog · no image", pad, h - pad, small)
        return bmp
    }

    companion object {
        const val MARKER = "/wpcatalog/"
        /** The poster path the catalog gives a title; TmdbClient prefixes TMDB's image URL to it. */
        fun path(t: WpTitle) = "${MARKER}${if (t.isMovie) "m" else "t"}${t.tmdbId}"
    }
}
