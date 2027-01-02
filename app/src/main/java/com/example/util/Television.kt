package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.util.Log

/**
 * Opening things on a TV. Google Play doesn't accept TV apps that open a web browser, and a web page is
 * no use with a remote, so a link opens only in an app that handles it itself.
 */
object Television {
    private const val TAG = "Television"

    fun isTelevision(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION

    /** Starts [intent] as usual on a phone; on a TV only in an app that isn't a browser. False when nothing opened. */
    fun start(context: Context, intent: Intent): Boolean = try {
        val target = if (isTelevision(context)) {
            appFor(context, intent)?.let { Intent(intent).setPackage(it) }
        } else intent
        target?.let { context.startActivity(it) } != null
    } catch (e: Exception) {
        Log.w(TAG, "Unable to open ${intent.data}", e)
        false
    }

    /** Opens the installed TV app of a streaming service on its own start page, when a title has no link of its own. */
    fun openProviderApp(context: Context, providerName: String): Boolean {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        val packages = context.packageManager
        val app = packages.queryIntentActivities(launcher, 0).firstOrNull {
            it.activityInfo.packageName != context.packageName &&
                isSameService(it.loadLabel(packages).toString(), providerName)
        } ?: return false
        return try {
            context.startActivity(
                launcher.setClassName(app.activityInfo.packageName, app.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to open $providerName", e)
            false
        }
    }

    private fun appFor(context: Context, intent: Intent): String? {
        fun handlers(of: Intent) = context.packageManager
            .queryIntentActivities(of, PackageManager.MATCH_DEFAULT_ONLY)
            .map { it.activityInfo.packageName }
        // Whatever opens any web address at all is a browser (or the TV's stand-in for one).
        val anyPage = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/")).addCategory(Intent.CATEGORY_BROWSABLE)
        val browsers = handlers(anyPage).toSet()
        return handlers(intent).firstOrNull { it !in browsers }
    }

    /** Whether an installed app's name and a provider name from the catalog mean the same service. */
    internal fun isSameService(appLabel: String, providerName: String): Boolean {
        val app = serviceKey(appLabel)
        val provider = serviceKey(providerName)
        if (app.isEmpty() || provider.isEmpty()) return false
        if (app == provider) return true
        // "Paramount Plus Premium" is the Paramount+ app. Short names must match in full: "Max" isn't "Maxdome".
        val (short, long) = if (app.length < provider.length) app to provider else provider to app
        return short.length >= 5 && long.startsWith(short)
    }

    private fun serviceKey(name: String): String {
        // A channel bought inside another service plays in that service's app.
        val host = when {
            name.contains("amazon channel", ignoreCase = true) -> "Prime Video"
            name.contains("apple tv channel", ignoreCase = true) -> "Apple TV"
            name.contains("roku", ignoreCase = true) && name.contains("channel", ignoreCase = true) -> "The Roku Channel"
            else -> name
        }
        val key = DirectStreamingLinks.canonical(host)
        return if (key.endsWith("tv") && key.length >= 7) key.removeSuffix("tv") else key
    }
}
