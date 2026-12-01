package com.example.util

/** The user's appearance choice. SYSTEM follows the phone's light or dark setting. */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        SYSTEM -> systemDark
        LIGHT -> false
        DARK -> true
    }

    companion object {
        /**
         * [stored] is the saved choice. [legacyDark] is the old on/off switch, null if it was
         * never touched; people who did touch it keep what they picked.
         */
        fun from(stored: String?, legacyDark: Boolean?): ThemeMode =
            entries.firstOrNull { it.name == stored }
                ?: when (legacyDark) {
                    true -> DARK
                    false -> LIGHT
                    null -> SYSTEM
                }
    }
}
