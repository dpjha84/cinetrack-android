package com.example

import android.app.Application
import android.content.ComponentCallbacks2
import coil3.request.allowRgb565
import coil3.request.crossfade
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import com.example.util.AnalyticsTracker
import com.example.util.TrailerInterstitialAdManager

class WatchPilotApplication : Application(), SingletonImageLoader.Factory {

    override fun onCreate() {
        super.onCreate()
        com.example.platform.DeviceLocale.attach(this)
        AnalyticsTracker.init(this)
        com.example.util.AlertChoices.turnOnByDefaultOnce(this)
        com.example.util.TonightNudgeWorker.ensureScheduled(this)
        com.example.util.WeeklySummaryWorker.ensureScheduled(this)
        // Up to 40 MB of pictures in the form versions before 5.10 kept them; the new one cannot read them.
        Thread { cacheDir.resolve("coil_image_cache").deleteRecursively() }.start()
    }

    private var cachedImageLoader: ImageLoader? = null

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return cachedImageLoader ?: ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.12)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve(PICTURE_CACHE))
                    .maxSizeBytes(40L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(true)
            .apply {
                // Debug builds only, off unless turned on for promo footage (see DemoPosterBlur).
                if (com.example.util.DemoPosterBlur.enabled(this@WatchPilotApplication)) {
                    components { add(com.example.util.DemoPosterBlur.interceptor) }
                }
            }
            .build()
            .also { cachedImageLoader = it }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        cachedImageLoader?.memoryCache?.let { memCache ->
            if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
                memCache.clear()
            } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                memCache.trimToSize(memCache.size / 2)
            }
        }
        if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
            TrailerInterstitialAdManager.releasePreloaded()
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        cachedImageLoader?.memoryCache?.clear()
        TrailerInterstitialAdManager.releasePreloaded()
    }

    private companion object {
        const val PICTURE_CACHE = "pictures"
    }
}
