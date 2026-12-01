package com.example.util

/** Limits for an in-app problem report. firestore.rules enforces the same ones. */
object ProblemReport {
    const val MIN_MESSAGE = 10
    const val MAX_MESSAGE = 2000
    const val MAX_CONTACT = 254

    fun canSend(message: String, contact: String): Boolean =
        message.trim().length in MIN_MESSAGE..MAX_MESSAGE && contact.trim().length <= MAX_CONTACT

    fun payload(
        message: String,
        contact: String,
        appVersion: String,
        android: String,
        device: String
    ): Map<String, String> = mapOf(
        "message" to message.trim().take(MAX_MESSAGE),
        "contact" to contact.trim().take(MAX_CONTACT),
        "appVersion" to appVersion.take(32),
        "android" to android.take(32),
        "device" to device.take(120)
    )
}
