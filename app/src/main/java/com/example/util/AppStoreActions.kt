package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.example.BuildConfig
import com.example.R

object AppStoreActions {

    fun playStoreWebUrl(packageName: String): String =
        "https://play.google.com/store/apps/details?id=$packageName"

    /** Store link for shared content; the referrer shows installs by source in Play Console. */
    fun shareLink(packageName: String, source: String, content: String? = null): String {
        val contentParam = content?.filter { it.isLetterOrDigit() || it == '_' }?.takeIf { it.isNotBlank() }
            ?.let { "%26utm_content%3D$it" }.orEmpty()
        return playStoreWebUrl(packageName) + "&referrer=utm_source%3D$source%26utm_medium%3Dshare$contentParam"
    }

    fun openPlayStoreForRating(context: Context) {
        val pkg = context.packageName
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$pkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(playStoreWebUrl(pkg))
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val launchedMarket = runCatching {
            context.startActivity(marketIntent)
            true
        }.getOrDefault(false)

        if (!launchedMarket) {
            val launchedWeb = runCatching {
                Television.start(context, webIntent)
            }.getOrDefault(false)
            if (!launchedWeb) {
                Toast.makeText(
                    context,
                    context.getString(R.string.rate_app_store_unavailable),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    /** Opens the user's email app. Nothing is sent unless they press send. */
    fun reportProblem(context: Context) {
        val subject = context.getString(R.string.report_problem_subject, BuildConfig.VERSION_NAME)
        val body = context.getString(
            R.string.report_problem_body,
            BuildConfig.VERSION_NAME,
            Build.VERSION.RELEASE,
            "${Build.MANUFACTURER} ${Build.MODEL}"
        )
        sendSupportEmail(context, subject, body)
    }

    /** Email about wrong data on one title, with what we need to look it up filled in. */
    fun reportTitleProblem(
        context: Context,
        problem: String,
        title: String,
        releaseYear: Int,
        mediaId: String,
        regionCode: String,
        shownProviders: String
    ) {
        val yearSuffix = if (releaseYear > 0) " ($releaseYear)" else ""
        val subject = context.getString(R.string.report_title_subject, problem, "$title$yearSuffix")
        val body = context.getString(
            R.string.report_title_body,
            title + yearSuffix,
            mediaId,
            regionCode,
            shownProviders.ifBlank { "-" },
            BuildConfig.VERSION_NAME,
            Build.VERSION.RELEASE,
            "${Build.MANUFACTURER} ${Build.MODEL}"
        )
        sendSupportEmail(context, subject, body)
    }

    private fun sendSupportEmail(context: Context, subject: String, body: String) {
        val address = context.getString(R.string.support_email)
        val intent = Intent(
            Intent.ACTION_SENDTO,
            Uri.parse("mailto:$address?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = Television.start(context, intent)
        if (!launched) {
            Toast.makeText(
                context,
                context.getString(R.string.report_problem_no_email_app, address),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun shareWatchPilotApp(context: Context) {
        val shareUrl = playStoreWebUrl(context.packageName)
        val shareBody = context.getString(R.string.share_app_message, shareUrl)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_app_subject))
            putExtra(Intent.EXTRA_TEXT, shareBody)
        }
        val chooser = Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_app_chooser_title)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    /** Opens one of our own web pages. A TV has no browser, so it shows the address to open elsewhere. */
    fun openPage(context: Context, url: String) {
        val launched = Television.start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (!launched) Toast.makeText(context, context.getString(R.string.toast_open_elsewhere, url), Toast.LENGTH_LONG).show()
    }

    fun openPlayStoreSubscriptions(context: Context, sku: String? = null) {
        val pkg = context.packageName
        val url = if (!sku.isNullOrBlank()) {
            "https://play.google.com/store/account/subscriptions?sku=${Uri.encode(sku)}&package=${Uri.encode(pkg)}"
        } else {
            "https://play.google.com/store/account/subscriptions"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = Television.start(context, intent)
        if (!launched) {
            Toast.makeText(
                context,
                context.getString(R.string.rate_app_store_unavailable),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
