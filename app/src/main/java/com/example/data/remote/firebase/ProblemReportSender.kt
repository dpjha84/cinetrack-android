package com.example.data.remote.firebase

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.util.ProblemReport
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

/** Saves a problem report to the problem_reports collection. No account is needed. */
object ProblemReportSender {

    suspend fun send(context: Context, message: String, contact: String): Boolean = try {
        val dbId = context.getString(R.string.firestore_database_id).trim()
        val db = if (dbId.isBlank() || dbId == "(default)") {
            FirebaseFirestore.getInstance()
        } else {
            FirebaseFirestore.getInstance(dbId)
        }
        val report = ProblemReport.payload(
            message = message,
            contact = contact,
            appVersion = BuildConfig.VERSION_NAME,
            android = Build.VERSION.RELEASE.orEmpty(),
            device = "${Build.MANUFACTURER} ${Build.MODEL}"
        ) + ("createdAt" to FieldValue.serverTimestamp())
        // Offline, the task never finishes, so give up and let the user choose email.
        withTimeout(15_000) { db.collection("problem_reports").add(report).await() }
        true
    } catch (e: TimeoutCancellationException) {
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("ProblemReport", "Could not send report: ${e.message}")
        false
    }
}
