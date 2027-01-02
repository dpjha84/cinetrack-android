package com.example.web

import com.example.data.local.UserPreferencesEntity
import kotlinx.browser.window

/** What this browser remembers between visits. Nothing leaves it. */
interface VisitorStore {
    fun preferences(): UserPreferencesEntity
    fun savePreferences(preferences: UserPreferencesEntity)
    fun apps(): Set<String>
    fun saveApps(apps: Set<String>)
}

object BrowserStore : VisitorStore {
    // Storage can be switched off in a browser; then a visit simply starts afresh.
    private fun read(key: String): String? = runCatching { window.localStorage.getItem("watchpilot.$key") }.getOrNull()
    private fun write(key: String, value: String) {
        try {
            window.localStorage.setItem("watchpilot.$key", value)
        } catch (_: Throwable) {
        }
    }

    override fun preferences(): UserPreferencesEntity {
        val region = read("region") ?: "AUTO"
        return UserPreferencesEntity(
            regionCode = region,
            autoDetect = region == "AUTO",
            languageCode = read("languages") ?: "all",
            filterCatalogByLanguage = read("onlyLanguages") != "false"
        )
    }

    override fun savePreferences(preferences: UserPreferencesEntity) {
        write("region", if (preferences.autoDetect) "AUTO" else preferences.regionCode)
        write("languages", preferences.languageCode)
        write("onlyLanguages", preferences.filterCatalogByLanguage.toString())
    }

    override fun apps(): Set<String> = read("apps").orEmpty().split("|").filter { it.isNotBlank() }.toSet()
    override fun saveApps(apps: Set<String>) = write("apps", apps.joinToString("|"))
}
